package dev.nova.ubuntumobile

import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import android.system.Os
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.FilterInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.SecureRandom
import org.json.JSONArray
import org.json.JSONObject
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream

/** Общие пути и настройки. */
object U {
    fun root(c: Context) = File(c.filesDir, "ubuntu")

    fun prefs(c: Context): SharedPreferences =
        c.getSharedPreferences("um", Context.MODE_PRIVATE)

    fun installed(c: Context) = File(root(c), ".um-installed").exists()

    /** Один постоянный пароль: SSH (root) и VNC. */
    fun password(c: Context): String {
        var pw = prefs(c).getString("pw", null)
        if (pw == null) {
            val chars = "abcdefghijkmnpqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789"
            val r = SecureRandom()
            pw = (1..8).map { chars[r.nextInt(chars.length)] }.joinToString("")
            prefs(c).edit().putString("pw", pw).apply()
        }
        return pw
    }

    /** Размер рабочего стола: половина экрана в горизонтальном режиме. */
    fun geometry(c: Context): String {
        val m = c.resources.displayMetrics
        val w = (maxOf(m.widthPixels, m.heightPixels) / 2).coerceIn(640, 1920) and 1.inv()
        val h = (minOf(m.widthPixels, m.heightPixels) / 2).coerceIn(360, 1080) and 1.inv()
        return "${w}x$h"
    }
}

/** Общее состояние и журнал для окна приложения. */
object Bus {
    @Volatile var state: String = "idle" // idle | installing | running
    @Volatile var version = 0
    private val lines = ArrayDeque<String>()
    private val main = Handler(Looper.getMainLooper())

    fun log(s: String) {
        synchronized(lines) {
            lines.addLast(s)
            while (lines.size > 300) lines.removeFirst()
            version++
        }
    }

    fun snapshot(): String = synchronized(lines) { lines.joinToString("\n") }

    // Состояние и журналы пользовательских сервисов (боты, проекты)
    val svcState = java.util.concurrent.ConcurrentHashMap<String, String>() // running | restart | stopped
    private val svcLines = HashMap<String, ArrayDeque<String>>()

    fun slog(name: String, s: String) {
        synchronized(svcLines) {
            val q = svcLines.getOrPut(name) { ArrayDeque() }
            q.addLast(s)
            while (q.size > 300) q.removeFirst()
        }
    }

    fun slogSnapshot(name: String): String =
        synchronized(svcLines) { svcLines[name]?.joinToString("\n") ?: "" }

    @Suppress("unused")
    fun post(f: () -> Unit) {
        main.post(f)
    }
}

/** Запуск команд внутри Ubuntu через proot из папки нативных библиотек. */
object Proot {
    private const val GUEST_PATH = "/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin"

    fun prepare(c: Context) {
        val lib = File(c.filesDir, "lib").apply { mkdirs() }
        File(c.filesDir, "tmp").mkdirs()
        File(c.filesDir, "shm").mkdirs()
        for (n in listOf("libtalloc.so.2", "libandroid-shmem.so")) {
            val dst = File(lib, n)
            c.assets.open(n).use { i -> dst.outputStream().use { o -> i.copyTo(o) } }
        }
    }

    fun command(c: Context, vararg guest: String): ProcessBuilder {
        prepare(c)
        val nlib = c.applicationInfo.nativeLibraryDir
        val args = mutableListOf(
            "$nlib/libproot.so",
            "--link2symlink", "--kill-on-exit", "-0",
            "-r", U.root(c).path,
            "-b", "/dev", "-b", "/proc", "-b", "/sys",
            "-b", "${File(c.filesDir, "shm").path}:/dev/shm",
            "-w", "/root",
            "/usr/bin/env", "-i",
            "HOME=/root", "USER=root", "LANG=C.UTF-8",
            "PATH=$GUEST_PATH", "TERM=xterm-256color", "TMPDIR=/tmp"
        )
        args.addAll(guest)
        val pb = ProcessBuilder(args)
        val env = pb.environment()
        env["PROOT_TMP_DIR"] = File(c.filesDir, "tmp").path
        env["PROOT_LOADER"] = "$nlib/libproot-loader.so"
        env["LD_LIBRARY_PATH"] = File(c.filesDir, "lib").path
        pb.redirectErrorStream(true)
        return pb
    }

    fun runScript(c: Context, script: String, log: (String) -> Unit): Int {
        val p = command(c, "/bin/bash", script).start()
        p.inputStream.bufferedReader().forEachLine { log(it) }
        return p.waitFor()
    }
}

/** Скачивает Ubuntu Base, распаковывает и ставит рабочий стол. */
object Installer {
    private const val INDEX = "https://cdimage.ubuntu.com/ubuntu-base/releases/24.04/release/"

    fun install(c: Context, log: (String) -> Unit): Boolean {
        return try {
            val root = U.root(c)
            val tgz = File(c.filesDir, "ubuntu-base.tar.gz")
            if (!tgz.exists() || tgz.length() < 10_000_000) download(tgz, log)
            log("Распаковываю образ Ubuntu…")
            root.deleteRecursively()
            root.mkdirs()
            extract(tgz, root, log)
            prepareRootfs(c, root)
            log("Ставлю рабочий стол (apt). Это долго: 10–30 минут. Не закрывай уведомление.")
            val code = Proot.runScript(c, "/opt/um/ubuntu-setup.sh", log)
            if (code != 0) {
                log("ОШИБКА установки, код $code. Нажми «Установить» ещё раз.")
                return false
            }
            File(root, ".um-installed").writeText("1")
            tgz.delete()
            log("Установка завершена.")
            true
        } catch (e: Exception) {
            log("ОШИБКА: ${e.javaClass.simpleName}: ${e.message}")
            false
        }
    }

    private fun findUrl(): String {
        val html = try {
            val con = URL(INDEX).openConnection() as HttpURLConnection
            con.connectTimeout = 15000
            con.readTimeout = 15000
            con.inputStream.bufferedReader().use { it.readText() }
        } catch (e: Exception) {
            ""
        }
        val name = Regex("ubuntu-base-24\\.04\\.\\d+-base-arm64\\.tar\\.gz").find(html)?.value
            ?: "ubuntu-base-24.04.3-base-arm64.tar.gz"
        return INDEX + name
    }

    private fun download(dst: File, log: (String) -> Unit) {
        val url = findUrl()
        log("Скачиваю $url")
        val con = URL(url).openConnection() as HttpURLConnection
        con.connectTimeout = 20000
        con.readTimeout = 30000
        val total = con.contentLengthLong
        val part = File(dst.path + ".part")
        var done = 0L
        var lastPct = -1
        con.inputStream.use { input ->
            FileOutputStream(part).use { out ->
                val buf = ByteArray(1 shl 16)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    done += n
                    if (total > 0) {
                        val pct = (done * 100 / total).toInt()
                        if (pct / 10 != lastPct / 10) {
                            lastPct = pct
                            log("Скачано $pct%")
                        }
                    }
                }
            }
        }
        dst.delete()
        if (!part.renameTo(dst)) throw IllegalStateException("не удалось сохранить файл")
    }

    private fun extract(tgz: File, root: File, log: (String) -> Unit) {
        val total = tgz.length()
        var read = 0L
        var lastPct = -1
        val counting = object : FilterInputStream(BufferedInputStream(FileInputStream(tgz), 1 shl 16)) {
            override fun read(): Int {
                val r = super.read()
                if (r >= 0) read++
                return r
            }

            override fun read(b: ByteArray, off: Int, len: Int): Int {
                val r = super.read(b, off, len)
                if (r > 0) read += r
                return r
            }
        }
        val rootPath = root.toPath().normalize()
        TarArchiveInputStream(GzipCompressorInputStream(counting)).use { tar ->
            while (true) {
                val e: TarArchiveEntry = tar.nextTarEntry ?: break
                val name = e.name.removePrefix("./").trimStart('/')
                if (name.isEmpty()) continue
                val out = File(root, name)
                if (!out.toPath().normalize().startsWith(rootPath)) continue
                val mode = e.mode and 0x1FF
                try {
                    when {
                        e.isDirectory -> {
                            out.mkdirs()
                            Os.chmod(out.path, mode or 0x1C0)
                        }
                        e.isSymbolicLink -> {
                            out.parentFile?.mkdirs()
                            out.delete()
                            Os.symlink(e.linkName, out.path)
                        }
                        e.isLink -> {
                            out.parentFile?.mkdirs()
                            out.delete()
                            val target = File(root, e.linkName.removePrefix("./").trimStart('/'))
                            try {
                                Os.link(target.path, out.path)
                            } catch (x: Exception) {
                                target.copyTo(out, overwrite = true)
                            }
                        }
                        e.isFile -> {
                            out.parentFile?.mkdirs()
                            out.delete()
                            FileOutputStream(out).use { o -> tar.copyTo(o) }
                            Os.chmod(out.path, mode or 0x180)
                        }
                        else -> { /* устройства и fifo пропускаем: /dev подключается из системы */ }
                    }
                } catch (x: Exception) {
                    log("пропущен ${e.name}: ${x.message}")
                }
                val pct = if (total > 0) (read * 100 / total).toInt() else 0
                if (pct / 10 != lastPct / 10) {
                    lastPct = pct
                    log("Распаковано $pct%")
                }
            }
        }
    }

    private fun prepareRootfs(c: Context, root: File) {
        for (d in listOf("etc", "tmp", "root", "dev", "proc", "sys", "run", "opt/um", "var/tmp")) {
            File(root, d).mkdirs()
        }
        Os.chmod(File(root, "tmp").path, 0x3FF) // 1777
        File(root, "etc/resolv.conf").apply {
            delete()
            writeText("nameserver 8.8.8.8\nnameserver 1.1.1.1\n")
        }
        File(root, "etc/hosts").apply {
            delete()
            writeText("127.0.0.1 localhost\n::1 localhost\n")
        }
        for (n in listOf("ubuntu-setup.sh", "um-run.sh")) {
            val f = File(root, "opt/um/$n")
            c.assets.open(n).use { i -> f.outputStream().use { o -> i.copyTo(o) } }
            Os.chmod(f.path, 0x1ED) // 0755
        }
    }
}

/** Пользовательский сервис: бот или проект, который запускается командой внутри Ubuntu. */
data class Svc(val name: String, val cmd: String, val dir: String, val auto: Boolean)

object Svcs {
    fun load(c: Context): MutableList<Svc> {
        val out = mutableListOf<Svc>()
        try {
            val a = JSONArray(U.prefs(c).getString("svcs", "[]"))
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                out.add(Svc(o.getString("name"), o.getString("cmd"), o.optString("dir", "/root"), o.optBoolean("auto", true)))
            }
        } catch (e: Exception) {
            // повреждённый список считаем пустым
        }
        return out
    }

    fun save(c: Context, list: List<Svc>) {
        val a = JSONArray()
        for (s in list) {
            a.put(JSONObject().put("name", s.name).put("cmd", s.cmd).put("dir", s.dir).put("auto", s.auto))
        }
        U.prefs(c).edit().putString("svcs", a.toString()).apply()
    }
}

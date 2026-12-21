package dev.nova.ubuntumobile

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

class MainActivity : Activity() {

    private val ui = Handler(Looper.getMainLooper())

    private lateinit var web: WebView
    private lateinit var bar: LinearLayout
    private lateinit var status: TextView
    private lateinit var reveal: TextView
    private lateinit var panel: LinearLayout
    private lateinit var installBtn: Button
    private lateinit var logScroll: ScrollView
    private lateinit var logText: TextView

    private var generation = 0
    private var waiting = false
    private var opened = false
    private var logVisible = false
    private var lastLogVersion = -1
    private lateinit var svcPanel: LinearLayout
    private lateinit var svcList: LinearLayout
    private var svcSig = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }

        web = WebView(this).apply {
            setBackgroundColor(Color.BLACK)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.setSupportZoom(false)
            webViewClient = WebViewClient()
            webChromeClient = WebChromeClient()
        }
        root.addView(web, FrameLayout.LayoutParams(-1, -1))

        // Лог (снизу)
        logText = TextView(this).apply {
            setTextColor(0xFFB0FFB0.toInt())
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setPadding(dp(8), dp(4), dp(8), dp(4))
        }
        logScroll = ScrollView(this).apply {
            setBackgroundColor(0xE6000000.toInt())
            visibility = View.GONE
            addView(logText)
        }
        root.addView(logScroll, FrameLayout.LayoutParams(-1, dp(180), Gravity.BOTTOM))

        // Панель установки (по центру)
        val title = TextView(this).apply {
            text = "Ubuntu Mobile"
            textSize = 22f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }
        val info = TextView(this).apply {
            text = "Рабочий стол Ubuntu внутри приложения, без Termux.\n" +
                "Скачает образ Ubuntu и установит XFCE: около 400 МБ загрузки и 1,5 ГБ на диске, " +
                "10–30 минут. Нужен Wi-Fi."
            textSize = 14f
            setTextColor(0xFFCCCCCC.toInt())
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(12), dp(24), dp(12))
        }
        installBtn = styledButton("Установить Ubuntu") { startInstall() }
        panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            addView(title)
            addView(info)
            addView(installBtn)
        }
        root.addView(panel, FrameLayout.LayoutParams(-1, -1, Gravity.CENTER))

        // Панель сервисов (боты и проекты)
        svcList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val svcHead = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(8), 0, dp(8))
            addView(styledButton("+ Добавить") { editSvc(null) })
            addView(styledButton("▶ Поднять всё") { startUbuntu() })
            addView(styledButton("Закрыть") { svcPanel.visibility = View.GONE })
        }
        svcPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xF2101010.toInt())
            setPadding(dp(20), dp(56), dp(20), dp(12))
            visibility = View.GONE
            addView(TextView(this@MainActivity).apply {
                text = "Сервисы: боты и проекты внутри Ubuntu"
                textSize = 18f
                setTextColor(Color.WHITE)
            })
            addView(svcHead)
            addView(
                ScrollView(this@MainActivity).apply { addView(svcList) },
                LinearLayout.LayoutParams(-1, 0, 1f)
            )
        }
        root.addView(svcPanel, FrameLayout.LayoutParams(-1, -1))

        // Верхняя панель
        status = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 12f
            setPadding(dp(8), 0, dp(8), 0)
            gravity = Gravity.CENTER_VERTICAL
        }
        bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(0xE6000000.toInt())
            setPadding(dp(6), dp(4), dp(6), dp(4))
            addView(styledButton("▶ Всё") { startUbuntu() })
            addView(styledButton("■ Стоп") { stopUbuntu() })
            addView(styledButton("Сервисы") { openSvcPanel() })
            addView(styledButton("⌨") { toggleKeyboard() })
            addView(styledButton("Данные") { showInfo() })
            addView(styledButton("Лог") { toggleLog() })
            addView(styledButton("✕") { setBarVisible(false) })
            addView(status, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
        root.addView(bar, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))

        reveal = TextView(this).apply {
            text = "≡"
            textSize = 20f
            setTextColor(Color.WHITE)
            setBackgroundColor(0x99000000.toInt())
            gravity = Gravity.CENTER
            setOnClickListener { setBarVisible(true) }
            visibility = View.GONE
        }
        root.addView(reveal, FrameLayout.LayoutParams(dp(40), dp(40), Gravity.TOP or Gravity.END))

        setContentView(root)
        applyImmersive()
        ui.post(ticker)
    }

    override fun onResume() {
        super.onResume()
        // Приложение открыли заново: если Ubuntu должен работать, а сервис не жив, поднимаем.
        if (U.installed(this) && Bus.state == "idle" && U.prefs(this).getBoolean("want", false)) {
            startUbuntu()
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyImmersive()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        moveTaskToBack(true)
    }

    // ---------- обновление экрана ----------

    private val ticker = object : Runnable {
        override fun run() {
            tick()
            ui.postDelayed(this, 700)
        }
    }

    private fun tick() {
        val installed = U.installed(this)
        val st = Bus.state
        panel.visibility = if (installed) View.GONE else View.VISIBLE
        installBtn.isEnabled = st != "installing"
        installBtn.text = if (st == "installing") "Идёт установка…" else "Установить Ubuntu"

        if (!installed && st == "installing" && !logVisible) {
            logVisible = true
            logScroll.visibility = View.VISIBLE
        }
        if (logVisible && Bus.version != lastLogVersion) {
            lastLogVersion = Bus.version
            logText.text = Bus.snapshot()
            logScroll.post { logScroll.fullScroll(View.FOCUS_DOWN) }
        }

        if (svcPanel.visibility == View.VISIBLE) refreshSvc()

        if (installed) {
            if (st == "running") {
                if (!opened && !waiting) {
                    say("Жду рабочий стол…")
                    waitAndOpen(3000, 600_000)
                }
            } else if (st == "idle" && !waiting) {
                say("Остановлено. Нажми «Запуск»")
            }
        } else if (st == "idle") {
            say("Ubuntu не установлен")
        } else {
            say("Установка Ubuntu идёт…")
        }
    }

    // ---------- действия ----------

    private fun askNotifications() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }

    private fun startInstall() {
        askNotifications()
        startForegroundService(
            Intent(this, UbuntuService::class.java).setAction(UbuntuService.ACTION_INSTALL)
        )
    }

    private fun startUbuntu() {
        if (!U.installed(this)) {
            say("Сначала установи Ubuntu")
            return
        }
        askNotifications()
        opened = false
        startForegroundService(
            Intent(this, UbuntuService::class.java).setAction(UbuntuService.ACTION_START)
        )
        say("Запускаю Ubuntu…")
        waitAndOpen(3000, 600_000)
    }

    private fun stopUbuntu() {
        generation++
        waiting = false
        opened = false
        web.loadUrl("about:blank")
        startService(Intent(this, UbuntuService::class.java).setAction(UbuntuService.ACTION_STOP))
        setBarVisible(true)
        say("Остановлено")
    }

    private fun toggleKeyboard() {
        web.requestFocus()
        web.evaluateJavascript(
            "(function(){var b=document.getElementById('noVNC_keyboard_button');if(b)b.click();})()",
            null
        )
    }

    private fun toggleLog() {
        logVisible = !logVisible
        logScroll.visibility = if (logVisible) View.VISIBLE else View.GONE
        lastLogVersion = -1
    }

    private fun showInfo() {
        val pw = U.password(this)
        AlertDialog.Builder(this)
            .setTitle("Данные для входа")
            .setMessage(
                "SSH для Termius (только с этого телефона):\n" +
                    "Адрес: 127.0.0.1\nПорт: 2222\nПользователь: root\nПароль: $pw\n\n" +
                    "Чтобы Android не убивал Ubuntu в фоне, разреши работу без ограничений " +
                    "кнопкой «Работа в фоне» и отключи лимит дочерних процессов в " +
                    "«Параметрах разработчика»."
            )
            .setPositiveButton("Скопировать пароль") { _, _ ->
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("pw", pw))
                Toast.makeText(this, "Пароль скопирован", Toast.LENGTH_SHORT).show()
            }
            .setNeutralButton("Работа в фоне") { _, _ ->
                try {
                    startActivity(
                        Intent(
                            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                            Uri.parse("package:$packageName")
                        )
                    )
                } catch (e: Exception) {
                    startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                }
            }
            .setNegativeButton("Закрыть", null)
            .show()
    }


    // ---------- сервисы ----------

    private fun openSvcPanel() {
        svcSig = ""
        svcPanel.visibility = View.VISIBLE
        refreshSvc()
    }

    private fun refreshSvc() {
        val list = Svcs.load(this)
        val sig = list.joinToString("|") { it.name + ":" + (Bus.svcState[it.name] ?: "stopped") + it.auto }
        if (sig == svcSig) return
        svcSig = sig
        svcList.removeAllViews()
        if (list.isEmpty()) {
            svcList.addView(TextView(this).apply {
                text = "Пока пусто. Нажми «+ Добавить»: название, команда запуска (например " +
                    "python3 bot.py) и папка проекта в Ubuntu."
                setTextColor(0xFFCCCCCC.toInt())
                textSize = 14f
            })
        }
        for (s in list) {
            val st = Bus.svcState[s.name] ?: "stopped"
            val dot = when (st) {
                "running" -> "🟢"
                "restart" -> "🟠"
                else -> "⚫"
            }
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(6), 0, dp(6))
            }
            row.addView(
                TextView(this).apply {
                    text = "$dot ${s.name}"
                    textSize = 15f
                    setTextColor(Color.WHITE)
                },
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            )
            row.addView(styledButton(if (st == "stopped") "▶ Старт" else "■ Стоп") {
                toggleSvc(s, st == "stopped")
            })
            row.addView(styledButton("Лог") { showSvcLog(s) })
            row.addView(styledButton("✎") { editSvc(s) })
            svcList.addView(row)
        }
    }

    private fun toggleSvc(s: Svc, on: Boolean) {
        if (!U.installed(this)) {
            say("Сначала установи Ubuntu")
            return
        }
        val i = Intent(this, UbuntuService::class.java)
            .setAction(UbuntuService.ACTION_SVC)
            .putExtra("name", s.name)
            .putExtra("on", on)
        if (on) {
            askNotifications()
            startForegroundService(i)
        } else {
            startService(i)
        }
        svcSig = ""
    }

    private fun showSvcLog(s: Svc) {
        val tv = TextView(this).apply {
            text = Bus.slogSnapshot(s.name).ifEmpty { "Лога пока нет." }
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setPadding(dp(16), dp(8), dp(16), dp(8))
        }
        AlertDialog.Builder(this)
            .setTitle("Лог: ${s.name}")
            .setView(ScrollView(this).apply { addView(tv) })
            .setPositiveButton("Закрыть", null)
            .show()
    }

    private fun editSvc(old: Svc?) {
        val name = EditText(this).apply {
            hint = "Название (например, kuni)"
            setText(old?.name ?: "")
            setSingleLine()
        }
        val cmd = EditText(this).apply {
            hint = "Команда запуска (например, python3 bot.py)"
            setText(old?.cmd ?: "")
        }
        val dir = EditText(this).apply {
            hint = "Папка проекта (например, /root/kuni)"
            setText(old?.dir ?: "/root")
            setSingleLine()
        }
        val auto = CheckBox(this).apply {
            text = "Запускать вместе с Ubuntu"
            isChecked = old?.auto ?: true
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
            addView(name)
            addView(cmd)
            addView(dir)
            addView(auto)
        }
        val b = AlertDialog.Builder(this)
            .setTitle(if (old == null) "Новый сервис" else "Сервис ${old.name}")
            .setView(box)
            .setPositiveButton("Сохранить") { _, _ ->
                val n = name.text.toString().trim()
                val c = cmd.text.toString().trim()
                if (n.isEmpty() || c.isEmpty()) {
                    Toast.makeText(this, "Нужны название и команда", Toast.LENGTH_SHORT).show()
                } else {
                    val list = Svcs.load(this)
                    list.removeAll { it.name == n || it.name == old?.name }
                    list.add(Svc(n, c, dir.text.toString().trim().ifEmpty { "/root" }, auto.isChecked))
                    Svcs.save(this, list)
                    svcSig = ""
                }
            }
            .setNegativeButton("Отмена", null)
        if (old != null) {
            b.setNeutralButton("Удалить") { _, _ ->
                toggleSvc(old, false)
                val list = Svcs.load(this)
                list.removeAll { it.name == old.name }
                Svcs.save(this, list)
                svcSig = ""
            }
        }
        b.show()
    }

    // ---------- ожидание и показ рабочего стола ----------

    private fun waitAndOpen(delayMs: Long, timeoutMs: Long) {
        val gen = ++generation
        waiting = true
        thread {
            if (delayMs > 0) Thread.sleep(delayMs)
            val t0 = System.currentTimeMillis()
            while (gen == generation && System.currentTimeMillis() - t0 < timeoutMs) {
                if (alive()) {
                    ui.post { if (gen == generation) open() }
                    return@thread
                }
                val sec = (System.currentTimeMillis() - t0) / 1000
                ui.post { if (gen == generation) say("Жду рабочий стол… $sec с") }
                Thread.sleep(1500)
            }
            ui.post {
                if (gen == generation) {
                    waiting = false
                    say("Рабочий стол не отвечает. Открой «Лог»")
                }
            }
        }
    }

    private fun alive(): Boolean = try {
        val c = URL("http://127.0.0.1:6080/vnc.html").openConnection() as HttpURLConnection
        c.connectTimeout = 800
        c.readTimeout = 800
        val ok = c.responseCode == 200
        c.disconnect()
        ok
    } catch (e: Exception) {
        false
    }

    private fun open() {
        waiting = false
        opened = true
        web.loadUrl(
            "http://127.0.0.1:6080/vnc.html?autoconnect=true&resize=scale" +
                "&reconnect=true&reconnect_delay=1500&password=${U.password(this)}"
        )
        say("Готово")
        ui.postDelayed({ setBarVisible(false) }, 2500)
    }

    // ---------- вспомогательное ----------

    private fun setBarVisible(v: Boolean) {
        bar.visibility = if (v) View.VISIBLE else View.GONE
        reveal.visibility = if (v) View.GONE else View.VISIBLE
    }

    private fun say(t: String) {
        status.text = t
    }

    private fun styledButton(t: String, f: () -> Unit) = Button(this).apply {
        text = t
        isAllCaps = false
        textSize = 13f
        minHeight = 0
        minimumHeight = 0
        minWidth = 0
        minimumWidth = 0
        setTextColor(Color.WHITE)
        setBackgroundColor(0xFF2A2A2A.toInt())
        setPadding(dp(12), dp(6), dp(12), dp(6))
        setOnClickListener { f() }
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { rightMargin = dp(6) }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    @Suppress("DEPRECATION")
    private fun applyImmersive() {
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
    }
}

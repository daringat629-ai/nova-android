package dev.nova.ubuntumobile

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.net.HttpURLConnection
import java.net.URL
import java.security.SecureRandom
import kotlin.concurrent.thread

class MainActivity : Activity() {

    private val termuxPerm = "com.termux.permission.RUN_COMMAND"
    private val termuxHome = "/data/data/com.termux/files/home"
    private fun setupCmd(): String =
        "sh -c \"\$(curl -fsSL https://raw.githubusercontent.com/daringat629-ai/nova-android/ubuntu-mobile/scripts/termux-setup.sh)\" _ ${password()} ${geometry()}"

    private val ui = Handler(Looper.getMainLooper())
    private val prefs by lazy { getSharedPreferences("um", MODE_PRIVATE) }

    private lateinit var root: FrameLayout
    private lateinit var web: WebView
    private lateinit var bar: LinearLayout
    private lateinit var status: TextView
    private lateinit var reveal: TextView

    // Увеличивается при каждом новом ожидании, чтобы старые опросы сами останавливались.
    private var generation = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }

        web = WebView(this).apply {
            setBackgroundColor(Color.BLACK)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.setSupportZoom(false)
            webViewClient = WebViewClient()
            webChromeClient = WebChromeClient()
        }
        root.addView(web, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        status = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 12f
            text = "Нажми «Запуск»"
            setPadding(dp(8), 0, dp(8), 0)
            gravity = Gravity.CENTER_VERTICAL
        }
        bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(0xE6000000.toInt())
            setPadding(dp(6), dp(4), dp(6), dp(4))
            addView(btn("▶ Запуск") { start() })
            addView(btn("■ Стоп") { stop() })
            addView(btn("⌨") { toggleKeyboard() })
            addView(btn("Установка") { copySetup() })
            addView(btn("Termux") { openTermux() })
            addView(btn("✕") { setBarVisible(false) })
            addView(status, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
        root.addView(
            bar,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP)
        )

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

        // Если рабочий стол уже запущен с прошлого раза, подключаемся сразу.
        status.text = "Ищу запущенный рабочий стол…"
        waitAndOpen(password(), 0, 4000)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyImmersive()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        moveTaskToBack(true)
    }

    // ---------- действия ----------

    private fun start() {
        val pw = password()
        if (checkSelfPermission(termuxPerm) == PackageManager.PERMISSION_GRANTED && runTermux("up.sh")) {
            say("Поднимаю SSH и рабочий стол…")
            waitAndOpen(pw, 7000, 180_000)
        } else {
            // Без разрешения на запуск команд: стартуем вручную в Termux, приложение само подключится.
            say("Запусти в Termux: ~/ubuntu-mobile/up.sh")
            copyText("~/ubuntu-mobile/up.sh")
            Toast.makeText(this, "Команда скопирована. Вставь в Termux.", Toast.LENGTH_LONG).show()
            waitAndOpen(pw, 0, 300_000)
        }
    }

    private fun stop() {
        generation++
        web.loadUrl("about:blank")
        setBarVisible(true)
        if (checkSelfPermission(termuxPerm) == PackageManager.PERMISSION_GRANTED && runTermux("stop.sh")) {
            say("Остановлено")
        } else {
            say("Останови в Termux: ~/ubuntu-mobile/stop.sh")
            copyText("~/ubuntu-mobile/stop.sh")
        }
    }

    private fun openTermux() {
        val i = packageManager.getLaunchIntentForPackage("com.termux")
        if (i != null) startActivity(i) else say("Termux не найден")
    }

    private fun toggleKeyboard() {
        web.requestFocus()
        web.evaluateJavascript(
            "(function(){var b=document.getElementById('noVNC_keyboard_button');if(b)b.click();})()",
            null
        )
    }

    private fun copySetup() {
        copyText(setupCmd())
        Toast.makeText(this, "Команда установки скопирована. Вставь её в Termux.", Toast.LENGTH_LONG).show()
        say("Команда скопирована, вставь в Termux")
    }

    private fun copyText(t: String) {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("um", t))
    }

    // ---------- Termux ----------

    private fun runTermux(script: String, vararg args: String): Boolean {
        return try {
            val i = Intent("com.termux.RUN_COMMAND")
                .setClassName("com.termux", "com.termux.app.RunCommandService")
            i.putExtra("com.termux.RUN_COMMAND_PATH", "$termuxHome/ubuntu-mobile/$script")
            i.putExtra("com.termux.RUN_COMMAND_ARGUMENTS", args.toList().toTypedArray())
            i.putExtra("com.termux.RUN_COMMAND_WORKDIR", termuxHome)
            i.putExtra("com.termux.RUN_COMMAND_BACKGROUND", true)
            startForegroundService(i)
            true
        } catch (e: Exception) {
            say("Termux не отвечает: ${e.message}")
            false
        }
    }

    // ---------- ожидание и показ рабочего стола ----------

    private fun waitAndOpen(pw: String, delayMs: Long, timeoutMs: Long) {
        val gen = ++generation
        thread {
            if (delayMs > 0) Thread.sleep(delayMs)
            val t0 = System.currentTimeMillis()
            while (gen == generation && System.currentTimeMillis() - t0 < timeoutMs) {
                if (alive()) {
                    ui.post { if (gen == generation) open(pw) }
                    return@thread
                }
                val sec = (System.currentTimeMillis() - t0) / 1000
                ui.post { if (gen == generation) say("Жду рабочий стол… $sec с") }
                Thread.sleep(1500)
            }
            ui.post {
                if (gen == generation) say("Не запущено. Нажми «Запуск» или проверь «Установка»")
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

    private fun open(pw: String) {
        web.loadUrl(
            "http://127.0.0.1:6080/vnc.html?autoconnect=true&resize=scale" +
                "&reconnect=true&reconnect_delay=1500&password=$pw"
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

    // Постоянный пароль: создаётся один раз и передаётся в Termux командой установки.
    private fun password(): String {
        var pw = prefs.getString("pw", null)
        if (pw == null) {
            pw = randomPassword()
            prefs.edit().putString("pw", pw).apply()
        }
        return pw
    }

    private fun geometry(): String {
        val m = resources.displayMetrics
        val w = (maxOf(m.widthPixels, m.heightPixels) / 2).coerceIn(640, 1920) and 1.inv()
        val h = (minOf(m.widthPixels, m.heightPixels) / 2).coerceIn(360, 1080) and 1.inv()
        return "${w}x$h"
    }

    private fun randomPassword(): String {
        val chars = "abcdefghijkmnpqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val r = SecureRandom()
        return (1..8).map { chars[r.nextInt(chars.length)] }.joinToString("")
    }

    private fun btn(t: String, f: () -> Unit) = Button(this).apply {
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

    private fun lp(w: Int, h: Int) = FrameLayout.LayoutParams(w, h)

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

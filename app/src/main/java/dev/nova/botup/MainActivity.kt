package dev.nova.botup

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private val h = Handler(Looper.getMainLooper())
    private lateinit var status: TextView
    private lateinit var list: LinearLayout
    private lateinit var top: LinearLayout
    private var sig = ""

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun btn(t: String, f: () -> Unit) = Button(this).apply {
        text = t
        isAllCaps = false
        textSize = 13f
        setTextColor(Color.WHITE)
        setBackgroundColor(0xFF2A2A2A.toInt())
        setPadding(dp(10), 0, dp(10), 0)
        minHeight = dp(40)
        minimumHeight = dp(40)
        layoutParams = LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(6) }
        setOnClickListener { f() }
    }

    private fun txt(t: String, size: Float, color: Int) = TextView(this).apply {
        text = t
        textSize = size
        setTextColor(color)
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
            setPadding(dp(16), dp(40), dp(16), dp(12))
        }
        root.addView(txt("BotUp", 24f, Color.WHITE))
        status = txt("", 14f, 0xFFBBBBBB.toInt()).apply { setPadding(0, dp(4), 0, dp(8)) }
        root.addView(status)

        top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        root.addView(top)

        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(8), 0, dp(8))
        }
        bar.addView(btn("+ Бот") { edit(null) })
        bar.addView(btn("Данные") { info() })
        bar.addView(btn("Лог") { showLog("Лог BotUp", Bus.snapshot()) })
        root.addView(bar)

        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(ScrollView(this).apply { addView(list) }, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        tick.run()
    }

    override fun onPause() {
        h.removeCallbacks(tick)
        super.onPause()
    }

    private val tick = object : Runnable {
        override fun run() {
            refresh()
            h.postDelayed(this, 800)
        }
    }

    private fun refresh() {
        val inst = U.installed(this)
        val st = Bus.state
        status.text = when {
            st == "installing" -> "Устанавливаю Ubuntu… смотри «Лог»"
            !inst -> "Ubuntu ещё не установлена (~300 МБ, нужен интернет)"
            st == "running" -> "Работает. Ubuntu и SSH 127.0.0.1:2223"
            else -> "Остановлено"
        }
        val list = Svcs.load(this)
        val s = "$st$inst|" + list.joinToString("|") {
            it.name + (Bus.svcState[it.name] ?: "stopped") + it.auto
        }
        if (s == sig) return
        sig = s
        top.removeAllViews()
        if (!inst) {
            if (st != "installing") top.addView(btn("Установить Ubuntu") { install() })
        } else {
            top.addView(btn("▶ Поднять всё") { startAll() })
            top.addView(btn("■ Остановить всё") { stopAll() })
        }
        renderList(list)
    }

    private fun renderList(l: List<Svc>) {
        list.removeAllViews()
        if (l.isEmpty()) {
            list.addView(txt("Ботов нет. Нажми «+ Бот»: название, команда запуска (например python3 bot.py) и папка в Ubuntu.", 14f, 0xFFCCCCCC.toInt()))
        }
        for (s in l) {
            val st = Bus.svcState[s.name] ?: "stopped"
            val dot = when (st) { "running" -> "🟢"; "restart" -> "🟠"; else -> "⚫" }
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(6), 0, dp(6))
            }
            row.addView(txt("$dot ${s.name}", 16f, Color.WHITE), LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(btn(if (st == "stopped") "▶" else "■") { toggle(s, st == "stopped") })
            row.addView(btn("Лог") { showLog("Лог: ${s.name}", Bus.slogSnapshot(s.name)) })
            row.addView(btn("✎") { edit(s) })
            list.addView(row)
        }
    }

    private fun notif() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != 0
        ) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
    }

    private fun svcIntent(a: String) = Intent(this, UbuntuService::class.java).setAction(a)

    private fun install() {
        notif()
        startForegroundService(svcIntent(UbuntuService.ACTION_INSTALL))
    }

    private fun startAll() {
        notif()
        startForegroundService(svcIntent(UbuntuService.ACTION_START))
    }

    private fun stopAll() {
        startService(svcIntent(UbuntuService.ACTION_STOP))
    }

    private fun toggle(s: Svc, on: Boolean) {
        if (!U.installed(this)) {
            Toast.makeText(this, "Сначала установи Ubuntu", Toast.LENGTH_SHORT).show()
            return
        }
        val i = svcIntent(UbuntuService.ACTION_SVC).putExtra("name", s.name).putExtra("on", on)
        if (on) { notif(); startForegroundService(i) } else startService(i)
    }

    private fun showLog(title: String, text: String) {
        val tv = TextView(this).apply {
            this.text = text.ifEmpty { "Пока пусто." }
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setTextIsSelectable(true)
            setPadding(dp(16), dp(8), dp(16), dp(8))
        }
        val sv = ScrollView(this).apply { addView(tv) }
        AlertDialog.Builder(this).setTitle(title).setView(sv)
            .setPositiveButton("Закрыть", null).show()
        sv.post { sv.fullScroll(View.FOCUS_DOWN) }
    }

    private fun edit(old: Svc?) {
        val name = EditText(this).apply { hint = "Название (kuni)"; setText(old?.name ?: ""); setSingleLine() }
        val cmd = EditText(this).apply { hint = "Команда (python3 bot.py)"; setText(old?.cmd ?: "") }
        val dir = EditText(this).apply { hint = "Папка (/root/kuni)"; setText(old?.dir ?: "/root"); setSingleLine() }
        val auto = CheckBox(this).apply { text = "Запускать с «Поднять всё»"; isChecked = old?.auto ?: true }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
            addView(name); addView(cmd); addView(dir); addView(auto)
        }
        val d = AlertDialog.Builder(this)
            .setTitle(if (old == null) "Новый бот" else old.name)
            .setView(box)
            .setPositiveButton("Сохранить") { _, _ ->
                val n = name.text.toString().trim()
                val c = cmd.text.toString().trim()
                if (n.isEmpty() || c.isEmpty()) {
                    Toast.makeText(this, "Нужны название и команда", Toast.LENGTH_SHORT).show()
                } else {
                    val l = Svcs.load(this)
                    l.removeAll { it.name == n || it.name == old?.name }
                    l.add(Svc(n, c, dir.text.toString().trim().ifEmpty { "/root" }, auto.isChecked))
                    Svcs.save(this, l)
                    sig = ""
                }
            }
            .setNegativeButton("Отмена", null)
        if (old != null) d.setNeutralButton("Удалить") { _, _ ->
            toggle(old, false)
            val l = Svcs.load(this)
            l.removeAll { it.name == old.name }
            Svcs.save(this, l)
            sig = ""
        }
        d.show()
    }

    private fun info() {
        val pw = U.password(this)
        val tv = txt(
            "SSH из Termius:\nХост 127.0.0.1, порт 2223\nПользователь root\nПароль: $pw\n\n" +
                "Через SSH клонируй проекты и ставь зависимости, потом добавь бота кнопкой «+ Бот».",
            14f, Color.BLACK
        ).apply { setPadding(dp(20), dp(8), dp(20), 0); setTextIsSelectable(true) }
        AlertDialog.Builder(this).setTitle("Данные").setView(tv)
            .setPositiveButton("Копировать пароль") { _, _ ->
                (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                    .setPrimaryClip(ClipData.newPlainText("pw", pw))
            }
            .setNeutralButton("Работа в фоне") { _, _ -> battery() }
            .setNegativeButton("Закрыть", null).show()
    }

    private fun battery() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        val i = if (pm.isIgnoringBatteryOptimizations(packageName))
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        else Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName"))
        try { startActivity(i) } catch (e: Exception) {
            Toast.makeText(this, "Открой настройки батареи вручную", Toast.LENGTH_LONG).show()
        }
    }
}

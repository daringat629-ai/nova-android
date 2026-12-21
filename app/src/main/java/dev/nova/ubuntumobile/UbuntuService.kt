package dev.nova.ubuntumobile

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import kotlin.concurrent.thread

/** Держит Ubuntu и пользовательские сервисы живыми: перезапуск при падении, работа в фоне. */
class UbuntuService : Service() {

    companion object {
        const val ACTION_START = "dev.nova.ubuntumobile.START"
        const val ACTION_STOP = "dev.nova.ubuntumobile.STOP"
        const val ACTION_INSTALL = "dev.nova.ubuntumobile.INSTALL"
        const val ACTION_SVC = "dev.nova.ubuntumobile.SVC"
        private const val CH = "um"
    }

    @Volatile private var stopping = false
    @Volatile private var proc: Process? = null
    private var worker: Thread? = null
    private var wake: PowerManager.WakeLock? = null
    private val runners = HashMap<String, Runner>()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action ?: ACTION_START) {
            ACTION_STOP -> {
                stopAll()
                return START_NOT_STICKY
            }
            ACTION_INSTALL -> {
                goForeground("Устанавливаю Ubuntu…")
                if (worker?.isAlive != true) {
                    stopping = false
                    worker = thread { doInstall() }
                }
            }
            ACTION_SVC -> {
                val name = intent?.getStringExtra("name")
                val on = intent?.getBooleanExtra("on", true) ?: true
                if (name == null || !U.installed(this)) {
                    maybeIdle()
                    return START_NOT_STICKY
                }
                if (on) {
                    goForeground("Работают сервисы Ubuntu")
                    U.prefs(this).edit().putBoolean("want", true).apply()
                    wakeOn()
                    startSvc(name)
                } else {
                    stopSvc(name)
                    maybeIdle()
                }
            }
            else -> {
                if (!U.installed(this)) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                goForeground("Ubuntu работает. SSH: 127.0.0.1:2222")
                U.prefs(this).edit().putBoolean("want", true).apply()
                stopping = false
                if (worker?.isAlive != true) {
                    worker = thread { supervise() }
                }
                for (s in Svcs.load(this)) if (s.auto) startSvc(s.name)
            }
        }
        return START_STICKY
    }

    // ---------- Ubuntu: SSH и рабочий стол ----------

    private fun doInstall() {
        Bus.state = "installing"
        wakeOn()
        val ok = Installer.install(this) { Bus.log(it) }
        if (ok && !stopping) {
            goForeground("Ubuntu работает. SSH: 127.0.0.1:2222")
            U.prefs(this).edit().putBoolean("want", true).apply()
            supervise()
        } else {
            Bus.state = "idle"
            wakeOff()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun supervise() {
        Bus.state = "running"
        wakeOn()
        val pw = U.password(this)
        val geom = U.geometry(this)
        while (!stopping) {
            Bus.log("Запускаю Ubuntu…")
            try {
                val p = Proot.command(this, "/bin/bash", "/opt/um/um-run.sh", pw, geom).start()
                proc = p
                p.inputStream.bufferedReader().forEachLine { Bus.log(it) }
                val code = p.waitFor()
                if (stopping) break
                Bus.log("Ubuntu остановился (код $code). Перезапуск через 5 секунд…")
            } catch (e: Exception) {
                Bus.log("ОШИБКА запуска: ${e.javaClass.simpleName}: ${e.message}")
            }
            try {
                Thread.sleep(5000)
            } catch (e: InterruptedException) {
                break
            }
        }
        Bus.state = "idle"
    }

    // ---------- пользовательские сервисы ----------

    private inner class Runner(val svc: Svc) {
        @Volatile var stop = false
        @Volatile var proc: Process? = null
        val th: Thread = thread {
            var delay = 5000L
            Bus.svcState[svc.name] = "running"
            while (!stop) {
                val t0 = System.currentTimeMillis()
                Bus.slog(svc.name, "▶ запуск: ${svc.cmd}")
                try {
                    val dir = svc.dir.replace("'", "'\\''")
                    val p = Proot.command(
                        this@UbuntuService, "/bin/bash", "-lc", "cd '$dir' && ${svc.cmd}"
                    ).start()
                    proc = p
                    p.inputStream.bufferedReader().forEachLine { Bus.slog(svc.name, it) }
                    val code = p.waitFor()
                    if (stop) break
                    Bus.slog(svc.name, "■ завершился, код $code")
                } catch (e: Exception) {
                    Bus.slog(svc.name, "ОШИБКА: ${e.javaClass.simpleName}: ${e.message}")
                }
                val ran = System.currentTimeMillis() - t0
                delay = if (ran > 60_000) 5000L else minOf(delay * 2, 60_000L)
                Bus.svcState[svc.name] = "restart"
                Bus.slog(svc.name, "перезапуск через ${delay / 1000} с")
                try {
                    Thread.sleep(delay)
                } catch (e: InterruptedException) {
                    break
                }
                Bus.svcState[svc.name] = "running"
            }
            Bus.svcState[svc.name] = "stopped"
        }

        fun halt() {
            stop = true
            proc?.destroy()
            th.interrupt()
        }
    }

    @Synchronized
    private fun startSvc(name: String) {
        if (runners[name]?.th?.isAlive == true) return
        val svc = Svcs.load(this).firstOrNull { it.name == name } ?: return
        runners[name] = Runner(svc)
    }

    @Synchronized
    private fun stopSvc(name: String) {
        runners.remove(name)?.halt()
    }

    private fun maybeIdle() {
        val busy = synchronized(this) { runners.values.any { it.th.isAlive } }
        if (!busy && worker?.isAlive != true) stopAll()
    }

    // ---------- остановка ----------

    private fun stopAll() {
        stopping = true
        U.prefs(this).edit().putBoolean("want", false).apply()
        synchronized(this) {
            runners.values.forEach { it.halt() }
            runners.clear()
        }
        val p = proc
        if (p != null) {
            p.destroy()
            thread {
                Thread.sleep(2500)
                p.destroyForcibly()
            }
        }
        Bus.state = "idle"
        wakeOff()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        wakeOff()
        super.onDestroy()
    }

    private fun wakeOn() {
        if (wake == null) {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wake = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "um:run")
        }
        if (wake?.isHeld != true) wake?.acquire()
    }

    private fun wakeOff() {
        if (wake?.isHeld == true) wake?.release()
    }

    private fun goForeground(text: String) {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CH, "Ubuntu Mobile", NotificationManager.IMPORTANCE_LOW)
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, UbuntuService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        val n = Notification.Builder(this, CH)
            .setSmallIcon(R.drawable.ic_fg)
            .setContentTitle("Ubuntu Mobile")
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(true)
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, R.drawable.ic_fg), "Стоп", stop
                ).build()
            )
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, n)
        }
    }
}

/** После перезагрузки телефона сам поднимает Ubuntu и сервисы, если они были включены. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action == Intent.ACTION_BOOT_COMPLETED &&
            U.installed(c) && U.prefs(c).getBoolean("want", false)
        ) {
            c.startForegroundService(
                Intent(c, UbuntuService::class.java).setAction(UbuntuService.ACTION_START)
            )
        }
    }
}

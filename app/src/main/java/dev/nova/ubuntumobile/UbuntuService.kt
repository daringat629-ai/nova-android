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

/** Держит Ubuntu живым: свой процесс proot, перезапуск при падении, работа в фоне. */
class UbuntuService : Service() {

    companion object {
        const val ACTION_START = "dev.nova.ubuntumobile.START"
        const val ACTION_STOP = "dev.nova.ubuntumobile.STOP"
        const val ACTION_INSTALL = "dev.nova.ubuntumobile.INSTALL"
        private const val CH = "um"
    }

    @Volatile private var stopping = false
    @Volatile private var proc: Process? = null
    private var worker: Thread? = null
    private var wake: PowerManager.WakeLock? = null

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
            else -> {
                if (!U.installed(this)) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                goForeground("Ubuntu работает. SSH: 127.0.0.1:2222")
                U.prefs(this).edit().putBoolean("want", true).apply()
                if (worker?.isAlive != true) {
                    stopping = false
                    worker = thread { supervise() }
                }
            }
        }
        return START_STICKY
    }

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
        wakeOff()
    }

    private fun stopAll() {
        stopping = true
        U.prefs(this).edit().putBoolean("want", false).apply()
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

/** После перезагрузки телефона сам поднимает Ubuntu, если он был включён. */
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

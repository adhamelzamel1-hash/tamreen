package com.adham.tamreen

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

const val CH_REST = "rest_countdown"
const val CH_REST_DONE = "rest_done"

/**
 * The rest countdown lives here instead of inside the workout screen so it keeps running while the
 * screen is off or another tab is open. Values are mirrored into SharedPreferences so the number can
 * be recovered after the process is brought back, and RestService drives the notification.
 */
object RestTimer {

    var endAt by mutableLongStateOf(0L); private set
    var totalSec by mutableIntStateOf(0); private set
    var exId by mutableLongStateOf(-1L); private set
    var label by mutableStateOf(""); private set

    /** bumped once the moment a countdown reaches zero — the UI watches this for the "يلا" banner */
    var doneTick by mutableIntStateOf(0); private set

    private const val PREFS = "rest"

    val active get() = endAt > System.currentTimeMillis()
    val remain get() = ((endAt - System.currentTimeMillis()) / 1000L).toInt().coerceAtLeast(0)

    /** < 0 when nothing is running, so a ticker can tell "finished" from "cleared" */
    fun rawRemainMs(): Long = if (endAt <= 0L) -1L else endAt - System.currentTimeMillis()

    fun start(ctx: Context, secs: Int, ex: Long, name: String) {
        totalSec = secs
        endAt = System.currentTimeMillis() + secs * 1000L
        exId = ex
        label = name
        write(ctx)
        MainActivity.askNotif(ctx)
        RestService.run(ctx)
    }

    /** +/- moves the end moment by the delta; it never restarts the full duration */
    fun nudge(ctx: Context, delta: Int) {
        if (endAt <= 0L) return
        val rem = ((endAt - System.currentTimeMillis()) / 1000L).toInt() + delta
        if (rem <= 0) { stop(ctx); return }
        endAt = System.currentTimeMillis() + rem * 1000L
        if (rem > totalSec) totalSec = rem
        write(ctx)
    }

    fun stop(ctx: Context) {
        endAt = 0L; totalSec = 0; exId = -1L; label = ""
        write(ctx)
        RestService.halt(ctx)
    }

    /** called by the service when the countdown hits zero; keeps exId/label so the UI can name the set */
    fun complete(ctx: Context) {
        endAt = 0L
        doneTick++
        write(ctx)
    }

    /** restore a running countdown after the app comes back; safe to call on every open */
    fun load(ctx: Context) {
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val end = p.getLong("end", 0L)
        if (end <= 0L) return
        if (end > System.currentTimeMillis()) {
            endAt = end
            totalSec = p.getInt("total", 0)
            exId = p.getLong("ex", -1L)
            label = p.getString("label", "") ?: ""
            RestService.run(ctx)
        } else {
            p.edit().clear().apply()
        }
    }

    private fun write(ctx: Context) {
        val e = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        if (endAt <= 0L) e.clear() else e.putLong("end", endAt).putInt("total", totalSec)
            .putLong("ex", exId).putString("label", label)
        e.apply()
    }
}

/** foreground service: keeps the countdown notification alive and fires the alarm at zero */
class RestService : Service() {

    companion object {
        internal const val NOTIF = 91
        internal const val DONE = 92

        fun run(ctx: Context) {
            val i = Intent(ctx, RestService::class.java)
            try {
                if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i) else ctx.startService(i)
            } catch (e: Exception) {}
        }

        fun halt(ctx: Context) {
            try { ctx.stopService(Intent(ctx, RestService::class.java)) } catch (e: Exception) {}
            NotificationManagerCompat.from(ctx).cancel(NOTIF)
        }
    }

    private var scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private var loop: kotlinx.coroutines.Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Reminders.ensureChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (RestTimer.endAt <= 0L) RestTimer.load(this)
        if (!RestTimer.active) { stopSelf(startId); return START_NOT_STICKY }
        val n = build(RestTimer.remain)
        try {
            if (Build.VERSION.SDK_INT >= 34) startForeground(NOTIF, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            else startForeground(NOTIF, n)
        } catch (e: Exception) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        if (loop?.isActive != true) {
            if (!scope.isActive) scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
            loop = scope.launch { tick() }
        }
        return START_STICKY
    }

    private suspend fun tick() {
        var last = -1
        while (coroutineContext.isActive) {
            val ms = RestTimer.rawRemainMs()
            if (ms < 0) { stopSelf(); return }
            val rem = ((ms + 999) / 1000L).toInt().coerceAtLeast(0)
            if (rem <= 0) { withContext(Dispatchers.Main) { fire() }; return }
            if (rem != last) {
                last = rem
                try { NotificationManagerCompat.from(this).notify(NOTIF, build(rem)) } catch (e: Exception) {}
            }
            delay(1000)
        }
    }

    private fun fire() {
        val p = runCatching { Db.get(this).loadProfile() }.getOrNull()
        Feedback.restOver(this, p?.soundOn ?: true, p?.vibrateOn ?: true)
        val text = "يلا يا بطل — المجموعة الجاية${if (RestTimer.label.isEmpty()) "" else " بعد ${RestTimer.label}"}"
        val n = NotificationCompat.Builder(this, CH_REST_DONE)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("الراحة خلصت ⏱")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .addAction(0, "اسكت", stopIntent(DONE + 1, alert = true))
            .setContentIntent(openIntent(DONE))
            .build()
        try { NotificationManagerCompat.from(this).notify(DONE, n) } catch (e: SecurityException) {}
        RestTimer.complete(this)
        stopSelf()
    }

    private fun build(rem: Int): Notification {
        val name = if (RestTimer.label.isEmpty()) "راحة" else "راحة • ${RestTimer.label}"
        return NotificationCompat.Builder(this, CH_REST)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(name)
            .setContentText("فاضل ${mmss(rem)}")
            .setSilent(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setProgress(RestTimer.totalSec.coerceAtLeast(1), (RestTimer.totalSec - rem).coerceIn(0, RestTimer.totalSec), false)
            .setContentIntent(openIntent(NOTIF))
            .addAction(0, "إيقاف", stopIntent(NOTIF + 2))
            .setDeleteIntent(stopIntent(NOTIF + 1))
            .build()
    }

    /** the shade gets a real stop button, not just a swipe */
    private fun stopIntent(req: Int, alert: Boolean = false): PendingIntent {
        val i = Intent(this, RestStopReceiver::class.java)
        if (alert) i.putExtra("mode", "alert")
        return PendingIntent.getBroadcast(
            this, req, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun openIntent(id: Int): PendingIntent {
        val i = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("open_tab", "workout")
        }
        return PendingIntent.getActivity(this, id, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    override fun onDestroy() {
        loop?.cancel()
        scope.cancel()
        NotificationManagerCompat.from(this).cancel(NOTIF)
        super.onDestroy()
    }
}

/** swiping the countdown away, or either shade button, comes through here */
class RestStopReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val nm = NotificationManagerCompat.from(ctx)
        Feedback.stop(ctx)
        if (intent.getStringExtra("mode") == "alert") {
            nm.cancel(RestService.DONE)
        } else {
            RestTimer.stop(ctx)
            nm.cancel(RestService.NOTIF)
            nm.cancel(RestService.DONE)
        }
    }
}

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
        RestService.run(ctx)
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
    private var firedAt = 0L

    /**
     * Without this the phone dozes between ticks once the screen is off, and the end of the rest can
     * arrive many seconds late. It is released with the service and capped so it cannot leak.
     */
    private var wake: android.os.PowerManager.WakeLock? = null
    private var wakeUntil = 0L

    private fun releaseWake() {
        wakeUntil = 0L
        runCatching { wake?.let { if (it.isHeld) it.release() } }
        wake = null
    }

    /** held only for as long as the countdown plus a minute of slack, so it can never outlive the rest */
    private fun holdWake() {
        val left = (RestTimer.endAt - System.currentTimeMillis()).coerceAtLeast(0L) + 60_000L
        val until = android.os.SystemClock.elapsedRealtime() + left
        if (wake?.isHeld == true && until <= wakeUntil) return
        releaseWake()
        try {
            val pm = getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
            wake = pm.newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "tamreen:rest")
                .apply { acquire(left) }
            wakeUntil = until
        } catch (e: Exception) {}
    }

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
        holdWake()
        if (loop?.isActive != true) {
            if (!scope.isActive) scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
            loop = scope.launch { tick() }
        }
        return START_STICKY
    }

    private suspend fun tick() {
        var last = -1
        while (coroutineContext.isActive) {
            if (RestTimer.endAt <= 0L) { stopSelf(); return }
            val ms = RestTimer.rawRemainMs()
            if (ms <= 0L) { fire(); return }
            val rem = ((ms + 999) / 1000L).toInt()
            if (rem != last) {
                last = rem
                try { NotificationManagerCompat.from(this).notify(NOTIF, build(rem)) } catch (e: Exception) {}
            }
            delay(if (ms < 1200L) ms else 1000L)
        }
    }

    private fun fire() {
        val end = RestTimer.endAt
        if (end <= 0L || firedAt == end) return
        firedAt = end
        val p = runCatching { Db.get(this).loadProfile() }.getOrNull()
        runCatching { fireRestAlert(this, p?.soundOn ?: true, p?.vibrateOn ?: true) }
        RestTimer.complete(this)
        releaseWake()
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
            .addAction(0, "إيقاف", restStopIntent(this, NOTIF + 2))
            .setDeleteIntent(restStopIntent(this, NOTIF + 1))
            .build()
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
        releaseWake()
        NotificationManagerCompat.from(this).cancel(NOTIF)
        super.onDestroy()
    }
}

/** the shade gets a real stop button, not just a swipe */
internal fun restStopIntent(ctx: Context, req: Int, alert: Boolean = false): PendingIntent {
    val i = Intent(ctx, RestStopReceiver::class.java)
    if (alert) i.putExtra("mode", "alert")
    return PendingIntent.getBroadcast(
        ctx, req, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
}

/**
 * The moment a rest ends: tone, buzz and the heads-up. Both the service and the open workout screen
 * call this, because under doze the screen ticker can notice the zero first and the service never
 * reaches its own fire().
 */
internal fun fireRestAlert(ctx: Context, soundOn: Boolean, vibrateOn: Boolean) {
    Feedback.restOver(ctx, soundOn, vibrateOn)
    val text = "يلا يا بطل — المجموعة الجاية${if (RestTimer.label.isEmpty()) "" else " بعد ${RestTimer.label}"}"
    val open = Intent(ctx, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        putExtra("open_tab", "workout")
    }
    val n = NotificationCompat.Builder(ctx, CH_REST_DONE)
        .setSmallIcon(R.drawable.ic_launcher_foreground)
        .setContentTitle("الراحة خلصت ⏱")
        .setContentText(text)
        .setStyle(NotificationCompat.BigTextStyle().bigText(text))
        .setAutoCancel(true)
        .addAction(0, "اسكت", restStopIntent(ctx, RestService.DONE + 1, alert = true))
        .setContentIntent(
            PendingIntent.getActivity(
                ctx, RestService.DONE, open,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        )
        .build()
    try { NotificationManagerCompat.from(ctx).notify(RestService.DONE, n) } catch (e: Exception) {}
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

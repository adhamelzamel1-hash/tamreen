package com.adham.tamreen

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import java.util.Calendar

const val CH_WORKOUT = "workout_reminder"
const val CH_WEIGH = "weigh_reminder"

object Reminders {

    const val ACT_WORKOUT = "com.adham.tamreen.WORKOUT"
    const val ACT_WEIGH = "com.adham.tamreen.WEIGH"

    fun ensureChannels(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(CH_WORKOUT, "تذكير التمرين", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "تذكير بيوم التمرين في الوقت اللي حددته"
                }
            )
            nm.createNotificationChannel(
                NotificationChannel(CH_WEIGH, "تذكير الوزن", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "تذكير وزن نفسك 3 مرات كل أسبوع"
                }
            )
            nm.createNotificationChannel(
                NotificationChannel(CH_REST, "مؤقت الراحة", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "بيّن الوقت الفاضل في الراحة بين المجموعات"
                }
            )
            // the alert itself comes from Feedback, so the channel stays quiet on purpose
            nm.createNotificationChannel(
                NotificationChannel(CH_REST_DONE, "انتهت الراحة", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "تنبيه لما الراحة تخلص"
                    setSound(null, null)
                    enableVibration(false)
                }
            )
        }
    }

    private fun am(ctx: Context) = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    private fun pi(ctx: Context, action: String): PendingIntent {
        val i = Intent(ctx, ReminderReceiver::class.java).setAction(action)
        return PendingIntent.getBroadcast(
            ctx, if (action == ACT_WORKOUT) 11 else 12, i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** cancel both then set the next occurrence for whatever is switched on */
    fun scheduleAll(ctx: Context) {
        ensureChannels(ctx)
        val a = am(ctx)
        a.cancel(pi(ctx, ACT_WORKOUT))
        a.cancel(pi(ctx, ACT_WEIGH))
        val p = Db.get(ctx).loadProfile()
        if (p.workoutRemindOn) next(ctx, ACT_WORKOUT, p.workoutRemindTime, p.workoutRemindDays)?.let {
            a.set(AlarmManager.RTC_WAKEUP, it, pi(ctx, ACT_WORKOUT))
        }
        if (p.weighRemindOn) next(ctx, ACT_WEIGH, p.weighRemindTime, p.weighRemindDays)?.let {
            a.set(AlarmManager.RTC_WAKEUP, it, pi(ctx, ACT_WEIGH))
        }
    }

    /** ms epoch of the next weekday/time match strictly in the future */
    fun next(ctx: Context, action: String, hhmm: String, daysCsv: String): Long? {
        val days = daysCsv.split(",").mapNotNull { it.trim().toIntOrNull() }.toHashSet()
        if (days.isEmpty()) return null
        val h = hhmm.substringBefore(":").toIntOrNull() ?: return null
        val m = hhmm.substringAfter(":").toIntOrNull() ?: 0
        val now = Calendar.getInstance()
        for (skip in 0..7) {
            val c = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, skip)
                set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, m)
                set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }
            val dow = ((c.get(Calendar.DAY_OF_WEEK) + 5) % 7) + 1
            if (days.contains(dow) && c.timeInMillis > now.timeInMillis) return c.timeInMillis
        }
        return null
    }

    fun nextLabel(ctx: Context, action: String): String? {
        val p = Db.get(ctx).loadProfile()
        val (on, time, days) = when (action) {
            ACT_WORKOUT -> Triple(p.workoutRemindOn, p.workoutRemindTime, p.workoutRemindDays)
            else -> Triple(p.weighRemindOn, p.weighRemindTime, p.weighRemindDays)
        }
        if (!on) return null
        val t = next(ctx, action, time, days) ?: return null
        val c = Calendar.getInstance().apply { timeInMillis = t }
        val dow = ((c.get(Calendar.DAY_OF_WEEK) + 5) % 7) + 1
        return "${DOW[dow - 1]} $time"
    }

    private fun notify(ctx: Context, chId: String, id: Int, title: String, text: String) {
        ensureChannels(ctx)
        val open = Intent(ctx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("open_tab", if (chId == CH_WEIGH) "track" else "workout")
        }
        val content = PendingIntent.getActivity(ctx, id, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(ctx, chId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(content)
            .build()
        try { NotificationManagerCompat.from(ctx).notify(id, n) } catch (e: SecurityException) {}
    }

    fun fireWorkout(ctx: Context) {
        val day = Db.get(ctx).nextDay()
        val name = arDay(day, Db.get(ctx).days().firstOrNull { it.code == day }?.name ?: "")
        notify(ctx, CH_WORKOUT, 101, "وقت التمرين 💪", "يوم $day — $name. افتح تمرين وسجّل الشغل.")
        scheduleAll(ctx)
    }

    fun fireWeigh(ctx: Context) {
        notify(ctx, CH_WEIGH, 102, "وزن نفسك", "ادخل الوزن النهاردة عشان المتوسط الأسبوعي يفضل مظبوط.")
        scheduleAll(ctx)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        when (intent.action) {
            Reminders.ACT_WORKOUT -> Reminders.fireWorkout(ctx)
            Reminders.ACT_WEIGH -> Reminders.fireWeigh(ctx)
            else -> Reminders.scheduleAll(ctx)
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Reminders.scheduleAll(ctx)
    }
}

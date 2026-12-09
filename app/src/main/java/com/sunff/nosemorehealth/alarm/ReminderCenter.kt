package com.sunff.nosemorehealth.alarm

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.sunff.nosemorehealth.MainActivity
import com.sunff.nosemorehealth.R
import com.sunff.nosemorehealth.data.Graph
import com.sunff.nosemorehealth.domain.AlarmSlot
import com.sunff.nosemorehealth.domain.Confidence
import com.sunff.nosemorehealth.domain.ReminderPlanner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

/**
 * 预警的排程中心。
 *
 * 用 `setExactAndAllowWhileIdle` 而不是 WorkManager：Doze 下后者可能延迟几十分钟，
 * 等通知到的时候，人已经在床上了。这条预警的全部意义就在于时机。
 */
object ReminderCenter {

    const val CHANNEL_ID = "risk_window"
    const val ACTION_FIRE = "com.sunff.nosemorehealth.action.RISK_REMINDER"
    const val EXTRA_LABEL = "window_label"
    const val EXTRA_AT = "at_millis"
    const val EXTRA_SLOT = "slot_id"

    /** slotId 上限：8 天 × 每个时段一个，留足余量用来取消历史闹钟。 */
    private const val MAX_SLOT = 80

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.channel_risk_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.channel_risk_desc)
            setShowBadge(false)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PRIVATE
        }
        manager.createNotificationChannel(channel)
    }

    /**
     * 精确闹钟权限。
     *
     * `canScheduleExactAlarms()` 是 API 31 才有的方法，而 minSdk 是 26 —— 直接调用在
     * Android 8~10 上会 NoSuchMethodError。31 之前根本没有这个限制，所以一律返回 true。
     */
    fun canScheduleExact(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() ?: false
    }

    fun notificationsAllowed(context: Context): Boolean =
        context.getSystemService(NotificationManager::class.java)?.areNotificationsEnabled() ?: false

    /** 读库 + 重排，必须在 IO 线程。挂在这里而不是散在 UI 里，是为了只留一个入口。 */
    suspend fun refresh(context: Context) {
        val repo = Graph.repo(context)
        val settings = repo.settings.load()
        cancelAll(context)
        if (!settings.alertsEnabled) return

        // 画像按当前档案的**类目**取：换一段不必重新冷启动，但戒色的高危时段
        // 不该传染给戒酒。没有进行中的档案时退回全库（等同于旧行为）。
        val active = repo.profileFlow.first()
        val profile = if (active != null) {
            repo.riskProfileOfCategory(active.categoryId)
        } else {
            repo.riskProfile()
        }
        val windows = if (settings.alertsFromData && profile.confidence != Confidence.LOW) {
            profile.windows
        } else {
            emptyList()
        }
        val slots = ReminderPlanner.plan(
            now = System.currentTimeMillis(),
            zone = ZoneId.systemDefault(),
            fallbackMinutes = settings.fallbackMinutes,
            windows = windows
        )
        schedule(context, slots)
    }

    fun refreshAsync(context: Context) {
        ensureChannel(context)
        CoroutineScope(Dispatchers.IO).launch {
            runCatching { refresh(context) }
        }
    }

    fun schedule(context: Context, slots: List<AlarmSlot>) {
        val manager = context.getSystemService(AlarmManager::class.java) ?: return
        val exact = canScheduleExact(context)
        slots.forEach { slot ->
            val pending = pendingIntent(context, slot, PendingIntent.FLAG_UPDATE_CURRENT)
            runCatching {
                if (exact) {
                    manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, slot.atMillis, pending)
                } else {
                    // 没有精确闹钟权限时退一步：不精确，但至少会响，总比整条功能消失好。
                    manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, slot.atMillis, pending)
                }
            }
        }
    }

    /** 单条重排：通知响过之后，把同一个 slot 推到 7 天后，保证不打开 app 也不会断。 */
    fun rearmNextWeek(context: Context, atMillis: Long, slotId: Int, label: String) {
        val next = Instant.ofEpochMilli(atMillis)
            .atZone(ZoneId.systemDefault())
            .plusDays(7)
            .toInstant()
            .toEpochMilli()
        schedule(context, listOf(AlarmSlot(next, slotId, label)))
    }

    fun cancelAll(context: Context) {
        val manager = context.getSystemService(AlarmManager::class.java) ?: return
        for (slotId in 0..MAX_SLOT) {
            val intent = Intent(context, ReminderReceiver::class.java).setAction(ACTION_FIRE)
            val pending = PendingIntent.getBroadcast(
                context,
                slotId,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            ) ?: continue
            manager.cancel(pending)
            pending.cancel()
        }
    }

    fun notifyRisk(context: Context) {
        ensureChannel(context)
        val open = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(MainActivity.EXTRA_OPEN_RESCUE, true)
        }
        val content = PendingIntent.getActivity(
            context,
            1001,
            open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle(context.getString(R.string.reminder_title))
            .setContentText(context.getString(R.string.reminder_body))
            // 不写具体行为：锁屏预览、投屏、别人借手机，都不该看到用途。
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(content)
            .build()

        runCatching {
            context.getSystemService(NotificationManager::class.java)
                ?.notify(NOTIFICATION_ID, notification)
        }
    }

    private fun pendingIntent(context: Context, slot: AlarmSlot, flags: Int): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_FIRE
            putExtra(EXTRA_LABEL, slot.windowLabel)
            putExtra(EXTRA_AT, slot.atMillis)
            putExtra(EXTRA_SLOT, slot.slotId)
        }
        return PendingIntent.getBroadcast(
            context,
            slot.slotId,
            intent,
            flags or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private const val NOTIFICATION_ID = 2001
}

package com.sunff.nosemorehealth.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** 闹钟到点：发通知，并把同一条推到 7 天后，保证一周不开 app 也不会断线。 */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ReminderCenter.ACTION_FIRE) return

        val at = intent.getLongExtra(ReminderCenter.EXTRA_AT, 0L)
        val slotId = intent.getIntExtra(ReminderCenter.EXTRA_SLOT, 0)
        val label = intent.getStringExtra(ReminderCenter.EXTRA_LABEL).orEmpty()

        ReminderCenter.notifyRisk(context)
        if (at > 0L) {
            ReminderCenter.rearmNextWeek(context, at, slotId, label)
        }
    }
}

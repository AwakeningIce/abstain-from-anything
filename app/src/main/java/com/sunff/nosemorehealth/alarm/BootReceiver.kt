package com.sunff.nosemorehealth.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * 重启、改时间、改时区、重装之后，系统会把所有闹钟清空。
 * 这个 Receiver 唯一职责是把它们重新排一遍，否则"准时提醒"在第一次重启后就会静默失效。
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> ReminderCenter.refreshAsync(context)
        }
    }
}

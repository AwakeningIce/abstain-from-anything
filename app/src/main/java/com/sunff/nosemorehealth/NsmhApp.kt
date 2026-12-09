package com.sunff.nosemorehealth

import android.app.Application
import com.sunff.nosemorehealth.alarm.ReminderCenter
import com.sunff.nosemorehealth.data.QuotePack
import com.sunff.nosemorehealth.domain.Quotes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class NsmhApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // 每次冷启动重排未来 7 天：系统可能因为重启、改时间、清理后台把闹钟抹掉。
        ReminderCenter.refreshAsync(this)

        // 上次下载的文案包在磁盘上，开机就能用，不需要联网。
        CoroutineScope(Dispatchers.IO).launch {
            val cached = QuotePack.cached(this@NsmhApp)
            if (cached.isNotEmpty()) Quotes.installExtra(cached)
        }
    }
}

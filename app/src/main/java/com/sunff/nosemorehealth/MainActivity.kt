package com.sunff.nosemorehealth

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.sunff.nosemorehealth.ui.RootScreen
import com.sunff.nosemorehealth.ui.theme.NoSeMoreHealthTheme

class MainActivity : ComponentActivity() {

    /** 通知点进来时置为 true，RootScreen 据此直接打开救援页。 */
    private var rescueTicket by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        consume(intent)

        setContent {
            NoSeMoreHealthTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    RootScreen(rescueTicket = rescueTicket)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consume(intent)
    }

    private fun consume(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_OPEN_RESCUE, false) != true) return
        // 消费掉标记，旋转屏幕时不要重复弹一次救援页。
        intent.removeExtra(EXTRA_OPEN_RESCUE)
        rescueTicket += 1
    }

    companion object {
        const val EXTRA_OPEN_RESCUE = "open_rescue"
    }
}

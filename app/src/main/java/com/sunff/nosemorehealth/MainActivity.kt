package com.sunff.nosemorehealth

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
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
        /*
         * 这里不能用无参的 enableEdgeToEdge()。
         *
         * 无参版本等价于 SystemBarStyle.auto()，它按**系统**的夜间模式决定
         * 状态栏图标的深浅 —— 而本应用只有深色一种观感（Theme.kt 写死
         * darkColorScheme，不跟随系统）。系统若是浅色模式，它会把这几个图标
         * 刷成深色，深色图标压在 Ink0 上就是彻底看不见时间和电量。
         *
         * 所以显式固定成 dark()：深色背景 → 浅色图标，与主题无关。
         * 导航栏顺手给 Ink1，三键导航的按钮也不会跟内容糊在一起
         * （手势导航下那块本来就被 NavigationBar 的容器色占满，无差别）。
         */
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(NAV_BAR_SCRIM)
        )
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

        /** 与 ui/theme/Color.kt 的 Ink1 同值；这里不能用 Compose 的 Color，故写字面量。 */
        private val NAV_BAR_SCRIM = 0xFF171A18.toInt()
    }
}

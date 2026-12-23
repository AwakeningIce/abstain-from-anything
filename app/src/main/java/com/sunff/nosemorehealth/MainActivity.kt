package com.sunff.nosemorehealth

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sunff.nosemorehealth.ui.AppViewModel
import com.sunff.nosemorehealth.ui.RootScreen
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.surface.Surface
import com.haooz.nexioui.theme.NexioTheme
import com.sunff.nosemorehealth.ui.theme.MaterialLevels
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
         * 刷成深色，深色图标压在纯黑上就是彻底看不见时间和电量。
         *
         * 所以显式固定成 dark()：深色背景 → 浅色图标，与主题无关。
         * 导航栏这里先用纯黑兜底 —— 底下那层主题一组合出来就会按实际底色再改一次；
         * 先用黑，免得第一帧闪一条比页面亮的带子。
         */
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK)
        )
        consume(intent)

        setContent {
            // 同一个 Activity 里 viewModel() 复用实例，RootScreen 里拿到的是同一份。
            val vm: AppViewModel = viewModel()
            val settings by vm.settings.collectAsState()

            // 材质档由 NexioMaterial 全局持有，与 gallery 同一入口；设置页一改，全站控件即时重画。
            LaunchedEffect(settings.materialLevel) {
                NexioMaterial.level = MaterialLevels[settings.materialLevel.coerceIn(0, MaterialLevels.lastIndex)]
            }

            NoSeMoreHealthTheme(accentIndex = settings.accentIndex) {
                // 导航栏底色跟页面底一致（恒为纯黑），和手势条连成一片。
                val surface = NexioTheme.colorScheme.surface
                LaunchedEffect(surface) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.dark(surface.toArgb())
                    )
                }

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

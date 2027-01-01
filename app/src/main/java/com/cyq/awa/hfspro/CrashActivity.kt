package com.cyq.awa.hfspro

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.cyq.awa.hfspro.ui.CrashScreen
import com.cyq.awa.hfspro.ui.LocalAppToast
import ui.feice.mochi.basic.MochiToastHost
import ui.feice.mochi.basic.rememberMochiToastState
import ui.feice.mochi.theme.ColorSchemeMode
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.ThemeController
import ui.feice.mochi.utils.mochiEnableEdgeToEdge

class CrashActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        mochiEnableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val crashInfo = intent.getStringExtra("crash_info") ?: "未获取到崩溃信息"
        setContent {
            val controller = remember { ThemeController(ColorSchemeMode.MonetSystem) }
            val toast = rememberMochiToastState()
            MochiTheme(controller = controller) {
                CompositionLocalProvider(LocalAppToast provides toast) {
                    Box(Modifier.fillMaxSize()) {
                        CrashScreen(crashInfo)
                        MochiToastHost(state = toast)
                    }
                }
            }
        }
    }
}

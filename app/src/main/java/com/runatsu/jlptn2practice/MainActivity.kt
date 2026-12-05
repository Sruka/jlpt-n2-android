package com.runatsu.jlptn2practice

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.viewmodel.compose.viewModel
import com.runatsu.jlptn2practice.ui.App
import com.runatsu.jlptn2practice.ui.AppViewModel
import com.runatsu.jlptn2practice.ui.theme.JLPTN2Theme

/**
 * 入口：深色模式跟随系统（JLPTN2Theme 用 Material 3 动态配色，无手动切换）。
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            JLPTN2Theme {
                val viewModel: AppViewModel = viewModel()
                App(viewModel)
            }
        }
    }
}

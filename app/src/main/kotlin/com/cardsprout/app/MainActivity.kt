package com.cardsprout.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory

private val lightNavigationScrim = Color.argb(0xE6, 0xFF, 0xFF, 0xFF)
private val darkNavigationScrim = Color.argb(0x80, 0x1B, 0x1B, 0x1B)

class MainActivity : ComponentActivity() {

    private val viewModel: AppViewModel by viewModels {
        viewModelFactory {
            initializer {
                AppViewModel(AppStore(applicationContext.appDataStore))
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val isDark = isDark(viewModel.data?.theme)
            DisposableEffect(isDark) {
                styleSystemBars(isDark)
                onDispose {}
            }
            CardSproutTheme(isDark) {
                AppScreen(viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refresh()
    }

    private fun styleSystemBars(isDark: Boolean) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { isDark },
            navigationBarStyle = SystemBarStyle.auto(lightNavigationScrim, darkNavigationScrim) { isDark }
        )
    }
}

@Composable
private fun isDark(theme: ThemeChoice?): Boolean {
    return when (theme) {
        ThemeChoice.LIGHT -> false
        ThemeChoice.DARK -> true
        ThemeChoice.SYSTEM, null -> isSystemInDarkTheme()
    }
}

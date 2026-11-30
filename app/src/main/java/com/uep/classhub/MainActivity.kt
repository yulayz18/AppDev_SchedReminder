package com.uep.classhub

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.core.view.WindowCompat
import androidx.navigation.compose.rememberNavController
import com.uep.classhub.data.SettingsPreferences
import com.uep.classhub.navigation.ClassHubNavHost
import com.uep.classhub.ui.theme.ClassHubTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            val settings = remember { AppContainer.get(this@MainActivity.applicationContext).settingsPreferences }
            val mode by settings.themeMode.collectAsState()
            val darkTheme = when (mode) {
                SettingsPreferences.THEME_LIGHT -> false
                SettingsPreferences.THEME_DARK -> true
                else -> isSystemInDarkTheme()
            }

            DisposableEffect(darkTheme) {
                WindowCompat.getInsetsController(window, window.decorView)
                    .isAppearanceLightStatusBars = !darkTheme
                onDispose { }
            }

            ClassHubTheme(darkTheme = darkTheme) {
                val navController = rememberNavController()
                ClassHubNavHost(navController = navController)
            }
        }
    }
}

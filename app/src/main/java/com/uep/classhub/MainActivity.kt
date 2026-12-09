package com.uep.classhub

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.core.view.WindowCompat
import androidx.navigation.compose.rememberNavController
import com.uep.classhub.data.SettingsPreferences
import com.uep.classhub.navigation.ClassHubNavHost
import com.uep.classhub.ui.theme.ClassHubTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        // Draw edge-to-edge on every Android version so the system bars always
        // report their real insets. Scaffold/NavigationBar then keep the bottom
        // tabs above the gesture or 3-button area on every phone.
        enableEdgeToEdge()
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
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
                onDispose { }
            }

            ClassHubTheme(darkTheme = darkTheme) {
                // Rebuild the entire navigation graph whenever the signed-in account
                // changes. This clears every ViewModel and saved tab state, so a new
                // account can never display data from the previous account.
                val accountKey by AppContainer.accountKey.collectAsState()
                key(accountKey ?: AppContainer.currentUserKey(this@MainActivity)) {
                    val navController = rememberNavController()
                    ClassHubNavHost(navController = navController)
                }
            }
        }
    }
}

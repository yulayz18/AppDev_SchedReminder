package com.uep.classhub

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.navigation.NavHostController
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.composable
import androidx.navigation.createGraph
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.uep.classhub.navigation.Screen
import com.uep.classhub.navigation.navigateToTab
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NavigationBottomBarTest {

    private class ResumedLifecycleOwner : LifecycleOwner {
        private val registry = LifecycleRegistry(this).apply {
            currentState = Lifecycle.State.RESUMED
        }

        override val lifecycle: Lifecycle get() = registry
    }

    private fun createTestNavController(startDestination: String): NavHostController {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        lateinit var navController: NavHostController
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            navController = NavHostController(context).apply {
                setLifecycleOwner(ResumedLifecycleOwner())
                navigatorProvider.addNavigator(ComposeNavigator())
                graph = createGraph(startDestination = startDestination) {
                    composable(Screen.Home.route) {}
                    composable(Screen.Schedule.route) {}
                    composable(Screen.Tasks.route) {}
                    composable(Screen.Progress.route) {}
                    composable(Screen.Profile.route) {}
                }
            }
        }
        return navController
    }

    @Test
    fun navigateToTab_fromTasksBackToHome_returnsToHome() {
        val navController = createTestNavController(Screen.Home.route)
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            navigateToTab(navController, Screen.Tasks.route)
            assertEquals(Screen.Tasks.route, navController.currentDestination?.route)

            navigateToTab(navController, Screen.Home.route)
            assertEquals(Screen.Home.route, navController.currentDestination?.route)

            navigateToTab(navController, Screen.Schedule.route)
            navigateToTab(navController, Screen.Tasks.route)
            navigateToTab(navController, Screen.Progress.route)
            navigateToTab(navController, Screen.Profile.route)
            navigateToTab(navController, Screen.Home.route)
            assertEquals(Screen.Home.route, navController.currentDestination?.route)
        }
    }

    @Test
    fun navigateToTab_fromNonHomeStack_returnsToHome() {
        val navController = createTestNavController(Screen.Tasks.route)
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            assertEquals(Screen.Tasks.route, navController.currentDestination?.route)

            navigateToTab(navController, Screen.Home.route)
            assertEquals(Screen.Home.route, navController.currentDestination?.route)
        }
    }
}

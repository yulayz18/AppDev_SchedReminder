package com.uep.classhub.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import com.uep.classhub.AppContainer
import com.uep.classhub.ui.addclass.AddClassScreen
import com.uep.classhub.ui.auth.LoginScreen
import com.uep.classhub.ui.auth.SignUpScreen
import com.uep.classhub.ui.calendar.CalendarScreen
import com.uep.classhub.ui.details.ClassDetailsScreen
import com.uep.classhub.ui.home.HomeScreen
import com.uep.classhub.ui.notifications.NotificationsScreen
import com.uep.classhub.ui.onboarding.OnboardingScreen
import com.uep.classhub.ui.profile.ProfileScreen
import com.uep.classhub.ui.progress.ProgressScreen
import com.uep.classhub.ui.schedule.ScheduleScreen
import com.uep.classhub.ui.tasks.TasksScreen
import com.uep.classhub.ui.timer.StudyTimerScreen

sealed class Screen(val route: String) {
    object Onboarding : Screen("onboarding")
    object Login : Screen("login")
    object SignUp : Screen("signup")
    object Home : Screen("home")
    object Schedule : Screen("schedule")
    object Tasks : Screen("tasks")
    object Progress : Screen("progress")
    object Profile : Screen("profile")
    object AddClass : Screen("add")
    object EditClass : Screen("edit/{id}") {
        fun create(id: Long) = "edit/$id"
    }
    object Details : Screen("details/{id}") {
        fun create(id: Long) = "details/$id"
    }
    object Calendar : Screen("calendar")
    object Timer : Screen("timer")
    object Notifications : Screen("notifications")
}

/** One destination shown in the bottom bar. */
private data class BottomBarItem(
    val route: String,
    val label: String,
    val icon: ImageVector
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClassHubBottomBar(navController: NavHostController) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val items = listOf(
        BottomBarItem(Screen.Home.route, "Home", Icons.Filled.Home),
        BottomBarItem(Screen.Schedule.route, "Schedule", Icons.Filled.DateRange),
        BottomBarItem(Screen.Tasks.route, "Tasks", Icons.Filled.CheckCircle),
        BottomBarItem(Screen.Progress.route, "Progress", Icons.Filled.BarChart),
        BottomBarItem(Screen.Profile.route, "Profile", Icons.Filled.Person)
    )

    NavigationBar {
        items.forEach { item ->
            // A tab stays highlighted even if a nested route is on top.
            val selected = currentDestination?.hierarchy?.any { it.route == item.route } == true
            NavigationBarItem(
                selected = selected,
                onClick = { navigateToTab(navController, item.route) },
                icon = { Icon(item.icon, contentDescription = item.label) },
                label = {
                    Text(
                        item.label,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            )
        }
    }
}

/**
 * Navigates to a top-level bottom-bar tab on a single Home-rooted back stack.
 * Tapping Home pops directly back to Home while saving outgoing tab state.
 */
fun navigateToTab(navController: NavHostController, route: String) {
    if (navController.currentDestination?.route == route) return

    val hasHomeRoot = runCatching { navController.getBackStackEntry(Screen.Home.route) }.isSuccess
    if (route == Screen.Home.route) {
        if (hasHomeRoot) {
            navController.popBackStack(Screen.Home.route, inclusive = false, saveState = true)
        } else {
            navController.navigate(Screen.Home.route) {
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
            }
        }
        return
    }

    navController.navigate(route) {
        if (hasHomeRoot) {
            popUpTo(Screen.Home.route) { saveState = true }
        }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
fun ClassHubNavHost(navController: NavHostController) {
    val context = LocalContext.current
    val authRepository = remember { AppContainer.get(context).authRepository }
    val startDestination = remember {
        if (authRepository.currentUser() != null) Screen.Home.route else Screen.Onboarding.route
    }

    NavHost(navController, startDestination = startDestination) {
        composable(Screen.Onboarding.route) {
            OnboardingScreen(
                onLogin = { navController.navigate(Screen.Login.route) },
                onSignUp = { navController.navigate(Screen.SignUp.route) }
            )
        }

        composable(Screen.Login.route) {
            LoginScreen(
                onBack = { navController.navigateUp() },
                onSignUp = {
                    navController.navigate(Screen.SignUp.route) {
                        launchSingleTop = true
                    }
                },
                onSuccess = { navigateToHomeAfterAuth(navController) }
            )
        }

        composable(Screen.SignUp.route) {
            SignUpScreen(
                onBack = { navController.navigateUp() },
                onLogin = {
                    navController.navigate(Screen.Login.route) {
                        popUpTo(Screen.SignUp.route) { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onSuccess = { navigateToHomeAfterAuth(navController) }
            )
        }

        composable(Screen.Home.route) { HomeScreen(navController) }
        composable(Screen.Schedule.route) { ScheduleScreen(navController) }
        composable(Screen.Tasks.route) { TasksScreen(navController) }
        composable(Screen.Progress.route) { ProgressScreen(navController) }
        composable(Screen.Profile.route) { ProfileScreen(navController) }
        composable(Screen.Calendar.route) { CalendarScreen(navController) }
        composable(Screen.Timer.route) { StudyTimerScreen(navController) }
        composable(Screen.AddClass.route) { AddClassScreen(navController) }
        composable(Screen.Notifications.route) { NotificationsScreen(navController) }
        composable(Screen.Details.route) { backStack ->
            val id = backStack.arguments?.getString("id")!!.toLong()
            ClassDetailsScreen(navController, id)
        }
        composable(Screen.EditClass.route) { backStack ->
            val id = backStack.arguments?.getString("id")!!.toLong()
            AddClassScreen(navController, editId = id)
        }
    }
}

private fun navigateToHomeAfterAuth(navController: NavHostController) {
    navController.navigate(Screen.Home.route) {
        popUpTo(0) { inclusive = true }
        launchSingleTop = true
    }
}

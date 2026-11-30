package com.uep.classhub.ui.common

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.navigation.NavHostController
import com.uep.classhub.navigation.Screen

/** Goes back when possible; otherwise lands on Home so the button is never a no-op. */
fun NavHostController.backOrHome() {
    if (previousBackStackEntry != null) {
        navigateUp()
    } else {
        navigate(Screen.Home.route) { launchSingleTop = true }
    }
}

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

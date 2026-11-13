package com.aven.core.navigation

import androidx.navigation.NavController

fun NavController.navigateToSingleTop(route: String) {
    this.navigate(route) {
        launchSingleTop = true
        restoreState = true
    }
}

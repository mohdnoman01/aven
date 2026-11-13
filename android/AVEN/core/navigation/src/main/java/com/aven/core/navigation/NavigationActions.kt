package com.aven.core.navigation

import androidx.navigation.NavHostController

class NavigationActions(val navController: NavHostController) {
    fun navigateToHome() {
        navController.navigate(NavigationDestination.Home.route) {
            popUpTo(NavigationDestination.Splash.route) { inclusive = true }
        }
    }

    fun navigateToLogin() {
        navController.navigate(NavigationDestination.Login.route)
    }

    fun popBackStack() {
        navController.popBackStack()
    }
}

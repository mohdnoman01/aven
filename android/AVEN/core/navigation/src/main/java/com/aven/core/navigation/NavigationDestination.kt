package com.aven.core.navigation

sealed class NavigationDestination(val route: String) {
    data object Splash : NavigationDestination("splash")
    data object Login : NavigationDestination("login")
    data object SignUp : NavigationDestination("signup")
    data object Welcome : NavigationDestination("welcome")
    data object Home : NavigationDestination("home")
    data object Discovery : NavigationDestination("discovery")
    data object Community : NavigationDestination("community")
    data object Chat : NavigationDestination("chat")
    data object Profile : NavigationDestination("profile")
    data object Settings : NavigationDestination("settings")
}

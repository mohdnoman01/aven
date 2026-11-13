package com.aven.core.navigation

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.aven.core.ui.splash.SplashScreen

@Composable
fun NavigationGraph(
    navController: NavHostController,
    startDestination: String = NavigationDestination.Splash.route
) {
    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {
        composable(NavigationDestination.Splash.route) {
            SplashScreen(
                onSplashFinished = {
                    navController.navigate(NavigationDestination.Login.route) {
                        popUpTo(NavigationDestination.Splash.route) {
                            inclusive = true
                        }
                    }
                }
            )
        }
        composable(NavigationDestination.Login.route) {
            Text("Login Screen PlaceHolder")
        }
        composable(NavigationDestination.Home.route) {
            Text("Home Screen PlaceHolder")
        }
    }
}

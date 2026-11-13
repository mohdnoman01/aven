package com.aven.app.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import com.aven.core.navigation.NavigationGraph

@Composable
fun AppNavigation(
    navController: NavHostController = rememberNavController()
) {
    NavigationGraph(navController = navController)
}

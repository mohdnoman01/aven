package com.aven.app.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.aven.app.AppViewModel
import com.aven.core.designsystem.components.AvenButton
import com.aven.core.designsystem.components.AvenWordmarkHorizontal
import com.aven.core.designsystem.theme.DarkIndigoBackground
import com.aven.core.designsystem.theme.MintAccent
import com.aven.core.designsystem.theme.TextSecondary
import com.aven.core.domain.model.AuthState
import com.aven.core.model.User
import com.aven.core.navigation.NavigationDestination
import com.aven.core.ui.splash.SplashScreen
import com.aven.feature.auth.login.LoginScreen
import com.aven.feature.auth.reset.ResetPasswordScreen
import com.aven.feature.auth.signup.SignUpScreen
import com.aven.feature.auth.verify.VerifyEmailScreen

@Composable
fun AppNavigation(viewModel: AppViewModel = hiltViewModel()) {
    val navController = rememberNavController()
    val authState by viewModel.authState.collectAsState()
    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route
    var splashFinished by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(splashFinished, authState, currentRoute) {
        if (!splashFinished) return@LaunchedEffect

        when (val state = authState) {
            AuthState.Loading -> Unit
            is AuthState.Authenticated -> when (currentRoute) {
                NavigationDestination.Splash.route -> navController.navigate(
                    NavigationDestination.Home.route
                ) {
                    popUpTo(NavigationDestination.Splash.route) { inclusive = true }
                }
                NavigationDestination.Login.route,
                NavigationDestination.SignUp.route,
                NavigationDestination.VerifyEmail.route -> {
                    navController.popAuthScreens()
                    navController.navigate(NavigationDestination.Home.route) {
                        launchSingleTop = true
                    }
                }
                else -> Unit
            }
            is AuthState.Unverified -> {
                if (
                    currentRoute != NavigationDestination.VerifyEmail.route &&
                    currentRoute != NavigationDestination.ResetPassword.route
                ) {
                    navController.navigate(
                        NavigationDestination.VerifyEmail.createRoute(state.user.email)
                    ) {
                        when (currentRoute) {
                            NavigationDestination.Splash.route -> popUpTo(
                                NavigationDestination.Splash.route
                            ) { inclusive = true }
                            NavigationDestination.Home.route -> popUpTo(
                                NavigationDestination.Home.route
                            ) { inclusive = true }
                            else -> Unit
                        }
                        launchSingleTop = true
                    }
                }
            }
            AuthState.Unauthenticated -> when (currentRoute) {
                NavigationDestination.Splash.route -> navController.navigate(
                    NavigationDestination.Login.route
                ) {
                    popUpTo(NavigationDestination.Splash.route) { inclusive = true }
                }
                NavigationDestination.Home.route -> navController.navigate(
                    NavigationDestination.Login.route
                ) {
                    popUpTo(NavigationDestination.Home.route) { inclusive = true }
                }
                else -> Unit
            }
            AuthState.NetworkError -> Unit
        }
    }

    if (splashFinished && authState == AuthState.NetworkError) {
        SessionErrorScreen(
            onRetry = viewModel::retrySessionRestore,
            onLogout = viewModel::logout
        )
    } else {
        NavHost(
            navController = navController,
            startDestination = NavigationDestination.Splash.route
        ) {
        composable(NavigationDestination.Splash.route) {
            SplashScreen(onSplashFinished = { splashFinished = true })
        }
        composable(NavigationDestination.Login.route) {
            LoginScreen(
                onSignUpClick = {
                    navController.navigate(NavigationDestination.SignUp.route)
                },
                onForgotPasswordClick = { email ->
                    navController.navigate(NavigationDestination.ResetPassword.createRoute(email))
                },
                onVerifyEmailClick = { email ->
                    navController.navigate(NavigationDestination.VerifyEmail.createRoute(email))
                }
            )
        }
        composable(NavigationDestination.SignUp.route) {
            SignUpScreen(
                onBack = { navController.popBackStack() },
                onRegistered = { email ->
                    navController.navigate(NavigationDestination.VerifyEmail.createRoute(email)) {
                        popUpTo(NavigationDestination.SignUp.route) { inclusive = true }
                    }
                }
            )
        }
        composable(
            route = NavigationDestination.VerifyEmail.route,
            arguments = listOf(
                navArgument(NavigationDestination.VerifyEmail.ARG_EMAIL) {
                    type = NavType.StringType
                }
            )
        ) { entry ->
            VerifyEmailScreen(
                email = entry.arguments
                    ?.getString(NavigationDestination.VerifyEmail.ARG_EMAIL)
                    .orEmpty(),
                onBack = { navController.popBackStack() }
            )
        }
        composable(
            route = NavigationDestination.ResetPassword.route,
            arguments = listOf(
                navArgument(NavigationDestination.ResetPassword.ARG_EMAIL) {
                    type = NavType.StringType
                    defaultValue = ""
                }
            )
        ) { entry ->
            ResetPasswordScreen(
                email = entry.arguments
                    ?.getString(NavigationDestination.ResetPassword.ARG_EMAIL)
                    .orEmpty(),
                onBack = { navController.popBackStack() },
                onResetComplete = {
                    navController.navigate(NavigationDestination.Login.route) {
                        popUpTo(NavigationDestination.Login.route) { inclusive = true }
                    }
                }
            )
        }
        composable(NavigationDestination.Home.route) {
            HomeScreen(
                user = (authState as? AuthState.Authenticated)?.user,
                onLogout = viewModel::logout
            )
        }
        }
    }
}

private val authRoutes = setOf(
    NavigationDestination.Login.route,
    NavigationDestination.SignUp.route,
    NavigationDestination.VerifyEmail.route,
    NavigationDestination.ResetPassword.route
)

private fun NavHostController.popAuthScreens() {
    while (currentBackStackEntry?.destination?.route in authRoutes) {
        if (!popBackStack()) break
    }
}

@Composable
private fun SessionErrorScreen(onRetry: () -> Unit, onLogout: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkIndigoBackground)
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AvenWordmarkHorizontal(iconSize = 48.dp, showTagline = false)
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = "We couldn't restore your session.",
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Your session is still saved on this device. Check your connection and try again.",
            color = TextSecondary,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(24.dp))
        AvenButton(text = "Try again", onClick = onRetry)
        Spacer(modifier = Modifier.height(8.dp))
        TextButton(onClick = onLogout) {
            Text(text = "Sign out", color = MintAccent)
        }
    }
}

@Composable
private fun HomeScreen(user: User?, onLogout: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkIndigoBackground)
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AvenWordmarkHorizontal(iconSize = 48.dp, showTagline = false)
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = "You're in, ${user?.username ?: "friend"}.",
            style = MaterialTheme.typography.headlineSmall
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Home arrives in the next milestone.",
            color = TextSecondary,
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(modifier = Modifier.height(32.dp))
        AvenButton(text = "Sign out", onClick = onLogout)
    }
}

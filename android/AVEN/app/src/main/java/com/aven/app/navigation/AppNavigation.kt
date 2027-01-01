package com.aven.app.navigation

import android.app.Activity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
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
import com.aven.app.BuildConfig
import com.aven.core.designsystem.components.AvenBottomBar
import com.aven.core.designsystem.components.AvenButton
import com.aven.core.designsystem.components.AvenGradientBackground
import com.aven.core.designsystem.components.AvenWordmarkHorizontal
import com.aven.core.designsystem.theme.MintAccent
import com.aven.core.designsystem.theme.TextSecondary
import com.aven.core.domain.model.AuthState
import com.aven.core.navigation.NavigationDestination
import com.aven.core.ui.splash.SplashScreen
import com.aven.feature.auth.login.LoginScreen
import com.aven.feature.auth.reset.ResetPasswordScreen
import com.aven.feature.auth.signup.SignUpScreen
import com.aven.feature.auth.verify.VerifyEmailScreen
import com.aven.feature.auth.verify.VerifyPhoneScreen
import com.aven.feature.chat.ChatScreen
import com.aven.feature.chat.FriendsScreen
import com.aven.feature.community.CommunityScreen
import com.aven.feature.discovery.DiscoveryScreen
import com.aven.feature.home.HomeScreen
import com.aven.feature.onboarding.WelcomeScreen
import com.aven.feature.community.RoomInfoScreen
import com.aven.feature.profile.ProfileScreen
import com.aven.feature.profile.PublicProfileScreen
import com.aven.feature.profile.ProfileViewModel
import com.aven.feature.settings.NotificationsScreen
import com.aven.feature.settings.SettingsScreen

@Composable
fun AppNavigation(viewModel: AppViewModel = hiltViewModel()) {
    val navController = rememberNavController()
    val authState by viewModel.authState.collectAsState()
    val hasSeenWelcome by viewModel.hasSeenWelcome.collectAsState()
    val profileViewModel: ProfileViewModel = hiltViewModel()
    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route
    var splashFinished by rememberSaveable { mutableStateOf(false) }

    // Push deep links (aven://room/<id>) arrive as activity intents; route
    // them once the session is authenticated.
    val deepLinkUri = (LocalContext.current as? Activity)?.intent?.data
    var deepLinkHandled by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(deepLinkUri, authState, splashFinished) {
        val uri = deepLinkUri ?: return@LaunchedEffect
        if (deepLinkHandled || !splashFinished) return@LaunchedEffect
        if (authState !is AuthState.Authenticated) return@LaunchedEffect
        if (uri.host == "room") {
            val roomId = uri.lastPathSegment ?: return@LaunchedEffect
            navController.navigate(
                NavigationDestination.ChatRoom.createRoute(roomId, "Messages")
            ) { launchSingleTop = true }
            deepLinkHandled = true
        }
    }

    LaunchedEffect(splashFinished, authState, currentRoute, hasSeenWelcome) {
        if (!splashFinished) return@LaunchedEffect
        val route = currentRoute ?: return@LaunchedEffect

        when (val state = authState) {
            AuthState.Loading -> Unit
            is AuthState.Authenticated -> {
                if (
                    route == NavigationDestination.Splash.route ||
                    route == NavigationDestination.Welcome.route ||
                    route in authRoutes
                ) {
                    navController.navigateClearingStack(NavigationDestination.Home.route)
                }
            }
            is AuthState.Unverified -> {
                if (
                    route != NavigationDestination.VerifyEmail.route &&
                    route != NavigationDestination.ResetPassword.route &&
                    route != NavigationDestination.Login.route
                ) {
                    navController.navigateClearingStack(
                        NavigationDestination.VerifyEmail.createRoute(state.user.email)
                    )
                }
            }
            AuthState.Unauthenticated -> {
                when (route) {
                    NavigationDestination.Splash.route -> navController.navigateClearingStack(
                        if (hasSeenWelcome) {
                            NavigationDestination.Login.route
                        } else {
                            NavigationDestination.Welcome.route
                        }
                    )
                    NavigationDestination.Settings.route,
                    NavigationDestination.FindFriends.route,
                    NavigationDestination.ChatRoom.route,
                    NavigationDestination.Notifications.route,
                    NavigationDestination.CommunityDiscussions.route,
                    NavigationDestination.CommunityPosts.route,
                    NavigationDestination.Insights.route,
                    in mainRoutes -> navController.navigateClearingStack(
                        if (hasSeenWelcome) {
                            NavigationDestination.Login.route
                        } else {
                            NavigationDestination.Welcome.route
                        }
                    )
                    else -> Unit
                }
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
        Scaffold(
            bottomBar = {
                if (currentRoute in mainRoutes) {
                    AvenBottomBar(
                        currentRoute = currentRoute,
                        onNavigateToRoute = { route ->
                            navController.navigateToTab(route)
                        }
                    )
                }
            }
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = NavigationDestination.Splash.route,
                modifier = Modifier.padding(innerPadding)
            ) {
                composable(NavigationDestination.Splash.route) {
                    SplashScreen(onSplashFinished = { splashFinished = true })
                }
                composable(NavigationDestination.Welcome.route) {
                    WelcomeScreen(
                        onGetStarted = {
                            viewModel.completeWelcome()
                            navController.navigateClearingStack(
                                NavigationDestination.Login.route
                            )
                        },
                        onSignIn = {
                            viewModel.completeWelcome()
                            navController.navigateClearingStack(
                                NavigationDestination.Login.route
                            )
                        }
                    )
                }
                composable(NavigationDestination.Login.route) {
                    LoginScreen(
                        onSignUpClick = {
                            navController.navigate(NavigationDestination.SignUp.route)
                        },
                        onForgotPasswordClick = { email ->
                            navController.navigate(
                                NavigationDestination.ResetPassword.createRoute(email)
                            )
                        },
                        onVerifyEmailClick = { email ->
                            navController.navigate(
                                NavigationDestination.VerifyEmail.createRoute(email)
                            )
                        }
                    )
                }
                composable(NavigationDestination.SignUp.route) {
                    SignUpScreen(
                        onBack = { navController.popBackStack() },
                        onRegistered = { email ->
                            navController.navigate(
                                NavigationDestination.VerifyEmail.createRoute(email)
                            ) {
                                popUpTo(NavigationDestination.SignUp.route) { inclusive = true }
                            }
                        },
                        onPhoneOtpSent = { phone ->
                            navController.navigate(
                                NavigationDestination.VerifyPhone.createRoute(phone)
                            ) {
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
                    route = NavigationDestination.VerifyPhone.route,
                    arguments = listOf(
                        navArgument(NavigationDestination.VerifyPhone.ARG_PHONE) {
                            type = NavType.StringType
                        }
                    )
                ) { entry ->
                    VerifyPhoneScreen(
                        phone = entry.arguments
                            ?.getString(NavigationDestination.VerifyPhone.ARG_PHONE)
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
                        onOpenDiscussions = {
                            navController.navigate(NavigationDestination.CommunityDiscussions.route)
                        },
                        onOpenCommunityPosts = { communityId, name ->
                            navController.navigate(
                                NavigationDestination.CommunityPosts.createRoute(communityId, name)
                            )
                        },
                        onOpenCommunity = {
                            navController.navigateToTab(NavigationDestination.Community.route)
                        },
                        onOpenRoom = { roomId, roomName ->
                            navController.navigate(
                                NavigationDestination.ChatRoom.createRoute(roomId, roomName)
                            )
                        },
                        onOpenChat = {
                            navController.navigateToTab(NavigationDestination.Chat.route)
                        },
                        onOpenNotifications = {
                            navController.navigate(NavigationDestination.Notifications.route)
                        },
                        onOpenSettings = {
                            navController.navigate(NavigationDestination.Settings.route)
                        }
                    )
                }
                composable(NavigationDestination.Discovery.route) {
                    DiscoveryScreen(
                        onOpenRoom = { roomId, roomName ->
                            navController.navigate(
                                NavigationDestination.ChatRoom.createRoute(roomId, roomName)
                            )
                        },
                        onOpenPublicProfile = { userId ->
                            navController.navigate(
                                NavigationDestination.PublicProfile.createRoute(userId)
                            )
                        }
                    )
                }
                composable(NavigationDestination.Community.route) {
                    CommunityScreen(
                        onOpenDiscovery = {
                            navController.navigateToTab(NavigationDestination.Discovery.route)
                        },
                        onOpenRoom = { roomId, roomName ->
                            navController.navigate(
                                NavigationDestination.ChatRoom.createRoute(roomId, roomName)
                            )
                        },
                        onOpenDiscussions = {
                            navController.navigate(NavigationDestination.CommunityDiscussions.route)
                        }
                    )
                }
                composable(NavigationDestination.Chat.route) {
                    ChatScreen(
                        onOpenCommunity = {
                            navController.navigateToTab(NavigationDestination.Community.route)
                        },
                        onOpenFriends = {
                            navController.navigate(NavigationDestination.FindFriends.route)
                        },
                        onOpenChat = { roomId, roomName ->
                            navController.navigate(
                                NavigationDestination.ChatRoom.createRoute(roomId, roomName)
                            )
                        }
                    )
                }
                composable(NavigationDestination.FindFriends.route) {
                    FriendsScreen(
                        onBack = { navController.popBackStack() },
                        onOpenChat = { roomId, roomName ->
                            navController.navigate(
                                NavigationDestination.ChatRoom.createRoute(roomId, roomName)
                            )
                        },
                        onOpenPublicProfile = { userId ->
                            navController.navigate(
                                NavigationDestination.PublicProfile.createRoute(userId)
                            )
                        }
                    )
                }
                composable(
                    route = NavigationDestination.PublicProfile.route,
                    arguments = listOf(
                        navArgument(NavigationDestination.PublicProfile.ARG_USER_ID) {
                            type = NavType.StringType
                        }
                    )
                ) {
                    PublicProfileScreen(
                        onBack = { navController.popBackStack() },
                        onOpenChat = { roomId, roomName ->
                            navController.navigate(
                                NavigationDestination.ChatRoom.createRoute(roomId, roomName)
                            )
                        }
                    )
                }
                composable(
                    route = NavigationDestination.ChatRoom.route,
                    arguments = listOf(
                        navArgument(NavigationDestination.ChatRoom.ARG_ROOM_ID) {
                            type = NavType.StringType
                        },
                        navArgument(NavigationDestination.ChatRoom.ARG_NAME) {
                            type = NavType.StringType
                            defaultValue = ""
                        }
                    )
                ) { entry ->
                    ChatScreen(
                        roomId = entry.arguments
                            ?.getString(NavigationDestination.ChatRoom.ARG_ROOM_ID),
                        roomName = entry.arguments
                            ?.getString(NavigationDestination.ChatRoom.ARG_NAME),
                        currentUserId = (authState as? AuthState.Authenticated)?.user?.id,
                        onBack = { navController.popBackStack() },
                        onOpenCommunity = {
                            navController.navigateToTab(NavigationDestination.Community.route)
                        },
                        onOpenRoomInfo = { infoRoomId ->
                            navController.navigate(
                                NavigationDestination.RoomInfo.createRoute(infoRoomId)
                            )
                        }
                    )
                }
                composable(
                    route = NavigationDestination.RoomInfo.route,
                    arguments = listOf(
                        navArgument(NavigationDestination.RoomInfo.ARG_ROOM_ID) {
                            type = NavType.StringType
                        }
                    )
                ) { entry ->
                    RoomInfoScreen(
                        roomId = entry.arguments
                            ?.getString(NavigationDestination.RoomInfo.ARG_ROOM_ID).orEmpty(),
                        onBack = { navController.popBackStack() },
                        onOpenPublicProfile = { userId ->
                            navController.navigate(
                                NavigationDestination.PublicProfile.createRoute(userId)
                            )
                        }
                    )
                }
                composable(NavigationDestination.Profile.route) {
                    ProfileScreen(
                        user = (authState as? AuthState.Authenticated)?.user,
                        onOpenSettings = {
                            navController.navigate(NavigationDestination.Settings.route)
                        },
                        viewModel = profileViewModel
                    )
                }
                composable(NavigationDestination.Settings.route) {
                    SettingsScreen(
                        user = (authState as? AuthState.Authenticated)?.user,
                        onBack = { navController.popBackStack() },
                        onLogout = viewModel::logout,
                        onOpenInsights = {
                            navController.navigate(NavigationDestination.Insights.route)
                        },
                        appVersion = BuildConfig.VERSION_NAME,
                        viewModel = profileViewModel
                    )
                }
                composable(NavigationDestination.Notifications.route) {
                    NotificationsScreen(
                        onBack = { navController.popBackStack() },
                        onOpenNotification = { item ->
                            val roomId = item.roomId
                            val communityId = item.communityId
                            when {
                                roomId != null -> navController.navigate(
                                    NavigationDestination.ChatRoom.createRoute(
                                        roomId,
                                        item.roomName?.takeIf { it.isNotBlank() } ?: "Messages"
                                    )
                                ) { launchSingleTop = true }
                                communityId != null -> navController.navigate(
                                    NavigationDestination.CommunityPosts.createRoute(
                                        communityId,
                                        ""
                                    )
                                ) { launchSingleTop = true }
                                item.notificationType == "FRIEND_REQUEST" ||
                                    item.notificationType == "FRIEND_ACCEPTED" ->
                                    navController.navigate(NavigationDestination.FindFriends.route) {
                                        launchSingleTop = true
                                    }
                            }
                        }
                    )
                }
                composable(NavigationDestination.CommunityDiscussions.route) {
                    com.aven.feature.community.CommunityDiscussionsListScreen(
                        onBack = { navController.popBackStack() },
                        onOpenCommunity = { communityId, communityName ->
                            navController.navigate(
                                NavigationDestination.CommunityPosts.createRoute(communityId, communityName)
                            )
                        }
                    )
                }
                composable(
                    route = NavigationDestination.CommunityPosts.route,
                    arguments = listOf(
                        navArgument(NavigationDestination.CommunityPosts.ARG_COMMUNITY_ID) {
                            type = NavType.StringType
                        },
                        navArgument(NavigationDestination.CommunityPosts.ARG_NAME) {
                            type = NavType.StringType
                            defaultValue = ""
                        }
                    )
                ) { entry ->
                    com.aven.feature.community.CommunityPostsScreen(
                        communityId = entry.arguments
                            ?.getString(NavigationDestination.CommunityPosts.ARG_COMMUNITY_ID).orEmpty(),
                        communityName = entry.arguments
                            ?.getString(NavigationDestination.CommunityPosts.ARG_NAME).orEmpty(),
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(NavigationDestination.Insights.route) {
                    com.aven.feature.settings.InsightsScreen(
                        onBack = { navController.popBackStack() }
                    )
                }
            }
        }
    }
}

private val mainRoutes = setOf(
    NavigationDestination.Home.route,
    NavigationDestination.Discovery.route,
    NavigationDestination.Community.route,
    NavigationDestination.Chat.route,
    NavigationDestination.Profile.route
)

private val authRoutes = setOf(
    NavigationDestination.Login.route,
    NavigationDestination.SignUp.route,
    NavigationDestination.VerifyEmail.route,
    NavigationDestination.VerifyPhone.route,
    NavigationDestination.ResetPassword.route
)

private fun NavHostController.navigateClearingStack(route: String) {
    navigate(route) {
        popUpTo(graph.id) { inclusive = true }
        launchSingleTop = true
    }
}

private fun NavHostController.navigateToTab(route: String) {
    navigate(route) {
        popUpTo(NavigationDestination.Home.route) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
private fun SessionErrorScreen(onRetry: () -> Unit, onLogout: () -> Unit) {
    AvenGradientBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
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
}





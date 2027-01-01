package com.aven.core.navigation

import android.net.Uri

sealed class NavigationDestination(val route: String) {
    data object Splash : NavigationDestination("splash")
    data object Login : NavigationDestination("login")
    data object SignUp : NavigationDestination("signup")
    data object VerifyEmail : NavigationDestination("verify-email/{email}") {
        const val ARG_EMAIL = "email"
        fun createRoute(email: String): String = "verify-email/${Uri.encode(email)}"
    }
    data object VerifyPhone : NavigationDestination("verify-phone/{phone}") {
        const val ARG_PHONE = "phone"
        fun createRoute(phone: String): String = "verify-phone/${Uri.encode(phone)}"
    }
    data object ResetPassword : NavigationDestination("reset-password?email={email}") {
        const val ARG_EMAIL = "email"
        fun createRoute(email: String): String =
            if (email.isBlank()) "reset-password" else "reset-password?email=${Uri.encode(email)}"
    }
    data object Welcome : NavigationDestination("welcome")
    data object Home : NavigationDestination("home")
    data object Discovery : NavigationDestination("discovery")
    data object Community : NavigationDestination("community")
    data object Chat : NavigationDestination("chat")
    data object FindFriends : NavigationDestination("find-friends")
    data object ChatRoom : NavigationDestination("chat-room/{roomId}?name={name}") {
        const val ARG_ROOM_ID = "roomId"
        const val ARG_NAME = "name"
        fun createRoute(roomId: String, name: String): String =
            "chat-room/$roomId?name=${Uri.encode(name)}"
    }
    data object RoomInfo : NavigationDestination("room-info/{roomId}") {
        const val ARG_ROOM_ID = "roomId"
        fun createRoute(roomId: String): String = "room-info/$roomId"
    }
    data object Profile : NavigationDestination("profile")
    data object PublicProfile : NavigationDestination("public-profile/{userId}") {
        const val ARG_USER_ID = "userId"
        fun createRoute(userId: String): String = "public-profile/$userId"
    }
    data object Settings : NavigationDestination("settings")
    data object Notifications : NavigationDestination("notifications")
    data object CommunityDiscussions : NavigationDestination("community-discussions")
    data object CommunityPosts : NavigationDestination("community-posts/{communityId}?name={name}") {
        const val ARG_COMMUNITY_ID = "communityId"
        const val ARG_NAME = "name"
        fun createRoute(communityId: String, name: String): String =
            "community-posts/$communityId?name=${Uri.encode(name)}"
    }
    data object Insights : NavigationDestination("insights")
}

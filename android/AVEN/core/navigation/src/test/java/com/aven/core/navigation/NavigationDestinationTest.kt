package com.aven.core.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class NavigationDestinationTest {
    @Test
    fun resetPasswordRouteWithoutEmailHasNoTrailingSlash() {
        assertEquals("reset-password", NavigationDestination.ResetPassword.createRoute(""))
    }

    @Test
    fun resetPasswordRouteKeepsEmailOptional() {
        assertEquals(
            "reset-password?email={email}",
            NavigationDestination.ResetPassword.route
        )
    }

    @Test
    fun findFriendsRouteIsStable() {
        assertEquals("find-friends", NavigationDestination.FindFriends.route)
    }
}

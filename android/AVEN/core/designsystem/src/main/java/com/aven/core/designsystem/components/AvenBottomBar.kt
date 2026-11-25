package com.aven.core.designsystem.components

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.aven.core.designsystem.icons.AvenIcons
import com.aven.core.designsystem.theme.AvenLavender
import com.aven.core.designsystem.theme.AvenSurfaceElevated
import com.aven.core.designsystem.theme.AvenViolet
import com.aven.core.designsystem.theme.TextMuted

@Composable
fun AvenBottomBar(
    currentRoute: String?,
    onNavigateToRoute: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val items = listOf(
        BottomItem("home", "Home", AvenIcons.Home),
        BottomItem("discovery", "Discover", AvenIcons.Search),
        BottomItem("community", "Community", null),
        BottomItem("chat", "Chat", AvenIcons.Chat),
        BottomItem("profile", "Profile", AvenIcons.Profile)
    )

    NavigationBar(
        containerColor = AvenSurfaceElevated.copy(alpha = 0.96f),
        tonalElevation = 0.dp,
        modifier = modifier.height(64.dp)
    ) {
        items.forEach { item ->
            val selected = currentRoute == item.route
            NavigationBarItem(
                selected = selected,
                onClick = { onNavigateToRoute(item.route) },
                icon = {
                    if (item.icon != null) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            tint = if (selected) AvenLavender else TextMuted,
                            modifier = Modifier.size(24.dp)
                        )
                    } else {
                        AvenCommunityIcon(
                            modifier = Modifier
                                .size(24.dp)
                                .clearAndSetSemantics { contentDescription = item.label }
                        )
                    }
                },
                label = null,
                alwaysShowLabel = false,
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = AvenLavender,
                    indicatorColor = AvenViolet.copy(alpha = 0.24f),
                    unselectedIconColor = TextMuted
                )
            )
        }
    }
}

private data class BottomItem(
    val route: String,
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector?
)

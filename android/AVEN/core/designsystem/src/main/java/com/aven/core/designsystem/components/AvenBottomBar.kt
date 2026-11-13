package com.aven.core.designsystem.components

import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.aven.core.designsystem.theme.DarkIndigoSurface

@Composable
fun AvenBottomBar(
    currentRoute: String?,
    onNavigateToRoute: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    NavigationBar(
        containerColor = DarkIndigoSurface,
        modifier = modifier
    ) {
        val items = listOf("home", "discovery", "community", "chat", "profile")
        items.forEach { item ->
            NavigationBarItem(
                selected = currentRoute == item,
                onClick = { onNavigateToRoute(item) },
                icon = { },
                label = { Text(item.replaceFirstChar { it.uppercase() }) }
            )
        }
    }
}

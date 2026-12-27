package com.aven.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.aven.core.designsystem.components.AvenAvatar
import com.aven.core.designsystem.components.AvenGlassSurface
import com.aven.core.designsystem.components.AvenGradientBackground
import com.aven.core.designsystem.components.AvenScreenHeader
import com.aven.core.designsystem.components.AvenStatePanel
import com.aven.core.designsystem.icons.AvenIcons
import com.aven.core.designsystem.theme.AvenLavender
import com.aven.core.designsystem.theme.AvenViolet
import com.aven.core.designsystem.theme.MintAccent
import com.aven.core.designsystem.theme.TextSecondary
import com.aven.core.model.AppNotification
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun NotificationsScreen(
    onBack: () -> Unit,
    onOpenNotification: (item: AppNotification) -> Unit = {},
    viewModel: NotificationsViewModel = hiltViewModel()
) {
    val state = viewModel.uiState
    AvenGradientBackground {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 24.dp)
        ) {
            AvenScreenHeader(
                title = "Notifications",
                subtitle = "Only what needs you.",
                onBack = onBack,
                action = {
                    if (state.unreadCount > 0) {
                        TextButton(onClick = viewModel::markAllRead) {
                            Text("Mark all read", color = MintAccent)
                        }
                    }
                }
            )
            Spacer(Modifier.height(16.dp))
            when {
                state.isLoading -> AvenStatePanel(title = "Loading", message = "Getting notifications...")
                state.error != null && state.items.isEmpty() -> AvenStatePanel(
                    title = "Could not load",
                    message = state.error.orEmpty(),
                    primaryLabel = "Try again",
                    onPrimary = viewModel::load
                )
                state.items.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .size(64.dp)
                            .background(AvenViolet.copy(alpha = 0.22f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = AvenIcons.Notifications,
                            contentDescription = null,
                            tint = AvenLavender,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Spacer(Modifier.height(20.dp))
                    Text(
                        text = "You're all caught up.",
                        style = MaterialTheme.typography.headlineMedium,
                        color = AvenLavender,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Friend requests, messages and community activity will show here - without the noise.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )
                }
                else -> {
                    LazyColumn(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
                        items(state.items, key = { it.id }) { item ->
                            NotificationRow(
                                item = item,
                                onClick = {
                                    viewModel.markRead(item)
                                    onOpenNotification(item)
                                },
                                onAccept = { viewModel.acceptFriendRequest(item) },
                                onDecline = { viewModel.declineFriendRequest(item) }
                            )
                        }
                        if (state.hasMore) {
                            item {
                                TextButton(
                                    onClick = viewModel::loadMore,
                                    enabled = !state.loadingMore,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(if (state.loadingMore) "Loading..." else "Load older", color = MintAccent)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationRow(
    item: AppNotification,
    onClick: () -> Unit,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    AvenGlassSurface(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onClick() }
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AvenAvatar(name = item.actorLabel, size = 44.dp, avatarUrl = item.actorAvatarUrl)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(item.actorLabel, color = AvenLavender, style = MaterialTheme.typography.titleMedium)
                Text(item.subtitle, color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                if (item.createdAt > 0L) {
                    Text(
                        SimpleDateFormat("MMM d, h:mm a", Locale.US).format(Date(item.createdAt)),
                        color = TextSecondary,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                if (item.notificationType == "FRIEND_REQUEST" && !item.isRead) {
                    Row {
                        TextButton(onClick = onAccept) { Text("Accept", color = MintAccent) }
                        TextButton(onClick = onDecline) { Text("Decline", color = TextSecondary) }
                    }
                }
            }
            if (!item.isRead) {
                Box(
                    modifier = Modifier.size(10.dp).clip(CircleShape).background(MintAccent)
                )
            }
        }
    }
}

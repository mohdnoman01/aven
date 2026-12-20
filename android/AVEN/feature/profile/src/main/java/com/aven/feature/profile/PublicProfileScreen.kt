package com.aven.feature.profile

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.aven.core.designsystem.components.AvenAvatar
import com.aven.core.designsystem.components.AvenBlockDialog
import com.aven.core.designsystem.components.AvenButton
import com.aven.core.designsystem.components.AvenReportDialog
import com.aven.core.designsystem.components.AvenGradientBackground
import com.aven.core.designsystem.components.AvenScreenHeader
import com.aven.core.designsystem.components.AvenStatePanel
import com.aven.core.designsystem.theme.AvenLavender
import com.aven.core.designsystem.theme.AvenLavenderMuted
import com.aven.core.designsystem.theme.MintAccent
import com.aven.core.designsystem.theme.TextSecondary
import com.aven.core.model.PublicProfile

@Composable
fun PublicProfileScreen(
    onBack: () -> Unit,
    onOpenChat: (String, String) -> Unit,
    viewModel: PublicProfileViewModel = hiltViewModel()
) {
    val state = viewModel.uiState
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    var showBlockDialog by rememberSaveable { mutableStateOf(false) }
    var showReportDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(state.openChatRoomId) {
        val roomId = state.openChatRoomId
        val name = state.profile?.username
        if (roomId != null && name != null) {
            viewModel.consumeChatEvent()
            onOpenChat(roomId, name)
        }
    }

    AvenGradientBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp)
        ) {
            androidx.compose.foundation.layout.Box(modifier = Modifier.fillMaxWidth()) {
                AvenScreenHeader(
                    title = "Profile",
                    subtitle = "Their space, their rules.",
                    onBack = onBack
                )
                if (state.profile != null && state.profile.friendshipState != "self") {
                    androidx.compose.foundation.layout.Box(
                        modifier = Modifier.align(Alignment.TopEnd)
                    ) {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "More options")
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("Report") },
                                onClick = {
                                    menuOpen = false
                                    showReportDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Block") },
                                onClick = {
                                    menuOpen = false
                                    showBlockDialog = true
                                }
                            )
                        }
                    }
                }
            }

            if (showBlockDialog) {
                val profile = state.profile
                AvenBlockDialog(
                    username = profile?.username.orEmpty(),
                    busy = state.actionInFlight,
                    onDismiss = { showBlockDialog = false },
                    onConfirm = {
                        viewModel.onBlockClick {
                            showBlockDialog = false
                        }
                    }
                )
            }
            if (showReportDialog) {
                AvenReportDialog(
                    busy = state.actionInFlight,
                    onDismiss = { showReportDialog = false },
                    onSubmit = { reason, details ->
                        viewModel.onReportClick(reason, details) {
                            showReportDialog = false
                        }
                    }
                )
            }
            state.notice?.let { notice ->
                Spacer(Modifier.height(12.dp))
                Text(notice, style = MaterialTheme.typography.bodyMedium, color = MintAccent)
            }

            when {
                state.isLoading -> {
                    Spacer(Modifier.height(24.dp))
                    AvenStatePanel(title = "Loading profile", message = "Finding their space.")
                }
                state.error != null -> {
                    Spacer(Modifier.height(24.dp))
                    AvenStatePanel(
                        title = "Could not load profile",
                        message = state.error ?: "Try again.",
                        primaryLabel = "Try again",
                        onPrimary = viewModel::load
                    )
                }
                state.profile == null -> {
                    Spacer(Modifier.height(24.dp))
                    AvenStatePanel(
                        title = "Profile unavailable",
                        message = "This profile isn't available right now."
                    )
                }
                else -> PublicProfileContent(
                    profile = state.profile,
                    actionInFlight = state.actionInFlight,
                    onFollowClick = viewModel::onFollowClick,
                    onFriendClick = viewModel::onFriendClick,
                    onDeclineFriendClick = viewModel::onDeclineFriendClick,
                    onMessageClick = viewModel::onMessageClick
                )
            }
        }
    }
}

@Composable
private fun PublicProfileContent(
    profile: PublicProfile,
    actionInFlight: Boolean,
    onFollowClick: () -> Unit,
    onFriendClick: () -> Unit,
    onDeclineFriendClick: () -> Unit,
    onMessageClick: () -> Unit
) {
    Spacer(Modifier.height(32.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvenAvatar(name = profile.username, size = 76.dp, avatarUrl = profile.avatarUrl)
        Spacer(Modifier.width(18.dp))
        Column {
            Text(
                text = profile.displayName,
                style = MaterialTheme.typography.headlineMedium,
                color = AvenLavender
            )
            Text(
                text = "@${profile.username}",
                style = MaterialTheme.typography.bodyMedium,
                color = AvenLavenderMuted
            )
            if (profile.isPrivate) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "PRIVATE PROFILE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MintAccent,
                    letterSpacing = 1.sp
                )
            }
        }
    }

    profile.bio?.takeIf { it.isNotBlank() }?.let { bio ->
        Spacer(Modifier.height(20.dp))
        Text(text = bio, style = MaterialTheme.typography.bodyLarge, color = TextSecondary)
    }

    if (profile.interests.isNotEmpty()) {
        Spacer(Modifier.height(16.dp))
        Text(
            text = profile.interests.joinToString(" · "),
            style = MaterialTheme.typography.bodyMedium,
            color = AvenLavenderMuted
        )
    }

    if (profile.mutualFriendsCount > 0) {
        Spacer(Modifier.height(12.dp))
        val sample = profile.mutualFriendsSample.joinToString(", ")
        Text(
            text = if (sample.isNotBlank()) {
                "${profile.mutualFriendsCount} mutual friend(s): $sample"
            } else {
                "${profile.mutualFriendsCount} mutual friend(s)"
            },
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
    }

    if (profile.friendshipState != "self") {
        Spacer(Modifier.height(28.dp))
        val busy = actionInFlight
        when (profile.friendshipState) {
            "none" -> AvenButton(text = "Add friend", onClick = onFriendClick)
            "outgoing_pending" -> Text(
                text = "Friend request sent",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            "incoming_pending" -> {
                AvenButton(text = "Accept friend request", onClick = onFriendClick)
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = onDeclineFriendClick, enabled = !busy) {
                    Text(text = "Decline", color = TextSecondary)
                }
            }
            "accepted" -> {
                AvenButton(text = "Message", onClick = onMessageClick)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Friends",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (com.aven.core.common.BuildConfig.FOLLOWS_ENABLED) {
            Spacer(Modifier.height(12.dp))
            val followTarget = profile.followState == "following" || profile.followState == "requested"
            TextButton(onClick = onFollowClick, enabled = !busy) {
                Text(
                    text = when (profile.followState) {
                        "following" -> "Following"
                        "requested" -> if (profile.isPrivate) "Follow request sent" else "Following"
                        "followed_by" -> "Follow back"
                        else -> "Follow"
                    },
                    color = if (followTarget) TextSecondary else MintAccent
                )
            }
        }
    }
}

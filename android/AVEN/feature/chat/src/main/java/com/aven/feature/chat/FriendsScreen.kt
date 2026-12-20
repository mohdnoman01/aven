package com.aven.feature.chat

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.aven.core.designsystem.components.AvenAvatar
import com.aven.core.designsystem.components.AvenGlassSurface
import com.aven.core.designsystem.components.AvenGradientBackground
import com.aven.core.designsystem.components.AvenScreenHeader
import com.aven.core.designsystem.components.AvenSectionHeader
import com.aven.core.designsystem.components.AvenStatePanel
import com.aven.core.designsystem.components.AvenTextField
import com.aven.core.designsystem.theme.ErrorRed
import com.aven.core.designsystem.theme.MintAccent
import com.aven.core.designsystem.theme.TextSecondary
import com.aven.core.model.Friend

@Composable
fun FriendsScreen(
    onBack: () -> Unit,
    onOpenChat: (String, String) -> Unit,
    onOpenPublicProfile: (String) -> Unit = {},
    viewModel: FriendsViewModel = hiltViewModel()
) {
    val state = viewModel.uiState

    AvenGradientBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp)
        ) {
            AvenScreenHeader(
                title = "Find friends",
                subtitle = "Search by username. Real people, real conversations.",
                onBack = onBack
            )
            Spacer(Modifier.height(22.dp))
            AvenTextField(
                value = state.query,
                onValueChange = viewModel::onQueryChange,
                label = "Search",
                placeholder = "Search username"
            )
            if (state.isLoading) {
                Spacer(Modifier.height(8.dp))
                Text(text = "Loading...", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
            }
            state.error?.let {
                Spacer(Modifier.height(8.dp))
                Text(text = it, color = ErrorRed, style = MaterialTheme.typography.bodySmall)
            }
            state.actionError?.let {
                Spacer(Modifier.height(8.dp))
                Text(text = it, color = ErrorRed, style = MaterialTheme.typography.bodySmall)
            }

            if (state.requests.isNotEmpty()) {
                Spacer(Modifier.height(24.dp))
                AvenSectionHeader(title = "Requests")
                Spacer(Modifier.height(10.dp))
                state.requests.forEach { friend ->
                    AvenGlassSurface(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AvenAvatar(name = friend.user.username, size = 36.dp, avatarUrl = friend.user.avatarUrl)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "@${friend.user.username}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = TextSecondary
                                )
                                Text(
                                    text = "wants to be friends",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            TextButton(onClick = { viewModel.acceptRequest(friend) }, enabled = !state.actionInFlight) {
                                Text(text = "Accept", color = MintAccent)
                            }
                            TextButton(onClick = { viewModel.declineRequest(friend) }, enabled = !state.actionInFlight) {
                                Text(text = "Decline", color = TextSecondary)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }

            Spacer(Modifier.height(24.dp))
            AvenSectionHeader(title = "Your friends")
            Spacer(Modifier.height(10.dp))
            if (state.friends.isEmpty() && !state.isLoading) {
                AvenStatePanel(
                    title = "No friends yet",
                    message = "Search for someone by username and send a request."
                )
            } else {
                state.friends.forEach { friend ->
                    AvenGlassSurface(modifier = Modifier.fillMaxWidth(), onClick = { onOpenPublicProfile(friend.user.id) }) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AvenAvatar(name = friend.user.username, size = 36.dp, avatarUrl = friend.user.avatarUrl)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "@${friend.user.username}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = TextSecondary
                                )
                                friend.user.bio?.takeIf { it.isNotBlank() }?.let {
                                    Text(
                                        text = it,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                            TextButton(onClick = { viewModel.startChat(friend, onOpenChat) }, enabled = !state.actionInFlight) {
                                Text(text = "Message", color = MintAccent)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }

            Spacer(Modifier.height(24.dp))
            AvenSectionHeader(title = "Search results")
            Spacer(Modifier.height(10.dp))
            when {
                state.isSearching -> AvenStatePanel(
                    title = "Searching",
                    message = "Looking for that username."
                )
                state.query.trim().length < 2 -> AvenStatePanel(
                    title = "Search usernames",
                    message = "Type at least two characters to find someone."
                )
                state.results.isEmpty() -> AvenStatePanel(
                    title = "No matches",
                    message = "Try a different username."
                )
                else -> state.results.forEach { friend ->
                    val label = relationshipLabel(friend, state)
                    AvenGlassSurface(modifier = Modifier.fillMaxWidth(), onClick = { onOpenPublicProfile(friend.user.id) }) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AvenAvatar(name = friend.user.username, size = 36.dp, avatarUrl = friend.user.avatarUrl)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "@${friend.user.username}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = TextSecondary
                                )
                                friend.user.bio?.takeIf { it.isNotBlank() }?.let {
                                    Text(
                                        text = it,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                            val following = state.followingIds.contains(friend.user.id)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (com.aven.core.common.BuildConfig.FOLLOWS_ENABLED) {
                                    TextButton(onClick = { viewModel.toggleFollow(friend) }, enabled = !state.actionInFlight) {
                                        Text(text = if (following) "Following" else "Follow", color = TextSecondary)
                                    }
                                }
                                when (label) {
                                    null -> TextButton(onClick = { viewModel.sendRequest(friend) }, enabled = !state.actionInFlight) {
                                        Text(text = "Add", color = MintAccent)
                                    }
                                    "Incoming request" -> TextButton(onClick = { viewModel.acceptRequest(friend) }, enabled = !state.actionInFlight) {
                                        Text(text = "Accept", color = MintAccent)
                                    }
                                    else -> Text(
                                        text = label,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}

private fun relationshipLabel(friend: Friend, state: FriendsUiState): String? = when {
    state.requests.any { it.user.id == friend.user.id } -> "Incoming request"
    state.friends.any { it.user.id == friend.user.id } -> "Friends"
    state.outgoing.any { it.user.id == friend.user.id } -> "Request sent"
    else -> null
}

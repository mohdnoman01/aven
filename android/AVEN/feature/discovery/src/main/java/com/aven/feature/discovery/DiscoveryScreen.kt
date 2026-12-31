package com.aven.feature.discovery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.aven.core.designsystem.components.AvenAvatar
import com.aven.core.designsystem.components.AvenButton
import com.aven.core.designsystem.components.AvenGlassSurface
import com.aven.core.designsystem.components.AvenGradientBackground
import com.aven.core.designsystem.components.AvenScreenHeader
import com.aven.core.designsystem.components.AvenStatePanel
import com.aven.core.designsystem.components.AvenTextField
import com.aven.core.designsystem.theme.AvenLavender
import com.aven.core.designsystem.theme.AvenLavenderMuted
import com.aven.core.designsystem.theme.MintAccent
import com.aven.core.designsystem.theme.TextSecondary

@Composable
fun DiscoveryScreen(
    onOpenRoom: (String, String) -> Unit = { _, _ -> },
    onOpenPublicProfile: (String) -> Unit = {},
    viewModel: DiscoveryViewModel = hiltViewModel()
) {
    val state = viewModel.uiState
    val hasQuery = state.query.trim().length >= 2
    val empty = hasQuery && !state.isLoading && state.error == null && state.result.users.isEmpty() && state.result.communities.isEmpty() && state.result.rooms.isEmpty()

    AvenGradientBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 24.dp)
        ) {
            AvenScreenHeader(
                title = "Search",
                subtitle = "Find people, communities and rooms."
            )
            Spacer(Modifier.height(18.dp))
            AvenTextField(
                value = state.query,
                onValueChange = viewModel::onQueryChange,
                label = "Search",
                placeholder = "Search by name"
            )
            state.error?.let {
                Spacer(Modifier.height(10.dp))
                Text(it, color = TextSecondary, style = MaterialTheme.typography.bodySmall)
            }
            state.notice?.let {
                Spacer(Modifier.height(10.dp))
                Text(it, color = MintAccent, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(16.dp))
            when {
                !hasQuery -> {
                    when {
                        state.discoverLoading -> AvenStatePanel(title = "Finding communities", message = "Looking around AVEN.")
                        state.discoverError != null -> AvenStatePanel(
                            title = "Couldn't load discovery",
                            message = state.discoverError.orEmpty(),
                            primaryLabel = "Try again",
                            onPrimary = viewModel::loadDiscover
                        )
                        state.discoverCommunities.isEmpty() && state.discoverRooms.isEmpty() ->
                            AvenStatePanel(title = "Start searching", message = "Type at least 2 characters to find people, communities, and rooms.")
                        else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (state.discoverCommunities.isNotEmpty()) {
                                item { SectionLabel("Suggested communities") }
                                items(state.discoverCommunities, key = { "dc-${it.id}" }) { community ->
                                    AvenGlassSurface(modifier = Modifier.fillMaxWidth()) {
                                        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(community.name, color = AvenLavender, style = MaterialTheme.typography.titleMedium)
                                                if (community.description.isNotBlank()) Text(community.description, color = TextSecondary, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                                            }
                                            TextButton(onClick = { viewModel.joinCommunity(community.id) }) { Text("Join", color = MintAccent) }
                                        }
                                    }
                                }
                            }
                            if (state.discoverRooms.isNotEmpty()) {
                                item { SectionLabel("Rooms to explore") }
                                items(state.discoverRooms, key = { "dr-${it.id}" }) { room ->
                                    AvenGlassSurface(modifier = Modifier.fillMaxWidth(), onClick = { onOpenRoom(room.id, room.name) }) {
                                        Column(modifier = Modifier.padding(16.dp)) {
                                            Text(room.name, color = AvenLavender, style = MaterialTheme.typography.titleMedium)
                                            Text(if (room.type.name == "VOICE") "Voice room" else "Text room", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                            item { Spacer(Modifier.height(12.dp)) }
                        }
                    }
                }
                state.isLoading -> AvenStatePanel(title = "Searching", message = "Looking around AVEN.")
                empty -> AvenStatePanel(title = "Nothing found", message = "Try a different name.")
                else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (state.result.users.isNotEmpty()) {
                        item { SectionLabel("People") }
                        items(state.result.users, key = { "u-${it.id}" }) { user ->
                            AvenGlassSurface(modifier = Modifier.fillMaxWidth(), onClick = { onOpenPublicProfile(user.id) }) {
                                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                    AvenAvatar(name = user.username, size = 44.dp, avatarUrl = user.avatarUrl)
                                    Spacer(Modifier.padding(horizontal = 8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(user.username, color = AvenLavender, style = MaterialTheme.typography.titleMedium)
                                        user.bio?.takeIf { it.isNotBlank() }?.let { Text(it, color = AvenLavenderMuted, style = MaterialTheme.typography.bodySmall, maxLines = 1) }
                                    }
                                    if (com.aven.core.common.BuildConfig.FOLLOWS_ENABLED) {
                                        val following = user.id in state.followingIds
                                        TextButton(onClick = { viewModel.toggleFollow(user.id) }) {
                                            Text(if (following) "Following" else "Follow", color = MintAccent)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (state.result.communities.isNotEmpty()) {
                        item { SectionLabel("Communities") }
                        items(state.result.communities, key = { "c-${it.id}" }) { community ->
                            AvenGlassSurface(modifier = Modifier.fillMaxWidth()) {
                                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(community.name, color = AvenLavender, style = MaterialTheme.typography.titleMedium)
                                        if (community.description.isNotBlank()) Text(community.description, color = TextSecondary, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                                    }
                                    TextButton(onClick = { viewModel.joinCommunity(community.id) }) { Text("Join", color = MintAccent) }
                                }
                            }
                        }
                    }
                    if (state.result.rooms.isNotEmpty()) {
                        item { SectionLabel("Rooms") }
                        items(state.result.rooms, key = { "r-${it.id}" }) { room ->
                            AvenGlassSurface(modifier = Modifier.fillMaxWidth(), onClick = { onOpenRoom(room.id, room.name) }) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(room.name, color = AvenLavender, style = MaterialTheme.typography.titleMedium)
                                    Text(if (room.type.name == "VOICE") "Voice room" else "Text room", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(12.dp)) }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text.uppercase(), style = MaterialTheme.typography.labelLarge, color = MintAccent)
}

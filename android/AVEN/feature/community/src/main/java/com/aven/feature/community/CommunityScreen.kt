package com.aven.feature.community

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.aven.core.designsystem.components.AvenAvatar
import com.aven.core.designsystem.components.AvenButton
import com.aven.core.designsystem.components.AvenGlassSurface
import com.aven.core.designsystem.components.AvenGradientBackground
import com.aven.core.designsystem.components.AvenScreenHeader
import com.aven.core.designsystem.components.AvenSectionHeader
import com.aven.core.designsystem.components.AvenStatePanel
import com.aven.core.designsystem.components.AvenTextField
import com.aven.core.designsystem.icons.AvenIcons
import com.aven.core.designsystem.theme.AvenLavender
import com.aven.core.designsystem.theme.AvenLavenderMuted
import com.aven.core.designsystem.theme.AvenSurfaceElevated
import com.aven.core.designsystem.theme.AvenViolet
import com.aven.core.designsystem.theme.AvenVioletSoft
import com.aven.core.designsystem.theme.MintAccent
import com.aven.core.designsystem.theme.TextSecondary
import com.aven.core.model.ProfileSuggestion
import com.aven.core.model.Room
import com.aven.core.model.RoomType

private val roomColors = listOf(AvenVioletSoft, MintAccent, Color(0xFFF0ABFC))

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun CommunityScreen(
    onOpenDiscovery: () -> Unit,
    onOpenRoom: (String, String) -> Unit,
    viewModel: CommunityViewModel = hiltViewModel()
) {
    val state = viewModel.uiState
    val visibleRooms = if (state.myInterestIds.isEmpty()) {
        state.rooms
    } else {
        state.rooms.filter { it.communityId in state.myInterestIds }
    }

    AvenGradientBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp)
        ) {
            AvenScreenHeader(
                title = "Rooms",
                subtitle = "Small spaces. Real replies."
            )

            Spacer(Modifier.height(22.dp))
            Text(
                text = "Pick what feels like you. Rooms and people follow from there.",
                style = MaterialTheme.typography.bodyLarge,
                color = TextSecondary
            )

            Spacer(Modifier.height(18.dp))
            AvenSectionHeader(title = "MY INTERESTS")
            Spacer(Modifier.height(12.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val forYouSelected = state.myInterestIds.isEmpty()
                FilterChip(
                    selected = forYouSelected,
                    enabled = !state.savingInterests,
                    onClick = viewModel::clearInterests,
                    label = { Text(text = "For you", maxLines = 1) },
                    colors = filterChipColors()
                )
                state.interests.forEach { interest ->
                    FilterChip(
                        selected = interest.id in state.myInterestIds,
                        enabled = !state.savingInterests,
                        onClick = { viewModel.toggleInterest(interest.id) },
                        label = { Text(text = interest.name, maxLines = 1) },
                        colors = filterChipColors()
                    )
                }
            }
            if (state.savingInterests) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Saving your interests…",
                    style = MaterialTheme.typography.bodySmall,
                    color = AvenLavenderMuted
                )
            }
            if (state.interestsError != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = state.interestsError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(Modifier.height(24.dp))
            AvenSectionHeader(title = "ROOMS")
            Spacer(Modifier.height(12.dp))
            when {
                state.isLoading -> AvenStatePanel(
                    title = "Opening rooms",
                    message = "Finding rooms with conversations worth joining."
                )
                state.roomsError != null -> AvenStatePanel(
                    title = "Rooms are quiet right now",
                    message = state.roomsError.orEmpty(),
                    primaryLabel = "Try again",
                    onPrimary = viewModel::load
                )
                state.rooms.isEmpty() -> AvenStatePanel(
                    title = "No rooms yet",
                    message = "Rooms appear here when the community opens one.",
                    primaryLabel = "Find another interest",
                    onPrimary = onOpenDiscovery
                )
                visibleRooms.isEmpty() -> AvenStatePanel(
                    title = "Nothing here yet",
                    message = "No rooms for these interests yet. Try another one.",
                    primaryLabel = "For you",
                    onPrimary = viewModel::clearInterests
                )
                else -> visibleRooms.forEachIndexed { index, room ->
                    val joined = room.id in state.joinedRoomIds
                    RoomCard(
                        room = room,
                        color = roomColors[index % roomColors.size],
                        joined = joined,
                        enabled = state.joiningRoomId == null,
                        onClick = {
                            viewModel.joinRoom(room) { onOpenRoom(room.id, room.name) }
                        }
                    )
                    Spacer(Modifier.height(10.dp))
                }
            }

            Spacer(Modifier.height(24.dp))
            AvenSectionHeader(title = "PEOPLE LIKE YOU")
            Spacer(Modifier.height(12.dp))
            when {
                state.savingInterests -> Text(
                    text = "Finding people who share your interests…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                state.suggestionsError != null -> Text(
                    text = state.suggestionsError.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
                state.suggestions.isEmpty() -> Text(
                    text = if (state.myInterestIds.isEmpty()) {
                        "Choose an interest to see people with something in common."
                    } else {
                        "No one here shares these interests yet."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                else -> state.suggestions.forEach { suggestion ->
                    PersonSuggestionCard(suggestion = suggestion)
                    Spacer(Modifier.height(10.dp))
                }
            }

            Spacer(Modifier.height(18.dp))
            AvenButton(text = "Find another interest", onClick = onOpenDiscovery)
            Spacer(Modifier.height(10.dp))
            AvenGlassSurface(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.showCreateRoom() }
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = AvenIcons.Add,
                        contentDescription = null,
                        tint = MintAccent
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Start a room",
                            style = MaterialTheme.typography.bodyLarge,
                            color = AvenLavender
                        )
                        Text(
                            text = "For a topic, not a personality cult.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }

    if (state.createRoomExpanded) {
        ModalBottomSheet(
            onDismissRequest = viewModel::dismissCreateRoom,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                Text(
                    text = "Start a room",
                    style = MaterialTheme.typography.titleLarge,
                    color = AvenLavender
                )
                Spacer(Modifier.height(18.dp))
                AvenTextField(
                    value = state.createRoomName,
                    onValueChange = viewModel::onCreateRoomNameChange,
                    label = "Room name",
                    placeholder = "What should people talk about?"
                )
                Spacer(Modifier.height(18.dp))
                AvenSectionHeader(title = "ROOM TYPE")
                Spacer(Modifier.height(12.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RoomType.entries.forEach { type ->
                        FilterChip(
                            selected = state.createRoomType == type,
                            enabled = !state.creatingRoom,
                            onClick = { viewModel.onCreateRoomTypeChange(type) },
                            label = {
                                Text(
                                    text = when (type) {
                                        RoomType.TEXT -> "Chat"
                                        RoomType.VOICE -> "Voice"
                                        RoomType.CALL -> "Call"
                                    },
                                    maxLines = 1
                                )
                            },
                            colors = filterChipColors()
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
                AvenSectionHeader(title = "INTEREST")
                Spacer(Modifier.height(12.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    state.interests.forEach { interest ->
                        FilterChip(
                            selected = state.createRoomCommunityId == interest.id,
                            enabled = !state.creatingRoom,
                            onClick = { viewModel.onCreateRoomCommunityChange(interest.id) },
                            label = { Text(text = interest.name, maxLines = 1) },
                            colors = filterChipColors()
                        )
                    }
                }
                state.createRoomError?.let { error ->
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Spacer(Modifier.height(20.dp))
                AvenButton(
                    text = if (state.creatingRoom) "Creating..." else "Create room",
                    enabled = !state.creatingRoom &&
                        state.createRoomName.isNotBlank() &&
                        state.createRoomCommunityId != null,
                    onClick = { viewModel.createRoom(onOpenRoom) }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun filterChipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = AvenViolet,
    selectedLabelColor = AvenLavender,
    containerColor = AvenSurfaceElevated,
    labelColor = AvenLavenderMuted
)

@Composable
private fun PersonSuggestionCard(suggestion: ProfileSuggestion) {
    AvenGlassSurface(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AvenAvatar(
                name = suggestion.username,
                size = 40.dp,
                avatarUrl = suggestion.avatarUrl
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "@${suggestion.username}",
                    style = MaterialTheme.typography.titleMedium,
                    color = AvenLavender
                )
                Text(
                    text = suggestion.bio ?: "No bio yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = "${suggestion.sharedInterestCount} shared",
                style = MaterialTheme.typography.labelSmall,
                color = MintAccent
            )
        }
    }
}

@Composable
private fun RoomCard(
    room: Room,
    color: Color,
    joined: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    AvenGlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(color.copy(alpha = 0.22f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = room.name.firstOrNull()?.uppercase().orEmpty(),
                        style = MaterialTheme.typography.titleLarge,
                        color = AvenLavender
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when (room.type) {
                            RoomType.VOICE -> "VOICE"
                            RoomType.CALL -> "CALL"
                            RoomType.TEXT -> "CHAT"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MintAccent,
                        letterSpacing = 1.sp
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = room.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = AvenLavender
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = room.communityId.replace('_', ' ').replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = when {
                    joined -> "Joined · tap to open"
                    room.activeUserCount > 0 -> "${room.activeUserCount} members"
                    else -> "Open room"
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (joined) MintAccent else AvenLavenderMuted
            )
        }
    }
}

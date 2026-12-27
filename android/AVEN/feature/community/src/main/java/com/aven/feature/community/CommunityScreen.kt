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
import androidx.compose.material3.TextButton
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
import com.aven.core.model.DiscoverRoom
import com.aven.core.model.ProfileSuggestion
import com.aven.core.model.Room
import com.aven.core.model.RoomSummary
import com.aven.core.model.RoomType

private val roomColors = listOf(AvenVioletSoft, MintAccent, Color(0xFFF0ABFC))

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun CommunityScreen(
    onOpenDiscovery: () -> Unit,
    onOpenRoom: (String, String) -> Unit,
    onOpenDiscussions: () -> Unit = {},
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

            Spacer(Modifier.height(16.dp))
            AvenGlassSurface(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenDiscussions() }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Community discussions", color = AvenLavender, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Posts that stay — questions, resources, announcements.",
                            color = TextSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Text("Open", color = AvenVioletSoft, style = MaterialTheme.typography.labelLarge)
                }
            }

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
                        },
                        onAbout = { viewModel.loadRoomSummary(room.id) }
                    )
                    Spacer(Modifier.height(10.dp))
                }
            }

            Spacer(Modifier.height(24.dp))
            AvenSectionHeader(title = "DISCOVER ROOMS")
            Spacer(Modifier.height(12.dp))
            when {
                state.isLoadingDiscover && state.discoveredRooms.isEmpty() -> AvenStatePanel(
                    title = "Finding rooms",
                    message = "Looking for rooms worth joining."
                )
                state.discoverError != null && state.discoveredRooms.isEmpty() -> AvenStatePanel(
                    title = "Discovery is quiet right now",
                    message = state.discoverError.orEmpty(),
                    primaryLabel = "Try again",
                    onPrimary = { viewModel.loadDiscover() }
                )
                state.discoveredRooms.isEmpty() -> AvenStatePanel(
                    title = "No matching rooms",
                    message = "Try another interest or start your own room below."
                )
                else -> {
                    state.discoveredRooms.forEachIndexed { index, room ->
                        DiscoverRoomCard(
                            room = room,
                            color = roomColors[index % roomColors.size],
                            enabled = state.joiningRoomId == null,
                            onOpen = {
                                viewModel.joinDiscoveredRoom(room) { onOpenRoom(room.id, room.name) }
                            },
                            onAbout = { viewModel.loadRoomSummary(room.id) }
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                    if (state.discoverPage < 3) {
                        TextButton(
                            onClick = { viewModel.loadDiscover(append = true) },
                            enabled = !state.isLoadingDiscover,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (state.isLoadingDiscover) "Loading..." else "Show more rooms",
                                color = MintAccent
                            )
                        }
                    }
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
                Spacer(Modifier.height(12.dp))
                AvenTextField(
                    value = state.createRoomDescription,
                    onValueChange = viewModel::onCreateRoomDescriptionChange,
                    label = "About this room (optional)",
                    placeholder = "Who is this room for?"
                )
                Spacer(Modifier.height(12.dp))
                AvenSectionHeader(title = "INTERESTS (CHOOSE 3)")
                Spacer(Modifier.height(12.dp))
                if (state.interestCatalog.isEmpty()) {
                    Text(
                        text = "Loading interests...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                } else {
                    com.aven.core.designsystem.components.AvenInterestPicker(
                        options = state.interestCatalog.map {
                            com.aven.core.designsystem.components.InterestOption(
                                id = it.interestId,
                                label = it.interestLabel,
                                categoryId = it.categoryId,
                                categoryLabel = it.categoryLabel
                            )
                        },
                        selected = state.createRoomInterestIds,
                        maxSelected = 3,
                        onToggle = viewModel::toggleCreateRoomInterest
                    )
                }
                Spacer(Modifier.height(12.dp))
                AvenTextField(
                    value = state.createRoomRules,
                    onValueChange = viewModel::onCreateRoomRulesChange,
                    label = "Room rules (optional)",
                    placeholder = "Be kind. Stay on topic."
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
                        state.createRoomName.trim().length in 3..40 &&
                        state.createRoomCommunityId != null &&
                        state.createRoomInterestIds.size == 3,
                    onClick = { viewModel.createRoom(onOpenRoom) }
                )
            }
        }
    }

    if (state.roomSummary != null || state.isLoadingSummary || state.summaryError != null) {
        ModalBottomSheet(
            onDismissRequest = viewModel::dismissRoomSummary,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            RoomSummarySheet(
                summary = state.roomSummary,
                isLoading = state.isLoadingSummary,
                error = state.summaryError,
                joining = state.joiningRoomId != null,
                onClose = viewModel::dismissRoomSummary,
                onRetry = { state.roomSummary?.id?.let(viewModel::loadRoomSummary) },
                onJoin = {
                    val summary = state.roomSummary
                    if (summary != null) {
                        viewModel.joinDiscoveredRoom(
                            DiscoverRoom(
                                id = summary.id,
                                name = summary.name,
                                type = summary.type,
                                communityId = summary.communityId,
                                description = summary.description,
                                tags = summary.tags,
                                memberCount = summary.memberCount,
                                joined = summary.joined
                            )
                        ) {
                            viewModel.dismissRoomSummary()
                            onOpenRoom(summary.id, summary.name)
                        }
                    }
                }
            )
        }
    }
}

@Composable
private fun RoomSummarySheet(
    summary: RoomSummary?,
    isLoading: Boolean,
    error: String?,
    joining: Boolean,
    onClose: () -> Unit,
    onRetry: () -> Unit,
    onJoin: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        when {
            isLoading -> Text(
                text = "Opening room info...",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            error != null -> {
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
                AvenButton(text = "Try again", onClick = onRetry)
            }
            summary == null -> Text(
                text = "Room info is unavailable right now.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            else -> {
                Text(
                    text = summary.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = AvenLavender
                )
                Text(
                    text = if (summary.joined) "Joined · ${summary.memberCount} members" else "${summary.memberCount} members",
                    style = MaterialTheme.typography.bodySmall,
                    color = AvenLavenderMuted
                )
                summary.description?.takeIf { it.isNotBlank() }?.let {
                    Text(text = it, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
                if (summary.tags.isNotEmpty()) {
                    Text(
                        text = summary.tags.joinToString(" · ") { "#$it" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MintAccent
                    )
                }
                summary.rules?.takeIf { it.isNotBlank() }?.let { rules ->
                    Text(
                        text = "Rules",
                        style = MaterialTheme.typography.titleSmall,
                        color = AvenLavender
                    )
                    Text(text = rules, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
                Spacer(Modifier.height(8.dp))
                AvenButton(
                    text = when {
                        joining -> "Joining..."
                        summary.joined -> "Open room"
                        else -> "Join room"
                    },
                    enabled = !joining,
                    onClick = onJoin
                )
                Spacer(Modifier.height(4.dp))
                TextButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) {
                    Text("Close", color = AvenLavenderMuted)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun DiscoverRoomCard(
    room: DiscoverRoom,
    color: Color,
    enabled: Boolean,
    onOpen: () -> Unit,
    onAbout: () -> Unit
) {
    AvenGlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onOpen)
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
                        color = AvenLavender,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TextButton(onClick = onAbout, enabled = enabled) {
                    Text("About", color = AvenLavenderMuted)
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = room.description?.takeIf { it.isNotBlank() }
                    ?: room.communityId.replace('_', ' ').replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (room.tags.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = room.tags.joinToString(" · ") { "#$it" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MintAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = if (room.joined) "Joined · tap to open" else "${room.memberCount} members · tap to join",
                style = MaterialTheme.typography.bodySmall,
                color = if (room.joined) MintAccent else AvenLavenderMuted
            )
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
    onClick: () -> Unit,
    onAbout: () -> Unit = {}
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
                TextButton(onClick = onAbout, enabled = enabled) {
                    Text("About", color = AvenLavenderMuted)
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

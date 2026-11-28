package com.aven.feature.community

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import com.aven.core.designsystem.components.AvenStatePanel
import com.aven.core.designsystem.icons.AvenIcons
import com.aven.core.designsystem.theme.AvenLavender
import com.aven.core.designsystem.theme.AvenLavenderMuted
import com.aven.core.designsystem.theme.AvenSurfaceElevated
import com.aven.core.designsystem.theme.AvenViolet
import com.aven.core.designsystem.theme.AvenVioletSoft
import com.aven.core.designsystem.theme.MintAccent
import com.aven.core.designsystem.theme.TextSecondary
import com.aven.core.model.Room
import com.aven.core.model.RoomType

private data class SuggestedRoom(
    val mark: String,
    val name: String,
    val prompt: String
)

private val suggestedRooms = listOf(
    SuggestedRoom("D", "Design after hours", "Post one screen you are proud of."),
    SuggestedRoom("S", "Sound check", "One track, one line about why it hits."),
    SuggestedRoom("B", "Build log", "What did you ship this week?")
)

private val roomColors = listOf(AvenVioletSoft, MintAccent, Color(0xFFF0ABFC))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommunityScreen(
    onOpenDiscovery: () -> Unit,
    onOpenRoom: (String, String) -> Unit,
    viewModel: CommunityViewModel = hiltViewModel()
) {
    var selectedFilter by rememberSaveable { mutableStateOf<String?>(null) }
    val state = viewModel.uiState
    val filters = listOf(null) + state.rooms.map { it.communityId }.distinct().sorted()
    val visibleRooms = if (selectedFilter == null) {
        state.rooms
    } else {
        state.rooms.filter { it.communityId.equals(selectedFilter, ignoreCase = true) }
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
                text = "No endless list here. These are the rooms worth opening now.",
                style = MaterialTheme.typography.bodyLarge,
                color = TextSecondary
            )

            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                filters.forEach { filter ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = {
                            Text(
                                text = filter?.replaceFirstChar { it.uppercase() } ?: "For you"
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AvenViolet,
                            selectedLabelColor = AvenLavender,
                            containerColor = AvenSurfaceElevated,
                            labelColor = AvenLavenderMuted
                        )
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
            when {
                state.isLoading -> AvenStatePanel(
                    title = "Opening rooms",
                    message = "Finding rooms with conversations worth joining."
                )
                state.error != null -> AvenStatePanel(
                    title = "Rooms are quiet right now",
                    message = state.error.orEmpty(),
                    primaryLabel = "Try again",
                    onPrimary = viewModel::loadRooms
                )
                state.rooms.isEmpty() -> AvenStatePanel(
                    title = "No rooms yet",
                    message = "Rooms appear here when the community opens one.",
                    primaryLabel = "Find another interest",
                    onPrimary = onOpenDiscovery
                )
                visibleRooms.isEmpty() -> AvenStatePanel(
                    title = "Nothing here yet",
                    message = "Try another interest.",
                    primaryLabel = "For you",
                    onPrimary = { selectedFilter = null }
                )
                else -> visibleRooms.forEachIndexed { index, room ->
                    RoomCard(
                        room = room,
                        color = roomColors[index % roomColors.size],
                        enabled = state.joiningRoomId == null,
                        onClick = {
                            viewModel.joinRoom(room.id) { onOpenRoom(room.id, room.name) }
                        }
                    )
                    Spacer(Modifier.height(10.dp))
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = "That is all for now. Rooms close when the conversation slows down.",
                style = MaterialTheme.typography.bodySmall,
                color = AvenLavenderMuted
            )

            Spacer(Modifier.height(24.dp))
            Text(
                text = "SUGGESTED ROOMS",
                style = MaterialTheme.typography.labelLarge,
                color = MintAccent,
                letterSpacing = 1.2.sp
            )
            Spacer(Modifier.height(12.dp))
            suggestedRooms.forEach { room ->
                AvenGlassSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = room.mark,
                            style = MaterialTheme.typography.titleLarge,
                            color = MintAccent
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = room.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = AvenLavender
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = room.prompt,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            Spacer(Modifier.height(14.dp))
            AvenButton(text = "Find another interest", onClick = onOpenDiscovery)
            Spacer(Modifier.height(10.dp))
            AvenGlassSurface(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {}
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
}

@Composable
private fun RoomCard(
    room: Room,
    color: Color,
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
                        text = if (room.type == RoomType.VOICE) "VOICE" else "TEXT",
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
                text = "A small room for a real conversation.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                repeat(3) { index ->
                    AvenAvatar(
                        name = listOf("A", "S", "N")[index],
                        size = 22.dp,
                        modifier = Modifier.padding(end = 4.dp)
                    )
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (room.activeUserCount > 0) "${room.activeUserCount} members" else "Open room",
                    style = MaterialTheme.typography.bodySmall,
                    color = AvenLavenderMuted
                )
            }
        }
    }
}

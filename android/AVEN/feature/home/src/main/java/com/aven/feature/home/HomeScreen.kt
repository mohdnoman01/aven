
package com.aven.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aven.core.designsystem.components.AvenAvatar
import com.aven.core.designsystem.components.AvenButton
import com.aven.core.designsystem.components.AvenGlassSurface
import com.aven.core.designsystem.components.AvenGradientBackground
import com.aven.core.designsystem.components.AvenIconButton
import com.aven.core.designsystem.components.AvenStatePanel
import com.aven.core.designsystem.icons.AvenIcons
import com.aven.core.designsystem.theme.AvenLavender
import com.aven.core.designsystem.theme.AvenLavenderMuted
import com.aven.core.designsystem.theme.AvenViolet
import com.aven.core.designsystem.theme.AvenVioletSoft
import com.aven.core.designsystem.theme.MintAccent
import com.aven.core.designsystem.theme.TextSecondary
import com.aven.core.model.Room
import com.aven.core.model.RoomType

private val roomColors = listOf(AvenVioletSoft, MintAccent)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenCommunity: () -> Unit,
    onOpenRoom: (String, String) -> Unit,
    onOpenChat: () -> Unit,
    onOpenNotifications: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val state = viewModel.uiState

    AvenGradientBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "A  V  E  N",
                    color = AvenLavender,
                    fontSize = 15.sp,
                    letterSpacing = 4.sp
                )
                Spacer(Modifier.weight(1f))
                AvenIconButton(
                    icon = AvenIcons.Notifications,
                    contentDescription = "Notifications",
                    onClick = onOpenNotifications,
                    tint = AvenLavender
                )
            }

            Spacer(Modifier.height(26.dp))
            Text(
                text = "MOMENTS",
                style = MaterialTheme.typography.labelLarge,
                color = MintAccent,
                letterSpacing = 1.2.sp
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Moments are coming soon. When they arrive, shared photos will disappear in 24 hours.",
                style = MaterialTheme.typography.bodyMedium,
                color = AvenLavenderMuted
            )

            Spacer(Modifier.height(32.dp))
            Text(
                text = "TONIGHT",
                style = MaterialTheme.typography.labelLarge,
                color = MintAccent,
                letterSpacing = 1.2.sp
            )
            Spacer(Modifier.height(12.dp))
            when {
                state.isLoading -> AvenStatePanel(
                    title = "Opening rooms",
                    message = "Finding the rooms you joined."
                )
                state.error != null -> AvenStatePanel(
                    title = "Could not load rooms",
                    message = state.error.orEmpty(),
                    primaryLabel = "Try again",
                    onPrimary = viewModel::loadRooms
                )
                state.rooms.isEmpty() -> AvenStatePanel(
                    title = "No joined rooms yet",
                    message = "Join a room from Community and it will show up here.",
                    primaryLabel = "Find rooms",
                    onPrimary = onOpenCommunity
                )
                else -> state.rooms.forEachIndexed { index, room ->
                    RoomCard(
                        room = room,
                        color = roomColors[index % roomColors.size],
                        onOpen = { onOpenRoom(room.id, room.displayTitle()) }
                    )
                    Spacer(Modifier.height(10.dp))
                }
            }

            Spacer(Modifier.height(18.dp))
            AvenGlassSurface(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "One small thing",
                        style = MaterialTheme.typography.titleLarge,
                        color = AvenLavender
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Reply to one person you already know. That is enough for today.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(16.dp))
                    AvenButton(text = "Open chats", onClick = onOpenChat)
                }
            }

            Spacer(Modifier.height(24.dp))
            TextButton(onClick = onOpenCommunity, modifier = Modifier.fillMaxWidth()) {
                Text(text = "Find rooms", color = AvenLavenderMuted)
            }
            Text(
                text = "You are all caught up. Go make something.",
                style = MaterialTheme.typography.bodySmall,
                color = AvenLavenderMuted,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
        }
    }

}

@Composable
private fun RoomCard(
    room: Room,
    color: Color,
    onOpen: () -> Unit
) {
    val direct = room.isDirect
    AvenGlassSurface(modifier = Modifier.fillMaxWidth(), onClick = onOpen) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .background(color.copy(alpha = 0.22f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = room.displayTitle().firstOrNull()?.uppercase().orEmpty(),
                    style = MaterialTheme.typography.titleLarge,
                    color = AvenLavender
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (direct) "DIRECT MESSAGE" else "JOINED • ${if (room.type == RoomType.VOICE) "VOICE" else "TEXT"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MintAccent,
                    letterSpacing = 1.sp
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = room.displayTitle(),
                    style = MaterialTheme.typography.titleLarge,
                    color = AvenLavender
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (direct) "Open your conversation." else "Open the room you already joined.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun Room.displayTitle(): String = name.ifBlank { if (isDirect) "Direct message" else "Room" }
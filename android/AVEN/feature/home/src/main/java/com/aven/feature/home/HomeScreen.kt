
package com.aven.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.aven.core.designsystem.icons.AvenIcons
import com.aven.core.designsystem.theme.AvenLavender
import com.aven.core.designsystem.theme.AvenLavenderMuted
import com.aven.core.designsystem.theme.AvenViolet
import com.aven.core.designsystem.theme.AvenVioletSoft
import com.aven.core.designsystem.theme.MintAccent
import com.aven.core.designsystem.theme.TextSecondary
import com.aven.core.model.User

private data class MomentPreview(val name: String)

private data class RoomPreview(
    val mark: String,
    val status: String,
    val name: String,
    val prompt: String,
    val members: Int,
    val color: Color
)

private val moments = listOf(
    MomentPreview("You"),
    MomentPreview("Riya"),
    MomentPreview("Arjun"),
    MomentPreview("Noor"),
    MomentPreview("Kabir")
)

private val rooms = listOf(
    RoomPreview(
        mark = "D",
        status = "LIVE NOW",
        name = "Late-night design critiques",
        prompt = "Aisha asked: what would you remove from your portfolio?",
        members = 12,
        color = AvenVioletSoft
    ),
    RoomPreview(
        mark = "M",
        status = "NEW REPLY",
        name = "Made this week",
        prompt = "Sam shared a 30-second demo. Two people already replied.",
        members = 8,
        color = MintAccent
    )
)

private val audienceOptions = listOf("Public", "Friends", "Close friends")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    user: User?,
    onOpenDiscovery: () -> Unit,
    onOpenCommunity: () -> Unit,
    onOpenChat: () -> Unit,
    onOpenNotifications: () -> Unit
) {
    val displayName = user?.username?.takeIf { it.isNotBlank() } ?: "friend"
    var showMomentSheet by rememberSaveable { mutableStateOf(false) }
    var audience by rememberSaveable { mutableStateOf("Friends") }
    val sheetState = rememberModalBottomSheetState()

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

            Spacer(Modifier.height(30.dp))
            Text(
                text = "Hey, $displayName",
                style = MaterialTheme.typography.headlineLarge,
                color = AvenLavender
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Two rooms are active. Choose one and say something.",
                style = MaterialTheme.typography.bodyLarge,
                color = TextSecondary
            )

            Spacer(Modifier.height(26.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "MOMENTS",
                        style = MaterialTheme.typography.labelLarge,
                        color = MintAccent,
                        letterSpacing = 1.2.sp
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Gone in 24 hours · $audience",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AvenLavenderMuted
                    )
                }
                TextButton(onClick = { showMomentSheet = true }) {
                    Text(text = "Share", color = AvenLavender)
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                moments.forEach { moment ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.clickable {
                            if (moment.name == "You") showMomentSheet = true
                        }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .background(
                                    brush = Brush.linearGradient(
                                        listOf(AvenVioletSoft, MintAccent)
                                    ),
                                    shape = CircleShape
                                )
                                .padding(2.dp)
                                .border(2.dp, AvenViolet, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            AvenAvatar(name = moment.name, size = 54.dp)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = moment.name,
                            style = MaterialTheme.typography.bodySmall,
                            color = AvenLavenderMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(Modifier.height(32.dp))
            Text(
                text = "TONIGHT",
                style = MaterialTheme.typography.labelLarge,
                color = MintAccent,
                letterSpacing = 1.2.sp
            )
            Spacer(Modifier.height(12.dp))
            rooms.forEach { room ->
                RoomCard(room = room, onOpen = onOpenCommunity)
                Spacer(Modifier.height(10.dp))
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
            TextButton(onClick = onOpenDiscovery, modifier = Modifier.fillMaxWidth()) {
                Text(text = "Find another room", color = AvenLavenderMuted)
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

    if (showMomentSheet) {
        ModalBottomSheet(
            onDismissRequest = { showMomentSheet = false },
            sheetState = sheetState
        ) {
            Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp)) {
                Text(
                    text = "Share a moment",
                    style = MaterialTheme.typography.headlineMedium,
                    color = AvenLavender
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Pick who gets to see it.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(Modifier.height(16.dp))
                audienceOptions.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { audience = option }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = audience == option,
                            onClick = { audience = option }
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = option,
                                style = MaterialTheme.typography.bodyLarge,
                                color = AvenLavender
                            )
                            Text(
                                text = when (option) {
                                    "Public" -> "Anyone on AVEN"
                                    "Friends" -> "People you added"
                                    else -> "Only people you pick"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = AvenLavenderMuted
                            )
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
                AvenButton(text = "Done", onClick = { showMomentSheet = false })
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun RoomCard(
    room: RoomPreview,
    onOpen: () -> Unit
) {
    AvenGlassSurface(modifier = Modifier.fillMaxWidth(), onClick = onOpen) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .background(room.color.copy(alpha = 0.22f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = room.mark,
                    style = MaterialTheme.typography.titleLarge,
                    color = AvenLavender
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = room.status,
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
                Spacer(Modifier.height(4.dp))
                Text(
                    text = room.prompt,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    repeat(3) { index ->
                        AvenAvatar(
                            name = listOf("A", "S", "N")[index],
                            size = 20.dp,
                            modifier = Modifier.padding(end = 4.dp)
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "${room.members} here",
                        style = MaterialTheme.typography.bodySmall,
                        color = AvenLavenderMuted
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = AvenIcons.Profile,
                contentDescription = null,
                tint = AvenLavenderMuted,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

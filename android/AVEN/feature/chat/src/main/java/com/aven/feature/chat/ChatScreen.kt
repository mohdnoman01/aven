package com.aven.feature.chat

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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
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
import com.aven.core.designsystem.theme.AvenLavender
import com.aven.core.designsystem.theme.AvenLavenderMuted
import com.aven.core.designsystem.theme.MintAccent
import com.aven.core.designsystem.theme.TextSecondary

private data class ChatPreview(
    val name: String,
    val message: String,
    val time: String
)

private val conversations = listOf(
    ChatPreview("Riya", "Sent a voice note", "2m"),
    ChatPreview("Arjun", "That demo was sharp", "18m"),
    ChatPreview("Noor", "See you in the room", "1h")
)

@Composable
fun ChatScreen(
    onOpenDiscovery: () -> Unit,
    onBack: () -> Unit = {},
    roomId: String? = null
) {
    if (roomId != null) {
        RoomChatScreen(onBack = onBack)
    } else {
        ChatListScreen(onOpenDiscovery = onOpenDiscovery)
    }
}

@Composable
private fun RoomChatScreen(
    onBack: () -> Unit,
    viewModel: ChatViewModel = hiltViewModel()
) {
    val state = viewModel.uiState

    AvenGradientBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            AvenScreenHeader(
                title = viewModel.roomName,
                subtitle = "Small room. Real replies.",
                onBack = onBack
            )

            Spacer(Modifier.height(18.dp))
            when {
                state.isLoading -> AvenStatePanel(
                    title = "Loading room",
                    message = "Bringing in the conversation."
                )
                state.error != null -> AvenStatePanel(
                    title = "Could not load messages",
                    message = state.error.orEmpty(),
                    primaryLabel = "Try again",
                    onPrimary = viewModel::loadMessages
                )
                state.messages.isEmpty() -> AvenStatePanel(
                    title = "Start the conversation",
                    message = "Say one real thing. Someone will answer."
                )
                else -> state.messages.forEach { message ->
                    val senderName = message.senderName.ifBlank { "Someone" }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        AvenAvatar(name = senderName, size = 36.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = senderName,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp
                                ),
                                color = AvenLavender
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = message.content,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 15.sp,
                                    lineHeight = 20.sp
                                ),
                                color = AvenLavenderMuted
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            AvenTextField(
                value = state.draft,
                onValueChange = viewModel::onDraftChange,
                label = "Message",
                placeholder = "Say one real thing."
            )
            Spacer(Modifier.height(12.dp))
            AvenButton(
                text = if (state.isSending) "Sending..." else "Send",
                onClick = viewModel::sendMessage,
                enabled = state.draft.isNotBlank() && !state.isSending
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun ChatListScreen(onOpenDiscovery: () -> Unit) {
    AvenGradientBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp)
        ) {
            AvenScreenHeader(
                title = "Chat",
                subtitle = "Keep the good conversations going."
            )

            Spacer(Modifier.height(26.dp))
            Text(
                text = "TODAY",
                style = MaterialTheme.typography.labelLarge,
                color = MintAccent,
                letterSpacing = 1.2.sp
            )
            Spacer(Modifier.height(12.dp))
            conversations.forEach { conversation ->
                AvenGlassSurface(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AvenAvatar(name = conversation.name, size = 44.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = conversation.name,
                                style = MaterialTheme.typography.bodyLarge,
                                color = AvenLavender
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = conversation.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = conversation.time,
                            style = MaterialTheme.typography.bodySmall,
                            color = AvenLavenderMuted
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            Spacer(Modifier.height(24.dp))
            AvenSectionHeader(title = "A good place to start")
            Spacer(Modifier.height(10.dp))
            AvenGlassSurface(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "Say one real thing.",
                        style = MaterialTheme.typography.headlineMedium,
                        color = AvenLavender
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Reply to someone you met in a room. Keep it short and worth keeping.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(16.dp))
                    AvenButton(text = "Find a room", onClick = onOpenDiscovery)
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

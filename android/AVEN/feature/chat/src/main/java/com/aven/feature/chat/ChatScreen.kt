package com.aven.feature.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.aven.core.designsystem.components.AvenAvatar
import com.aven.core.designsystem.components.AvenButton
import com.aven.core.designsystem.components.AvenGlassSurface
import com.aven.core.designsystem.components.AvenIconButton
import com.aven.core.designsystem.components.AvenGradientBackground
import com.aven.core.designsystem.components.AvenScreenHeader
import com.aven.core.designsystem.components.AvenSectionHeader
import com.aven.core.designsystem.components.AvenStatePanel
import com.aven.core.designsystem.components.AvenTextField
import com.aven.core.designsystem.icons.AvenIcons
import com.aven.core.designsystem.theme.AvenLavender
import com.aven.core.designsystem.theme.AvenLavenderMuted
import com.aven.core.designsystem.theme.MintAccent
import com.aven.core.designsystem.theme.TextSecondary

@Composable
fun ChatScreen(
    onOpenCommunity: () -> Unit,
    onBack: () -> Unit = {},
    roomId: String? = null
) {
    if (roomId != null) {
        RoomChatScreen(onBack = onBack)
    } else {
        ChatListScreen(onOpenCommunity = onOpenCommunity)
    }
}

@Composable
private fun RoomChatScreen(
    onBack: () -> Unit,
    viewModel: ChatViewModel = hiltViewModel()
) {
    val state = viewModel.uiState
    val listState = rememberLazyListState()
    val composerFocusRequester = remember { FocusRequester() }

    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.lastIndex)
        }
    }

    AvenGradientBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            AvenScreenHeader(
                title = viewModel.roomName,
                subtitle = "Small room. Real replies.",
                onBack = onBack
            )

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(vertical = 18.dp)
            ) {
                when {
                    state.isLoading -> item {
                        AvenStatePanel(
                            title = "Loading room",
                            message = "Bringing in the conversation."
                        )
                    }
                    state.error != null -> item {
                        AvenStatePanel(
                            title = "Could not load messages",
                            message = state.error.orEmpty(),
                            primaryLabel = "Try again",
                            onPrimary = viewModel::loadMessages
                        )
                    }
                    state.messages.isEmpty() -> item {
                        AvenStatePanel(
                            title = "Start the conversation",
                            message = "Say one real thing. Someone will answer."
                        )
                    }
                    else -> itemsIndexed(state.messages, key = { _, message -> message.id }) { index, message ->
                        val senderName = message.senderName.ifBlank { "Someone" }
                        val isMine = message.senderId == state.currentUserId
                        val showSender = !isMine && state.messages.getOrNull(index - 1)?.senderId != message.senderId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = if (showSender) 4.dp else 0.dp),
                            horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
                            verticalAlignment = Alignment.Top
                        ) {
                            if (!isMine) {
                                if (showSender) {
                                    AvenAvatar(name = senderName, size = 36.dp)
                                } else {
                                    Spacer(Modifier.width(36.dp))
                                }
                                Spacer(Modifier.width(10.dp))
                            }
                            Column(
                                modifier = Modifier.widthIn(max = 300.dp),
                                horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
                            ) {
                                if (showSender) {
                                    Text(
                                        text = senderName,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 12.sp
                                        ),
                                        color = TextSecondary
                                    )
                                    Spacer(Modifier.height(2.dp))
                                }
                                AvenGlassSurface {
                                    Text(
                                        text = message.content,
                                        modifier = Modifier.padding(12.dp),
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
                }
            }

            AvenTextField(
                value = state.draft,
                onValueChange = viewModel::onDraftChange,
                label = "",
                placeholder = "Message...",
                modifier = Modifier.focusRequester(composerFocusRequester),
                trailingIcon = {
                    AvenIconButton(
                        icon = AvenIcons.Send,
                        contentDescription = "Send",
                        onClick = {
                            viewModel.sendMessage()
                            composerFocusRequester.requestFocus()
                        }
                    )
                }
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun ChatListScreen(onOpenCommunity: () -> Unit) {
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
            AvenStatePanel(
                eyebrow = "PRIVATE CHATS",
                title = "No private chats yet",
                message = "Conversations you start in a room will show up here."
            )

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
                    AvenButton(text = "Find a room", onClick = onOpenCommunity)
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

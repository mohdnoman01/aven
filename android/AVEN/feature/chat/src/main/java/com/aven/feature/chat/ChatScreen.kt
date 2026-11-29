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
import androidx.compose.material3.TextButton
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
import com.aven.core.designsystem.theme.ErrorRed
import com.aven.core.designsystem.theme.MintAccent
import com.aven.core.designsystem.theme.TextSecondary

@Composable
fun ChatScreen(
    onOpenCommunity: () -> Unit,
    onOpenFriends: () -> Unit = {},
    onOpenChat: (String, String) -> Unit = { _, _ -> },
    onBack: () -> Unit = {},
    roomId: String? = null
) {
    if (roomId != null) {
        RoomChatScreen(onBack = onBack)
    } else {
        ChatListScreen(
            onOpenCommunity = onOpenCommunity,
            onOpenFriends = onOpenFriends,
            onOpenChat = onOpenChat
        )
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
private fun ChatListScreen(
    onOpenCommunity: () -> Unit,
    onOpenFriends: () -> Unit,
    onOpenChat: (String, String) -> Unit,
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
                title = "Chat",
                subtitle = "Keep the good conversations going.",
                action = {
                    AvenIconButton(
                        icon = AvenIcons.Add,
                        contentDescription = "Find friends",
                        onClick = onOpenFriends
                    )
                }
            )

            state.error?.let {
                Spacer(Modifier.height(12.dp))
                Text(text = it, color = ErrorRed, style = MaterialTheme.typography.bodySmall)
            }
            state.actionError?.let {
                Spacer(Modifier.height(12.dp))
                Text(text = it, color = ErrorRed, style = MaterialTheme.typography.bodySmall)
            }

            if (state.requests.isNotEmpty()) {
                Spacer(Modifier.height(22.dp))
                AvenSectionHeader(title = "Friend requests", trailing = "${state.requests.size}")
                Spacer(Modifier.height(10.dp))
                state.requests.forEach { friend ->
                    AvenGlassSurface(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AvenAvatar(name = friend.user.username, size = 36.dp)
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
                            TextButton(onClick = { viewModel.acceptRequest(friend) }) {
                                Text(text = "Accept", color = MintAccent)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }

            Spacer(Modifier.height(24.dp))
            AvenSectionHeader(title = "Private chats")
            Spacer(Modifier.height(10.dp))
            if (state.friends.isEmpty() && !state.isLoading) {
                AvenStatePanel(
                    eyebrow = "NO CHATS YET",
                    title = "Find someone to talk to",
                    message = "Add a friend by username, then start a private conversation.",
                    primaryLabel = "Find friends",
                    onPrimary = onOpenFriends
                )
            } else {
                state.friends.forEach { friend ->
                    AvenGlassSurface(modifier = Modifier.fillMaxWidth(), onClick = {
                        viewModel.startChat(friend, onOpenChat)
                    }) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AvenAvatar(name = friend.user.username, size = 36.dp)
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
                            Text(
                                text = "Message",
                                style = MaterialTheme.typography.labelLarge,
                                color = MintAccent
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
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
                    AvenButton(text = "Find a room", onClick = onOpenCommunity)
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

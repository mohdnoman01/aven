package com.aven.feature.chat

import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImagePainter
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import com.aven.core.designsystem.components.AvenGradientBackground
import com.aven.core.designsystem.components.AvenIconButton
import com.aven.core.designsystem.components.AvenScreenHeader
import com.aven.core.designsystem.components.AvenStatePanel
import com.aven.core.designsystem.icons.AvenIcons
import com.aven.core.designsystem.theme.AvenBorder
import com.aven.core.designsystem.theme.AvenLavender
import com.aven.core.designsystem.theme.AvenLavenderMuted
import com.aven.core.designsystem.theme.AvenSurface
import com.aven.core.designsystem.theme.AvenSurfaceElevated
import com.aven.core.designsystem.theme.AvenViolet
import com.aven.core.designsystem.theme.MintAccent
import com.aven.core.designsystem.theme.AvenVioletSoft
import com.aven.core.designsystem.theme.TextMuted
import com.aven.core.model.MessageType
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun ChatScreen(
    onOpenCommunity: () -> Unit,
    onOpenFriends: () -> Unit = {},
    onOpenChat: (String, String) -> Unit = { _, _ -> },
    onBack: () -> Unit = {},
    roomId: String? = null,
    roomName: String? = null,
    currentUserId: String? = null,
    onOpenRoomInfo: (String) -> Unit = {}
) {
    if (roomId.isNullOrBlank()) {
        ChatHomeScreen(onOpenCommunity = onOpenCommunity, onOpenFriends = onOpenFriends, onOpenChat = onOpenChat)
    } else {
        ChatThreadScreen(roomId = roomId, roomName = roomName, currentUserId = currentUserId, onBack = onBack, onOpenRoomInfo = onOpenRoomInfo)
    }
}

@Composable
private fun ChatHomeScreen(
    onOpenCommunity: () -> Unit,
    onOpenFriends: () -> Unit,
    onOpenChat: (String, String) -> Unit,
    viewModel: JoinedRoomsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState
    // Personal chats only: rooms live in Community/Home now.
    val directChats = state.rooms.filter { it.isDirect || it.communityId == "dm" }
    AvenGradientBackground {
        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp)) {
            AvenScreenHeader(title = "Chats", subtitle = "Your personal conversations.")
            TextButton(onClick = onOpenFriends) { Text("Find friends", color = AvenVioletSoft) }
            when {
                state.loading -> AvenStatePanel(title = "Loading", message = "Getting your chats...")
                state.error != null -> AvenStatePanel(title = "Could not load chats", message = state.error.orEmpty(), primaryLabel = "Try again", onPrimary = viewModel::load)
                directChats.isEmpty() -> AvenStatePanel(title = "No chats yet", message = "Find a friend to start a direct message.", primaryLabel = "Find friends", onPrimary = onOpenFriends)
                else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
                    items(directChats, key = { it.id }) { room ->
                        Box(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(AvenSurface).border(1.dp, AvenBorder, RoundedCornerShape(16.dp)).clickable { onOpenChat(room.id, room.name) }.padding(horizontal = 16.dp, vertical = 14.dp)) {
                            Column {
                                Text(room.name.ifBlank { "Direct message" }, color = AvenLavender, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = room.lastMessagePreview?.takeIf { it.isNotBlank() } ?: "Direct message",
                                    color = TextMuted,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatThreadScreen(roomId: String? = null, roomName: String? = null, currentUserId: String? = null, onBack: () -> Unit = {}, onOpenRoomInfo: (String) -> Unit = {}, viewModel: ChatViewModel = hiltViewModel()) {
    val state by viewModel.uiState
    val context = LocalContext.current
    val listState = rememberLazyListState()
    var showStickers by remember { mutableStateOf(false) }
    var previewMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var actionMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var showViewersFor by remember { mutableStateOf<ChatMessage?>(null) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val maxPickerItems = remember {
        val limit = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { MediaStore.getPickImagesMaxLimit() }.getOrDefault(Int.MAX_VALUE)
        } else {
            Int.MAX_VALUE
        }
        minOf(10, limit).coerceAtLeast(2)
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(maxPickerItems)) { uris ->
        if (uris.isNotEmpty()) viewModel.addImages(uris, 10)
    }

    LaunchedEffect(roomId, roomName, currentUserId) { viewModel.bindRoom(roomId, roomName, currentUserId) }
    LaunchedEffect(state.messages.firstOrNull()?.id) {
        if (state.messages.isNotEmpty()) listState.animateScrollToItem(0)
    }
    // reverseLayout: the last index is the visual top (oldest end).
    val reachedOlderEnd by remember {
        derivedStateOf {
            state.messages.isNotEmpty() && listState.firstVisibleItemIndex >= state.messages.lastIndex - 2
        }
    }
    LaunchedEffect(reachedOlderEnd) {
        if (reachedOlderEnd) viewModel.loadOlder()
    }

    AvenGradientBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            AvenScreenHeader(
                title = state.roomName,
                subtitle = "Keep it real.",
                onBack = onBack,
                action = {
                    TextButton(onClick = { roomId?.let(onOpenRoomInfo) }) {
                        Text("About", color = AvenLavenderMuted)
                    }
                }
            )
            if (state.error != null) {
                Text(state.error.orEmpty(), color = AvenVioletSoft, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 8.dp))
            }
            if (state.isDirectBlocked) {
                Text(
                    text = "You blocked this person. Messages are paused here — unblock them from Settings to continue.",
                    color = TextMuted,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }
            val chatItems = remember(state.messages, state.members, state.isDirect) {
                buildChatItems(
                    messagesNewestFirst = state.messages,
                    members = state.members,
                    myId = currentUserId,
                    isDirect = state.isDirect,
                    lastReadAtOpen = state.lastReadAtOpen
                )
            }
            LazyColumn(
                state = listState,
                reverseLayout = true,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.Bottom)
            ) {
                items(chatItems, key = { it.key }) { item ->
                    when (item) {
                        is ChatItem.TimeSeparator -> Text(
                            text = item.label,
                            color = TextMuted,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        ChatItem.NewMessagesDivider -> Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)
                        ) {
                            androidx.compose.foundation.layout.Box(
                                Modifier.weight(1f).height(1.dp).background(AvenBorder)
                            )
                            Text(
                                text = "New messages",
                                color = TextMuted,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 10.dp)
                            )
                            androidx.compose.foundation.layout.Box(
                                Modifier.weight(1f).height(1.dp).background(AvenBorder)
                            )
                        }
                        is ChatItem.SystemLine -> Text(
                            text = item.text,
                            color = TextMuted,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        is ChatItem.MessageItem -> MessageRow(
                            message = item.message,
                            isFirstInRun = item.isFirstInRun,
                            isLastInRun = item.isLastInRun,
                            showName = item.showName,
                            showAvatar = item.showAvatar,
                            memberName = state.members[item.message.senderId]?.displayName ?: item.message.senderName,
                            memberAvatarUrl = state.members[item.message.senderId]?.avatarUrl,
                            onImageClick = {
                                previewMessage = it
                                viewModel.consumeImageView(it)
                            },
                            onLongPress = { actionMessage = it },
                            onReply = { viewModel.startReply(it) },
                            onDoubleTap = { viewModel.toggleHeartReaction(it) },
                            onSeenClick = if (item.message.isMine && item.message.seenCount > 0) {
                                {
                                    viewModel.loadViewers(item.message.id)
                                    previewMessage = null
                                    actionMessage = null
                                    showViewersFor = item.message
                                }
                            } else null
                        )
                    }
                }
                if (state.isLoadingOlder) {
                    item(key = "older-loading") {
                        Text(
                            text = "Loading older messages…",
                            color = TextMuted,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                }
            }

            state.selectionHint?.let {
                Text(it, color = AvenVioletSoft, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 6.dp))
            }

            state.replyingTo?.let { target ->
                ComposerContextBar(
                    label = "Replying to ${target.senderName.ifBlank { "message" }}",
                    body = target.preview(),
                    onClose = viewModel::cancelComposerContext
                )
            }
            state.editingMessageId?.let {
                ComposerContextBar(label = "Editing message", body = "Update and send", onClose = viewModel::cancelComposerContext)
            }

            if (state.selectedImageUris.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                    items(state.selectedImageUris, key = { it.toString() }) { uri ->
                        Box(modifier = Modifier.size(72.dp)) {
                            SubcomposeAsyncImage(
                                model = uri,
                                contentDescription = "Selected photo",
                                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)),
                                contentScale = ContentScale.Crop
                            ) {
                                when (painter.state) {
                                    is AsyncImagePainter.State.Loading -> Box(Modifier.fillMaxSize().background(AvenSurface))
                                    is AsyncImagePainter.State.Error -> Box(Modifier.fillMaxSize().background(AvenSurface), contentAlignment = Alignment.Center) { Text("!", color = TextMuted) }
                                    else -> SubcomposeAsyncImageContent()
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(2.dp)
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(AvenSurface.copy(alpha = 0.9f))
                                    .clickable { viewModel.removeImage(uri) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Remove photo", tint = AvenLavender, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }

            ComposerBar(
                draft = state.draft,
                hasImages = state.selectedImageUris.isNotEmpty(),
                sending = state.sending || state.isDirectBlocked,
                isEditing = state.editingMessageId != null,
                onDraftChange = viewModel::onDraftChange,
                onPickImages = {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onStickerClick = { showStickers = true },
                onSend = {
                    // Ask the IME to restart so it drops its composing text,
                    // otherwise the keyboard re-sends the just-sent text.
                    val imm = context.getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager
                    imm?.restartInput(null)
                    viewModel.sendMessage(
                        readBytes = { uri -> context.contentResolver.openInputStream(uri)?.use { it.readBytes() } },
                        mimeType = { uri -> context.contentResolver.getType(uri) }
                    )
                }
            )
        }
    }

    previewMessage?.let { message ->
        Dialog(onDismissRequest = { previewMessage = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Box(
                modifier = Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black).clickable { previewMessage = null },
                contentAlignment = Alignment.Center
            ) {
                val model = message.imageUri ?: message.mediaUrl
                if (model != null) {
                    SubcomposeAsyncImage(
                        model = model,
                        contentDescription = "Full screen image",
                        modifier = Modifier.fillMaxSize().padding(12.dp),
                        contentScale = ContentScale.Fit
                    ) {
                        when (painter.state) {
                            is AsyncImagePainter.State.Loading -> Box(Modifier.size(120.dp).background(AvenSurface, RoundedCornerShape(16.dp)))
                            is AsyncImagePainter.State.Error -> Text("Image unavailable", color = AvenLavenderMuted)
                            else -> SubcomposeAsyncImageContent()
                        }
                    }
                } else {
                    Text("Image unavailable", color = AvenLavenderMuted)
                }
                AvenIconButton(
                    icon = Icons.Default.Close,
                    contentDescription = "Close image",
                    onClick = { previewMessage = null },
                    tint = AvenLavender,
                    modifier = Modifier.align(Alignment.TopEnd).padding(16.dp)
                )
            }
        }
    }

    actionMessage?.let { message ->
        // Centered popup instead of a bottom sheet: every action stays
        // reachable regardless of navigation-bar style or keyboard state.
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { actionMessage = null },
            title = { Text("Message options") },
            text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = { viewModel.startReply(message); actionMessage = null }, modifier = Modifier.fillMaxWidth()) { Text("Reply", color = AvenLavender) }
                if (message.isMine && !message.isDeleted && message.type == MessageType.TEXT) {
                    TextButton(onClick = { viewModel.startEdit(message); actionMessage = null }, modifier = Modifier.fillMaxWidth()) { Text("Edit", color = AvenLavender) }
                }
                if (message.isMine && !message.isDeleted) {
                    TextButton(onClick = { viewModel.unsendMessage(message); actionMessage = null }, modifier = Modifier.fillMaxWidth()) { Text("Unsend", color = AvenVioletSoft) }
                }
                if (!message.isMine && !message.isDeleted) {
                    TextButton(
                        onClick = {
                            viewModel.reportMessage(message)
                            actionMessage = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Report this message", color = AvenLavenderMuted) }
                }
                if (!message.isDeleted && message.isMine.not()) {
                    TextButton(
                        onClick = {
                            viewModel.deleteMessageForRoom(message)
                            actionMessage = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Delete for everyone", color = MaterialTheme.colorScheme.error) }
                }
            }
            },
            confirmButton = {
                TextButton(onClick = { actionMessage = null }) { Text("Close") }
            }
        )
    }

    showViewersFor?.let { target ->
        ModalBottomSheet(onDismissRequest = { showViewersFor = null }, sheetState = sheetState) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Seen by", style = MaterialTheme.typography.titleMedium, color = AvenLavender)
                when {
                    viewModel.viewersLoading -> Text(
                        text = "Loading...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted
                    )
                    viewModel.viewersForMessage.isEmpty() -> Text(
                        text = "No one has seen this yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted
                    )
                    else -> viewModel.viewersForMessage.forEach { viewer ->
                        androidx.compose.foundation.layout.Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            com.aven.core.designsystem.components.AvenAvatar(
                                name = viewer.username,
                                size = 36.dp,
                                avatarUrl = viewer.avatarUrl
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(viewer.displayName, style = MaterialTheme.typography.bodyLarge)
                                Text("@${viewer.username}", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }

    if (showStickers) {
        ModalBottomSheet(onDismissRequest = { showStickers = false }, sheetState = sheetState) {
            AvenStatePanel(
                title = "Stickers coming soon",
                message = "Sticker packs are on the way.",
                modifier = Modifier.padding(20.dp)
            )
            Spacer(Modifier.height(20.dp))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageRow(
    message: ChatMessage,
    isFirstInRun: Boolean = true,
    isLastInRun: Boolean = true,
    showName: Boolean = false,
    showAvatar: Boolean = false,
    memberName: String = "",
    memberAvatarUrl: String? = null,
    onImageClick: (ChatMessage) -> Unit,
    onLongPress: (ChatMessage) -> Unit,
    onReply: (ChatMessage) -> Unit,
    onDoubleTap: (ChatMessage) -> Unit = {},
    onSeenClick: (() -> Unit)? = null
) {
    val limited = message.type == MessageType.PHOTO && message.viewLimit != com.aven.core.model.ViewLimit.UNLIMITED
    val consumed = limited && message.myViewCount >= message.viewLimit.value
    val offsetX = remember(message.id) { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val replyTrigger = 72f
    val maxOffset = 120f

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = if (isFirstInRun) 10.dp else 1.dp)
            .pointerInput(message.id, message.isDeleted) {
                if (message.isDeleted) return@pointerInput
                detectHorizontalDragGestures(
                    onHorizontalDrag = { _, dragAmount ->
                        val next = (offsetX.value + dragAmount).coerceIn(-maxOffset, maxOffset)
                        scope.launch { offsetX.snapTo(next) }
                    },
                    onDragEnd = {
                        val shouldReply = kotlin.math.abs(offsetX.value) >= replyTrigger
                        scope.launch {
                            offsetX.animateTo(0f)
                            if (shouldReply) onReply(message)
                        }
                    },
                    onDragCancel = { scope.launch { offsetX.animateTo(0f) } }
                )
            },
        horizontalArrangement = if (message.isMine) Arrangement.End else Arrangement.Start
    ) {
        if (!message.isMine) {
            if (showAvatar) {
                com.aven.core.designsystem.components.AvenAvatar(
                    name = memberName.ifBlank { message.senderName },
                    size = 30.dp,
                    avatarUrl = memberAvatarUrl
                )
            } else {
                Spacer(Modifier.width(30.dp))
            }
            Spacer(Modifier.width(8.dp))
        }
        Box(modifier = Modifier.offset { IntOffset(offsetX.value.roundToInt(), 0) }) {
            if (message.isDeleted) {
                Bubble(message.isMine, onLongPress = { onLongPress(message) }) {
                    Text("Message unsent", color = TextMuted, style = MaterialTheme.typography.bodyMedium)
                }
            } else if (message.type == MessageType.PHOTO && (message.imageUri != null || message.mediaUrl != null)) {
                if (consumed && !message.isMine) {
                    Bubble(message.isMine, onLongPress = { onLongPress(message) }) { Text("Opened", color = TextMuted, style = MaterialTheme.typography.bodyMedium) }
                } else {
                    SubcomposeAsyncImage(
                        model = message.imageUri ?: message.mediaUrl,
                        contentDescription = "Image message",
                        modifier = Modifier.widthIn(max = 240.dp).heightIn(max = 320.dp).clip(RoundedCornerShape(18.dp)).combinedClickable(onClick = { onImageClick(message) }, onLongClick = { onLongPress(message) }),
                        contentScale = ContentScale.Fit
                    ) {
                        when (painter.state) {
                            is AsyncImagePainter.State.Loading -> Box(Modifier.size(180.dp, 120.dp).background(AvenSurface, RoundedCornerShape(18.dp)))
                            is AsyncImagePainter.State.Error -> Box(Modifier.size(180.dp, 120.dp).background(AvenSurface, RoundedCornerShape(18.dp)), contentAlignment = Alignment.Center) { Text("Image unavailable", color = TextMuted) }
                            else -> SubcomposeAsyncImageContent()
                        }
                    }
                }
            } else if (!message.text.isNullOrBlank()) {
                Column {
                    if (showName) {
                        Text(
                            text = memberName.ifBlank { message.senderName },
                            color = TextMuted,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(start = 4.dp, bottom = 2.dp)
                        )
                    }
                Bubble(message.isMine, onLongPress = { onLongPress(message) }, onDoubleTap = { onDoubleTap(message) }) {
                    message.replyPreview?.let {
                        Text(
                            text = (message.replySenderName?.let { n -> "replied to $n" } ?: "replied to") + "\n" + it,
                            color = TextMuted,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                    Text(message.text.orEmpty(), color = if (message.isMine) AvenLavender else AvenLavenderMuted, style = MaterialTheme.typography.bodyMedium)
                    if (message.editedAt != null) {
                        Text("edited", color = TextMuted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 2.dp))
                    }
                    if (message.isMine && message.seenCount > 0 && onSeenClick != null) {
                        Text(
                            text = if (message.seenCount == 1) "Seen" else "Seen by ${message.seenCount}",
                            color = TextMuted,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(top = 2.dp).clickable(onClick = onSeenClick)
                        )
                    }
                }
                    if (message.reactions.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            message.reactions.forEach { (emoji, count) ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(AvenSurfaceElevated)
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "${emojiLabel(emoji)} $count",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (message.myReaction == emoji) MintAccent else AvenLavenderMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Bubble(
    isMine: Boolean,
    onLongPress: () -> Unit,
    onDoubleTap: () -> Unit = {},
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    val bg = if (isMine) AvenViolet else AvenSurface
    val border = if (isMine) null else AvenBorder
    Box(
        modifier = Modifier
            .widthIn(max = 280.dp)
            .clip(shape)
            .background(bg)
            .then(if (border != null) Modifier.border(1.dp, border, shape) else Modifier)
            .combinedClickable(onClick = {}, onLongClick = onLongPress, onDoubleClick = onDoubleTap)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Column { content() }
    }
}

private fun emojiLabel(code: String): String = when (code) {
    "heart" -> "♥"
    "laugh" -> "😂"
    "surprised" -> "😮"
    "sad" -> "😢"
    "angry" -> "😠"
    "thumbs_up" -> "👍"
    else -> code
}

@Composable
private fun ComposerContextBar(label: String, body: String, onClose: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp).clip(RoundedCornerShape(12.dp)).background(AvenSurface).border(1.dp, AvenBorder, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, color = AvenVioletSoft, style = MaterialTheme.typography.labelSmall)
            Text(body, color = TextMuted, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        AvenIconButton(icon = Icons.Default.Close, contentDescription = "Cancel", onClick = onClose, tint = AvenLavenderMuted)
    }
}

@Composable
private fun ComposerBar(
    draft: String,
    hasImages: Boolean,
    sending: Boolean,
    isEditing: Boolean,
    onDraftChange: (String) -> Unit,
    onPickImages: () -> Unit,
    onStickerClick: () -> Unit,
    onSend: () -> Unit
) {
    // TextFieldValue (not a plain String) so the field drops its IME
    // composing region when the ViewModel clears the draft after send.
    // The key changes whenever the draft is cleared externally (after send)
    // so the text field is recreated empty instead of keeping stale IME text.
    var resetKey by remember { mutableStateOf(0) }
    var lastDraft by remember { mutableStateOf("") }
    LaunchedEffect(draft) {
        if (draft.isEmpty() && lastDraft.isNotEmpty()) {
            resetKey++
        }
        lastDraft = draft
    }
    var fieldValue by remember(resetKey) { mutableStateOf(TextFieldValue("")) }
    val canSend = (draft.isNotBlank() || (hasImages && !isEditing)) && !sending
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(AvenSurface)
            .border(1.dp, AvenBorder, RoundedCornerShape(28.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        androidx.compose.runtime.key(resetKey) {
        BasicTextField(
            value = fieldValue,
            onValueChange = { next ->
                fieldValue = next
                onDraftChange(next.text)
            },
            modifier = Modifier.weight(1f).heightIn(min = 40.dp, max = 120.dp).padding(horizontal = 8.dp, vertical = 10.dp),
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = AvenLavender),
            cursorBrush = SolidColor(AvenVioletSoft),
            maxLines = 5,
            decorationBox = { inner ->
                Box {
                    if (draft.isEmpty()) Text("Message...", color = TextMuted, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    inner()
                }
            }
        )
        }
        AnimatedContent(targetState = canSend || sending, label = "composer-action") { showSend ->
            if (showSend) {
                TextButton(onClick = onSend, enabled = canSend, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(if (sending) "..." else if (isEditing) "Save" else "Send", color = AvenVioletSoft)
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StickerButton(onClick = onStickerClick)
                    AvenIconButton(icon = AvenIcons.Add, contentDescription = "Add photos", onClick = onPickImages, tint = AvenLavenderMuted)
                }
            }
        }
    }
}

@Composable
private fun StickerButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(48.dp).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(24.dp)) {
            drawRoundRect(color = AvenLavenderMuted, style = Stroke(width = 2.dp.toPx()), cornerRadius = androidx.compose.ui.geometry.CornerRadius(6.dp.toPx()))
            val fold = size.width * 0.28f
            drawLine(AvenLavenderMuted, androidx.compose.ui.geometry.Offset(size.width - fold, 0f), androidx.compose.ui.geometry.Offset(size.width, fold), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
            drawLine(AvenLavenderMuted, androidx.compose.ui.geometry.Offset(size.width - fold, 0f), androidx.compose.ui.geometry.Offset(size.width - fold, fold), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
            drawLine(AvenLavenderMuted, androidx.compose.ui.geometry.Offset(size.width - fold, fold), androidx.compose.ui.geometry.Offset(size.width, fold), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
        }
    }
}

private fun ChatMessage.preview(): String = when {
    isDeleted -> "Message unsent"
    type == MessageType.PHOTO -> "Photo"
    !text.isNullOrBlank() -> text
    else -> "Message"
}


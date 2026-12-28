package com.aven.feature.chat

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.Slider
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import androidx.compose.ui.unit.sp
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
    viewModel: ChatListViewModel = hiltViewModel()
) {
    val state = viewModel.uiState
    AvenGradientBackground {
        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp)) {
            AvenScreenHeader(title = "Chats", subtitle = "Your personal conversations.")
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onOpenFriends) { Text("Find friends", color = AvenVioletSoft) }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = viewModel::load) { Text("Refresh", color = AvenLavenderMuted) }
            }
            com.aven.core.designsystem.components.AvenTextField(
                value = state.query,
                onValueChange = viewModel::onQueryChange,
                label = "Search chats",
                placeholder = "Name or username"
            )
            Spacer(Modifier.height(10.dp))
            when {
                state.loading -> AvenStatePanel(title = "Loading", message = "Getting your chats...")
                state.error != null -> AvenStatePanel(title = "Could not load chats", message = state.error.orEmpty(), primaryLabel = "Try again", onPrimary = viewModel::load)
                state.conversations.isEmpty() -> AvenStatePanel(title = "No chats yet", message = "Find a friend to start a direct message.", primaryLabel = "Find friends", onPrimary = onOpenFriends)
                state.visible.isEmpty() -> AvenStatePanel(title = "No matches", message = "Nobody matches that search yet.")
                else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
                    items(state.visible, key = { it.roomId }) { conv ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(AvenSurface)
                                .border(1.dp, AvenBorder, RoundedCornerShape(16.dp))
                                .clickable { onOpenChat(conv.roomId, conv.displayTitle) }
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            com.aven.core.designsystem.components.AvenAvatar(
                                name = conv.displayTitle,
                                size = 48.dp,
                                avatarUrl = conv.avatarUrl
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    conv.displayTitle,
                                    color = if (conv.unreadCount > 0) AvenLavender else AvenLavender,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = conv.lastMessagePreview?.takeIf { it.isNotBlank() } ?: "Direct message",
                                    color = if (conv.unreadCount > 0) AvenLavenderMuted else TextMuted,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                conv.lastMessageAt?.let { at ->
                                    Text(formatListTime(at), color = TextMuted, style = MaterialTheme.typography.labelSmall)
                                }
                                if (conv.muted) {
                                    Text("Muted", color = TextMuted, style = MaterialTheme.typography.labelSmall)
                                }
                                if (conv.unreadCount > 0) {
                                    Spacer(Modifier.height(4.dp))
                                    Box(
                                        modifier = Modifier.size(22.dp).clip(CircleShape).background(AvenViolet),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            if (conv.unreadCount > 99) "99+" else conv.unreadCount.toString(),
                                            color = androidx.compose.ui.graphics.Color.White,
                                            style = MaterialTheme.typography.labelSmall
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
}

private fun formatListTime(epochMs: Long): String {
    val zone = java.time.ZoneId.systemDefault()
    val date = java.time.Instant.ofEpochMilli(epochMs).atZone(zone)
    val today = java.time.LocalDate.now(zone)
    return when (date.toLocalDate()) {
        today -> java.time.format.DateTimeFormatter.ofPattern("h:mm a", java.util.Locale.US).format(date)
        today.minusDays(1) -> "Yesterday"
        else -> java.time.format.DateTimeFormatter.ofPattern("MMM d", java.util.Locale.US).format(date)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChatThreadScreen(roomId: String? = null, roomName: String? = null, currentUserId: String? = null, onBack: () -> Unit = {}, onOpenRoomInfo: (String) -> Unit = {}, viewModel: ChatViewModel = hiltViewModel()) {
    val state by viewModel.uiState
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val scrollScope = rememberCoroutineScope()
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

    // Voice notes: recorder + permission + 2-minute ticker with auto-send.
    val recorder = remember { VoiceRecorder(context) }
    var isRecording by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableStateOf(0) }
    var recordingLevel by remember { mutableStateOf(0f) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val uri = pendingCameraUri
        pendingCameraUri = null
        if (success && uri != null) viewModel.addImages(listOf(uri), 10)
    }
    val micPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            if (recorder.start()) {
                isRecording = true
                recordingSeconds = 0
            }
        } else {
            Toast.makeText(context, "Microphone permission is needed for voice notes.", Toast.LENGTH_SHORT).show()
        }
    }
    fun startRecording() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            if (recorder.start()) {
                isRecording = true
                recordingSeconds = 0
            } else {
                Toast.makeText(context, "Could not start recording.", Toast.LENGTH_SHORT).show()
            }
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
    fun stopRecording(send: Boolean) {
        if (!isRecording) return
        val elapsed = recorder.elapsedMs()
        val file = recorder.stop()
        isRecording = false
        recordingSeconds = 0
        recordingLevel = 0f
        if (!send) {
            runCatching { file?.delete() }
            return
        }
        if (file == null || elapsed < 1_000L) {
            runCatching { file?.delete() }
            Toast.makeText(context, "Recording was too short.", Toast.LENGTH_SHORT).show()
            return
        }
        val bytes = runCatching { file.readBytes() }.getOrNull()
        if (bytes == null || bytes.isEmpty()) {
            Toast.makeText(context, "Could not read that recording.", Toast.LENGTH_SHORT).show()
            runCatching { file.delete() }
            return
        }
        viewModel.sendVoiceNote(bytes, elapsed.toInt()) { ok ->
            if (ok) runCatching { file.delete() }
        }
    }
    LaunchedEffect(isRecording) {
        if (isRecording) {
            while (true) {
                val ms = recorder.elapsedMs()
                recordingSeconds = (ms / 1000L).toInt()
                recordingLevel = (recorder.amplitude() / 32767f).coerceIn(0f, 1f)
                if (ms >= 120_000L) {
                    stopRecording(send = true)
                    break
                }
                kotlinx.coroutines.delay(200L)
            }
        }
    }
    androidx.compose.runtime.DisposableEffect(roomId) {
        onDispose {
            viewModel.leaveTyping()
            if (isRecording) recorder.cancel()
        }
    }
    fun launchCamera() {
        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
        val file = File(dir, "photo_${System.currentTimeMillis()}.jpg")
        val uri = runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }.getOrNull()
        if (uri == null) {
            Toast.makeText(context, "Camera is unavailable right now.", Toast.LENGTH_SHORT).show()
            return
        }
        pendingCameraUri = uri
        runCatching { cameraLauncher.launch(uri) }
            .onFailure {
                pendingCameraUri = null
                Toast.makeText(context, "Camera is unavailable right now.", Toast.LENGTH_SHORT).show()
            }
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
            if (state.loading) {
                AvenStatePanel(
                    title = "Loading",
                    message = "Getting messages...",
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
            } else if (chatItems.isEmpty()) {
                AvenStatePanel(
                    title = "No messages yet",
                    message = "Say hello to start the conversation.",
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
            } else LazyColumn(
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
                            onVoiceToggle = { viewModel.toggleVoicePlayback(it) },
                            onVoiceSeek = { msg, pos -> viewModel.seekVoicePlayback(msg, pos) },
                            onSpeedCycle = { viewModel.cyclePlaybackSpeed() },
                            isPlayingThis = state.playingMessageId == item.message.id,
                            playbackPositionMs = if (state.playingMessageId == item.message.id) state.playbackPositionMs else 0L,
                            playbackDurationMs = item.message.mediaDurationMs?.toLong() ?: 0L,
                            playbackSpeed = state.playbackSpeed,
                            onReplyPreviewClick = { targetId ->
                                val index = chatItems.indexOfFirst {
                                    it is ChatItem.MessageItem && it.message.id == targetId
                                }
                                if (index >= 0) {
                                    // listState is captured from the thread scope.
                                    scrollScope.launch { listState.animateScrollToItem(index) }
                                }
                            },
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

            state.typingName?.let { name ->
                Text(
                    text = "$name is typing...",
                    color = TextMuted,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
            }

            if (isRecording) {
                RecordingBar(
                    seconds = recordingSeconds,
                    level = recordingLevel,
                    onCancel = { stopRecording(send = false) },
                    onSend = { stopRecording(send = true) }
                )
            } else {
                ComposerBar(
                    draft = state.draft,
                    hasImages = state.selectedImageUris.isNotEmpty(),
                    sending = state.sending || state.isDirectBlocked || state.voiceUploading,
                    isEditing = state.editingMessageId != null,
                    onDraftChange = viewModel::onDraftChange,
                    onPickImages = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onPickCamera = { launchCamera() },
                    onMicClick = { startRecording() },
                    onStickerClick = { showStickers = true },
                    onSend = {
                        // Ask the IME to restart so it drops its composing text,
                        // otherwise the keyboard re-sends the just-sent text.
                        val imm = context.getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager
                        imm?.restartInput(null)
                        viewModel.sendMessage(
                            readBytes = { uri -> compressImageBytes(context, uri) },
                            mimeType = { uri -> context.contentResolver.getType(uri) }
                        )
                    }
                )
            }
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
                if (!message.isDeleted && !message.text.isNullOrBlank()) {
                    TextButton(
                        onClick = {
                            val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                            clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("message", message.text))
                            actionMessage = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Copy", color = AvenLavender) }
                }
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
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("AVEN stickers", style = MaterialTheme.typography.titleMedium, color = AvenLavender)
                Text("Tap one to send it.", color = TextMuted, style = MaterialTheme.typography.bodySmall)
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AVEN_STICKERS.forEach { (id, glyph) ->
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(AvenSurface)
                                .border(1.dp, AvenBorder, RoundedCornerShape(16.dp))
                                .clickable {
                                    showStickers = false
                                    viewModel.sendSticker(id, glyph)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(glyph, fontSize = 40.sp)
                        }
                    }
                }
            }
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
    onVoiceToggle: (ChatMessage) -> Unit = {},
    onVoiceSeek: (ChatMessage, Long) -> Unit = { _, _ -> },
    onSpeedCycle: () -> Unit = {},
    isPlayingThis: Boolean = false,
    playbackPositionMs: Long = 0L,
    playbackDurationMs: Long = 0L,
    playbackSpeed: Float = 1f,
    onReplyPreviewClick: (String) -> Unit = {},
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
            } else if (message.type == MessageType.STICKER) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .combinedClickable(onClick = {}, onLongClick = { onLongPress(message) }, onDoubleClick = { onDoubleTap(message) })
                        .padding(6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = message.stickerGlyph?.takeIf { it.isNotBlank() } ?: "★",
                        fontSize = 64.sp
                    )
                }
            } else if (message.type == MessageType.AUDIO) {
                Bubble(message.isMine, onLongPress = { onLongPress(message) }, onDoubleTap = { onDoubleTap(message) }) {
                    VoiceNoteContent(
                        message = message,
                        isPlaying = isPlayingThis,
                        positionMs = playbackPositionMs,
                        durationMs = playbackDurationMs.takeIf { it > 0L } ?: message.mediaDurationMs?.toLong() ?: 0L,
                        speed = playbackSpeed,
                        onToggle = { onVoiceToggle(message) },
                        onSeek = { pos -> onVoiceSeek(message, pos) },
                        onSpeedCycle = onSpeedCycle
                    )
                }
                if (message.reactions.isNotEmpty()) {
                    ReactionChips(message)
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
                            modifier = Modifier
                                .padding(bottom = 4.dp)
                                .clickable {
                                    message.replyToMessageId?.let(onReplyPreviewClick)
                                }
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ComposerBar(
    draft: String,
    hasImages: Boolean,
    sending: Boolean,
    isEditing: Boolean,
    onDraftChange: (String) -> Unit,
    onPickImages: () -> Unit,
    onPickCamera: () -> Unit,
    onMicClick: () -> Unit,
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
    var emojiOpen by remember { mutableStateOf(false) }
    val canSend = (draft.isNotBlank() || (hasImages && !isEditing)) && !sending
    Column(modifier = Modifier.fillMaxWidth()) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(AvenSurface)
            .border(1.dp, AvenBorder, RoundedCornerShape(28.dp))
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        TextButton(
            onClick = { emojiOpen = !emojiOpen },
            modifier = Modifier.heightIn(min = 48.dp)
        ) {
            Text("\uD83D\uDE0A", fontSize = 22.sp)
        }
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
                    TextButton(onClick = onPickCamera, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("\uD83D\uDCF7", fontSize = 20.sp)
                    }
                    AvenIconButton(icon = AvenIcons.Add, contentDescription = "Add photos", onClick = onPickImages, tint = AvenLavenderMuted)
                    TextButton(onClick = onMicClick, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("\uD83C\uDF99\uFE0F", fontSize = 20.sp)
                    }
                }
            }
        }
    }
    if (emojiOpen) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(AvenSurface)
                .border(1.dp, AvenBorder, RoundedCornerShape(20.dp))
                .padding(horizontal = 10.dp, vertical = 10.dp)
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                EMOJI_INSERTS.forEach { emoji ->
                    TextButton(
                        onClick = {
                            val sel = fieldValue.selection
                            val start = minOf(sel.start, sel.end).coerceIn(0, fieldValue.text.length)
                            val end = maxOf(sel.start, sel.end).coerceIn(start, fieldValue.text.length)
                            val inserted = fieldValue.text.replaceRange(start, end, emoji)
                            fieldValue = TextFieldValue(inserted, TextRange(start + emoji.length))
                            onDraftChange(inserted)
                        },
                        modifier = Modifier.size(52.dp),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text(emoji, fontSize = 26.sp)
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun StickerButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(48.dp).clip(CircleShape)
            .semantics { contentDescription = "Send a sticker" }
            .clickable(onClick = onClick),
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
    type == MessageType.VIDEO -> "Video"
    type == MessageType.AUDIO -> "Voice message"
    type == MessageType.STICKER -> stickerGlyph?.takeIf { it.isNotBlank() } ?: "Sticker"
    !text.isNullOrBlank() -> text
    else -> "Message"
}

/** First-party sticker pack (glyph stickers; ids are stored in payloadJson). */
private val AVEN_STICKERS: List<Pair<String, String>> = listOf(
    "wave" to "\uD83D\uDC4B",
    "heart" to "❤️",
    "laugh" to "\uD83D\uDE02",
    "fire" to "\uD83D\uDD25",
    "clap" to "\uD83D\uDC4F",
    "star" to "⭐",
    "coffee" to "☕",
    "music" to "\uD83C\uDFB5",
    "ok" to "\uD83D\uDC4C",
    "love" to "\uD83D\uDC95",
    "wow" to "\uD83D\uDE2E",
    "party" to "\uD83C\uDF89"
)

private val EMOJI_INSERTS: List<String> = listOf(
    "\uD83D\uDE00", "\uD83D\uDE02", "\u2764\uFE0F", "\uD83D\uDE0D", "\uD83D\uDE0E",
    "\uD83D\uDE22", "\uD83D\uDE33", "\uD83D\uDE34", "\uD83D\uDE21", "\uD83D\uDE0A",
    "\uD83D\uDE07", "\uD83E\uDD14", "\uD83D\uDE4F", "\uD83D\uDC4D", "\uD83D\uDC4E",
    "\uD83D\uDC4F", "\uD83D\uDD25", "\uD83C\uDF89", "\uD83C\uDF88", "\uD83C\uDFB5",
    "\uD83D\uDCA1", "\u2615", "\u2764", "\uD83D\uDE80", "\uD83D\uDC4B"
)

@Composable
private fun ReactionChips(message: ChatMessage) {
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

@Composable
private fun VoiceNoteContent(
    message: ChatMessage,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    speed: Float,
    onToggle: () -> Unit,
    onSeek: (Long) -> Unit,
    onSpeedCycle: () -> Unit
) {
    val bars = remember(message.id) {
        val rnd = kotlin.random.Random(message.id.hashCode().toLong())
        List(18) { 0.35f + rnd.nextFloat() * 0.65f }
    }
    val safeDuration = durationMs.coerceAtLeast(1L)
    val fraction = (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    var sliderValue by remember(message.id, isPlaying) { mutableStateOf(fraction) }
    LaunchedEffect(positionMs) {
        if (isPlaying) sliderValue = fraction
    }
    Column(modifier = Modifier.widthIn(min = 200.dp, max = 260.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onToggle) {
                Text(if (isPlaying) "❚❚" else "▶", color = AvenVioletSoft)
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                bars.forEachIndexed { index, height ->
                    val played = index <= (fraction * bars.lastIndex).toInt()
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height((6 + height * 16).dp)
                            .background(if (played) AvenVioletSoft else AvenLavenderMuted, RoundedCornerShape(999.dp))
                    )
                }
            }
            if (isPlaying) {
                TextButton(onClick = onSpeedCycle) {
                    Text("${speed}×", color = AvenVioletSoft, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        Slider(
            value = sliderValue,
            onValueChange = { sliderValue = it },
            onValueChangeFinished = { onSeek((sliderValue * safeDuration).toLong()) },
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = if (isPlaying) "${formatClock(positionMs)} / ${formatClock(safeDuration)}" else formatClock(safeDuration),
            color = TextMuted,
            style = MaterialTheme.typography.labelSmall
        )
    }
}

@Composable
private fun RecordingBar(
    seconds: Int,
    level: Float,
    onCancel: () -> Unit,
    onSend: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(AvenSurface)
            .border(1.dp, AvenBorder, RoundedCornerShape(28.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Box(
            modifier = Modifier.size(12.dp).clip(CircleShape).background(androidx.compose.ui.graphics.Color.Red)
        )
        Spacer(Modifier.width(10.dp))
        Text(formatClock(seconds * 1000L), color = AvenLavender, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.width(12.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            val bars = remember(level) { List(14) { i -> ((level.coerceAtLeast(0.12f)) * (0.5f + 0.5f * kotlin.math.sin(i * 1.7f + level * 20f))).coerceIn(0.08f, 1f) } }
            bars.forEach { h ->
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height((4 + h * 20).dp)
                        .background(AvenVioletSoft, RoundedCornerShape(999.dp))
                )
            }
        }
        TextButton(onClick = onCancel) { Text("Cancel", color = MaterialTheme.colorScheme.error) }
        TextButton(onClick = onSend) { Text("Send voice", color = AvenVioletSoft) }
    }
}

private fun formatClock(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "%d:%02d".format(minutes, seconds)
}

/**
 * Downscales picked photos (longest edge 1600px, JPEG q80) before upload.
 * Falls back to the raw bytes when decoding fails — never destroys the
 * original; worst case the server size limit rejects it with a retry.
 */
private fun compressImageBytes(context: android.content.Context, uri: Uri): ByteArray? {
    val raw = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(raw, 0, raw.size, bounds)
        val longest = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
        var sample = 1
        while (longest / (sample * 2) >= 1600) sample *= 2
        val decoded = BitmapFactory.decodeByteArray(
            raw, 0, raw.size,
            BitmapFactory.Options().apply { inSampleSize = sample }
        ) ?: return raw
        val scale = if (maxOf(decoded.width, decoded.height) > 1600) {
            1600f / maxOf(decoded.width, decoded.height)
        } else 1f
        val bitmap = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * scale).toInt().coerceAtLeast(1),
                (decoded.height * scale).toInt().coerceAtLeast(1),
                true
            )
        } else decoded
        val out = ByteArrayOutputStream()
        val ok = bitmap.compress(Bitmap.CompressFormat.JPEG, 80, out)
        if (bitmap !== decoded) bitmap.recycle()
        decoded.recycle()
        if (ok) out.toByteArray() else raw
    }.getOrDefault(raw)
}


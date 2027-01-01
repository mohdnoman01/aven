package com.aven.feature.home

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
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
import com.aven.core.model.CommunityPost
import com.aven.core.model.Room
import com.aven.core.model.Story
import kotlinx.coroutines.delay
import java.io.ByteArrayOutputStream

private val roomColors = listOf(AvenVioletSoft, MintAccent)

/**
 * Home: stories rail, recent discussions, active rooms, and one contextual
 * nudge. Every section renders only when it has real data — no fake content,
 * no static "caught up" filler (honest empty guidance instead).
 */
@Composable
fun HomeScreen(
    onOpenCommunity: () -> Unit,
    onOpenRoom: (String, String) -> Unit,
    onOpenChat: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenDiscussions: () -> Unit = {},
    onOpenCommunityPosts: (String, String) -> Unit = { _, _ -> },
    onOpenSettings: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel()
) {
    val state = viewModel.uiState
    val context = LocalContext.current
    var publishing by remember { mutableStateOf(false) }
    var viewerStoryId by remember { mutableStateOf<String?>(null) }

    fun compressToJpeg(uri: android.net.Uri): ByteArray? = runCatching {
        val input = context.contentResolver.openInputStream(uri) ?: return null
        val bmp = BitmapFactory.decodeStream(input) ?: return null
        val scaled = if (bmp.width > 1080 || bmp.height > 1080) {
            val ratio = minOf(1080f / bmp.width, 1080f / bmp.height)
            Bitmap.createScaledBitmap(
                bmp,
                (bmp.width * ratio).toInt().coerceAtLeast(1),
                (bmp.height * ratio).toInt().coerceAtLeast(1),
                true
            )
        } else bmp
        ByteArrayOutputStream().use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 80, out)
            out.toByteArray()
        }
    }.getOrNull()

    val storyPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val bytes = compressToJpeg(uri)
            if (bytes != null && bytes.isNotEmpty()) {
                publishing = true
                viewModel.publishStory(bytes) { publishing = false }
            }
        }
    }

    AvenGradientBackground {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "header") {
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
            }

            // Stories rail — only when there is anything to show (or always
            // shows the Add entry so posting is discoverable).
            item(key = "stories") {
                SectionTitle("STORIES")
                Spacer(Modifier.height(10.dp))
                StoryRail(
                    myStory = state.myStory,
                    friendStories = state.friendStories,
                    publishing = publishing,
                    onAdd = {
                        storyPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onOpen = { story -> viewerStoryId = story.id }
                )
            }

            if (state.recentPosts.isNotEmpty()) {
                item(key = "discussions") {
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SectionTitle("DISCUSSIONS")
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "See all",
                            color = MintAccent,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.clickable(onClick = onOpenDiscussions).padding(4.dp)
                        )
                    }
                }
                items(state.recentPosts.take(3), key = { "post-${it.id}" }) { post ->
                    DiscussionPreview(
                        post = post,
                        onOpen = { onOpenCommunityPosts(post.communityId, "") }
                    )
                }
            }

            item(key = "rooms-header") {
                Spacer(Modifier.height(14.dp))
                SectionTitle("TONIGHT")
                Spacer(Modifier.height(8.dp))
            }
            when {
                state.isLoading -> item(key = "rooms-loading") {
                    AvenStatePanel(title = "Opening rooms", message = "Finding the rooms you joined.")
                }
                state.error != null -> item(key = "rooms-error") {
                    AvenStatePanel(
                        title = "Could not load rooms",
                        message = state.error.orEmpty(),
                        primaryLabel = "Try again",
                        onPrimary = viewModel::loadRooms
                    )
                }
                state.rooms.isEmpty() -> item(key = "rooms-empty") {
                    AvenStatePanel(
                        title = "No joined rooms yet",
                        message = "Join a room from Community and it will show up here.",
                        primaryLabel = "Find rooms",
                        onPrimary = onOpenCommunity
                    )
                }
                else -> items(state.rooms.take(8), key = { "room-${it.id}" }) { room ->
                    RoomCard(
                        room = room,
                        color = roomColors[room.id.hashCode().mod(roomColors.size)],
                        onOpen = { onOpenRoom(room.id, room.displayTitle()) }
                    )
                }
            }

            item(key = "nudge") {
                Spacer(Modifier.height(8.dp))
                OneSmallThing(
                    hasRooms = state.rooms.isNotEmpty(),
                    hasPosts = state.recentPosts.isNotEmpty(),
                    hasStories = state.stories.isNotEmpty(),
                    onOpenChat = onOpenChat,
                    onOpenCommunity = onOpenCommunity,
                    onOpenDiscussions = onOpenDiscussions
                )
            }
        }
    }

    if (viewerStoryId != null) {
        val stories = state.stories
        val startIndex = stories.indexOfFirst { it.id == viewerStoryId }.coerceAtLeast(0)
        StoryViewer(
            stories = stories,
            startIndex = startIndex,
            onClose = { viewerStoryId = null },
            onMarkViewed = viewModel::markStoryViewed,
            onDeleteMine = { id -> viewModel.deleteStory(id) { viewerStoryId = null } }
        )
    }

    // New-version popup: shown once per version (Later snoozes that version).
    state.updateAvailable?.let { update ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissUpdate() },
            title = { Text("Update available") },
            text = {
                Text(
                    "AVEN v${update.tag} is ready with the latest fixes and improvements. " +
                        "Update now to stay secure and keep everything running smoothly."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.dismissUpdate()
                        onOpenSettings()
                    }
                ) {
                    Text("Update now", color = MintAccent)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissUpdate() }) {
                    Text("Later", color = MintAccent)
                }
            }
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MintAccent,
        letterSpacing = 1.2.sp
    )
}

@Composable
private fun StoryRail(
    myStory: Story?,
    friendStories: List<Story>,
    publishing: Boolean,
    onAdd: () -> Unit,
    onOpen: (Story) -> Unit
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        item(key = "add-story") {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier.size(64.dp).clip(CircleShape)
                        .background(Brush.linearGradient(listOf(AvenVioletSoft, AvenViolet)))
                        .clickable(onClick = onAdd),
                    contentAlignment = Alignment.Center
                ) {
                    if (publishing) {
                        CircularProgressIndicator(color = AvenLavender, modifier = Modifier.size(24.dp))
                    } else {
                        Text("+", color = AvenLavender, style = MaterialTheme.typography.headlineSmall)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (myStory == null) "Add story" else "Your story",
                    style = MaterialTheme.typography.bodySmall,
                    color = AvenLavenderMuted,
                    maxLines = 1
                )
            }
        }
        if (myStory != null) {
            item(key = "my-story-${myStory.id}") {
                StoryAvatar(story = myStory, onClick = { onOpen(myStory) })
            }
        }
        items(friendStories, key = { "story-${it.id}" }) { story ->
            StoryAvatar(story = story, onClick = { onOpen(story) })
        }
    }
}

@Composable
private fun StoryAvatar(story: Story, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier.size(64.dp).clip(CircleShape)
                .border(
                    width = 2.dp,
                    color = if (story.isViewed) AvenLavenderMuted.copy(alpha = 0.4f) else MintAccent,
                    shape = CircleShape
                )
                .padding(3.dp)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            AvenAvatar(
                name = story.authorLabel,
                avatarUrl = story.authorAvatarUrl,
                size = 54.dp
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = story.authorLabel,
            style = MaterialTheme.typography.bodySmall,
            color = AvenLavenderMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(64.dp)
        )
    }
}

@Composable
private fun DiscussionPreview(post: CommunityPost, onOpen: () -> Unit) {
    AvenGlassSurface(modifier = Modifier.fillMaxWidth(), onClick = onOpen) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = post.authorDisplayName?.takeIf { it.isNotBlank() }
                    ?: post.authorUsername?.takeIf { it.isNotBlank() }
                    ?: "Someone",
                style = MaterialTheme.typography.labelSmall,
                color = MintAccent,
                letterSpacing = 0.8.sp
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = post.title,
                style = MaterialTheme.typography.titleMedium,
                color = AvenLavender,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (post.body.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = post.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (post.commentCount > 0) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "${post.commentCount} comments",
                    style = MaterialTheme.typography.bodySmall,
                    color = AvenLavenderMuted
                )
            }
        }
    }
}

@Composable
private fun OneSmallThing(
    hasRooms: Boolean,
    hasPosts: Boolean,
    hasStories: Boolean,
    onOpenChat: () -> Unit,
    onOpenCommunity: () -> Unit,
    onOpenDiscussions: () -> Unit
) {
    val (message, cta, action) = when {
        hasPosts -> Triple(
            "A discussion you follow has something new. Take a look.",
            "Read discussions",
            onOpenDiscussions
        )
        hasStories -> Triple(
            "Someone you know shared a moment today.",
            "Open chats",
            onOpenChat
        )
        hasRooms -> Triple(
            "Reply to one person you already know. That is enough for today.",
            "Open chats",
            onOpenChat
        )
        else -> Triple(
            "Pick a room that feels like you, and say hello.",
            "Find rooms",
            onOpenCommunity
        )
    }
    AvenGlassSurface(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = "One small thing",
                style = MaterialTheme.typography.titleLarge,
                color = AvenLavender
            )
            Spacer(Modifier.height(6.dp))
            Text(text = message, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            Spacer(Modifier.height(16.dp))
            AvenButton(text = cta, onClick = action)
        }
    }
}

@Composable
private fun RoomCard(room: Room, color: Color, onOpen: () -> Unit) {
    val direct = room.isDirect
    AvenGlassSurface(modifier = Modifier.fillMaxWidth(), onClick = onOpen) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(46.dp)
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
                    text = if (direct) "DIRECT MESSAGE" else "JOINED",
                    style = MaterialTheme.typography.labelSmall,
                    color = MintAccent,
                    letterSpacing = 1.sp
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = room.displayTitle(),
                    style = MaterialTheme.typography.titleLarge,
                    color = AvenLavender,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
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

private fun Room.displayTitle(): String =
    name.ifBlank { if (isDirect) "Direct message" else "Room" }

/** Full-screen story viewer: 5s auto-advance, tap zones, own-story delete. */
@Composable
private fun StoryViewer(
    stories: List<Story>,
    startIndex: Int,
    onClose: () -> Unit,
    onMarkViewed: (String) -> Unit,
    onDeleteMine: (String) -> Unit
) {
    if (stories.isEmpty()) return
    var index by remember(startIndex) { mutableIntStateOf(startIndex.coerceIn(stories.indices)) }
    val story = stories.getOrNull(index) ?: return

    LaunchedEffect(story.id) {
        if (!story.isMine && !story.isViewed) onMarkViewed(story.id)
        delay(5000)
        if (index < stories.lastIndex) index++ else onClose()
    }

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onClose,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            if (story.mediaUrl != null) {
                AsyncImage(
                    model = story.mediaUrl,
                    contentDescription = "Story by ${story.authorLabel}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Could not load this story.", color = AvenLavender)
                }
            }
            // Progress segments
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                stories.forEachIndexed { i, _ ->
                    Box(
                        modifier = Modifier.weight(1f).height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(
                                when {
                                    i < index -> MintAccent
                                    i == index -> AvenLavender
                                    else -> Color.White.copy(alpha = 0.3f)
                                }
                            )
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 28.dp, start = 16.dp, end = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AvenAvatar(name = story.authorLabel, avatarUrl = story.authorAvatarUrl, size = 36.dp)
                Spacer(Modifier.width(10.dp))
                Text(story.authorLabel, color = AvenLavender, style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.weight(1f))
                if (story.isMine) {
                    Text(
                        text = "Delete",
                        color = AvenLavender,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.clickable { onDeleteMine(story.id) }.padding(8.dp)
                    )
                }
                Text(
                    text = "Close",
                    color = AvenLavender,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.clickable(onClick = onClose).padding(8.dp)
                )
            }
            // Tap zones: left = previous, right = next
            Row(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier.weight(1f).fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    // previous zone (click via parent row split below)
                }
                Box(modifier = Modifier.weight(1f).fillMaxSize()) {}
            }
            Box(
                modifier = Modifier.fillMaxWidth().height(240.dp).align(Alignment.BottomCenter)
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier.weight(1f).fillMaxSize()
                            .clickable { if (index > 0) index-- },
                        contentAlignment = Alignment.Center
                    ) { Text("‹", color = Color.White.copy(alpha = 0.6f), fontSize = 28.sp) }
                    Box(
                        modifier = Modifier.weight(1f).fillMaxSize()
                            .clickable { if (index < stories.lastIndex) index++ else onClose() },
                        contentAlignment = Alignment.Center
                    ) { Text("›", color = Color.White.copy(alpha = 0.6f), fontSize = 28.sp) }
                }
            }
        }
    }
}

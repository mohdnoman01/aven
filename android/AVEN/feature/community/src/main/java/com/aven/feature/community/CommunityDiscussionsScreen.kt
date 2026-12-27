package com.aven.feature.community

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.aven.core.designsystem.components.AvenAvatar
import com.aven.core.designsystem.components.AvenButton
import com.aven.core.designsystem.components.AvenGlassSurface
import com.aven.core.designsystem.components.AvenGradientBackground
import com.aven.core.designsystem.components.AvenScreenHeader
import com.aven.core.designsystem.components.AvenSectionHeader
import com.aven.core.designsystem.components.AvenStatePanel
import com.aven.core.designsystem.components.AvenTextField
import com.aven.core.designsystem.theme.AvenBorder
import com.aven.core.designsystem.theme.AvenLavender
import com.aven.core.designsystem.theme.AvenLavenderMuted
import com.aven.core.designsystem.theme.AvenSurface
import com.aven.core.designsystem.theme.AvenVioletSoft
import com.aven.core.designsystem.theme.MintAccent
import com.aven.core.designsystem.theme.TextMuted
import com.aven.core.designsystem.theme.TextSecondary
import com.aven.core.model.CommunityMemberInfo
import com.aven.core.model.CommunityPost
import com.aven.core.model.PostComment
import com.aven.core.model.PostType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CommunityDiscussionsListScreen(
    onBack: () -> Unit,
    onOpenCommunity: (String, String) -> Unit,
    viewModel: DiscussionsListViewModel = hiltViewModel()
) {
    val state = viewModel.uiState
    AvenGradientBackground {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 24.dp)
        ) {
            AvenScreenHeader(
                title = "Discussions",
                subtitle = "Persistent posts in your communities.",
                onBack = onBack
            )
            Spacer(Modifier.height(20.dp))
            when {
                state.loading -> AvenStatePanel(title = "Loading", message = "Finding your communities...")
                state.error != null -> AvenStatePanel(
                    title = "Could not load",
                    message = state.error.orEmpty(),
                    primaryLabel = "Try again",
                    onPrimary = viewModel::load
                )
                state.communities.isEmpty() -> AvenStatePanel(
                    title = "No communities yet",
                    message = "Join a community and its discussions will live here — posts stay put, unlike room chat.",
                    primaryLabel = "Got it",
                    onPrimary = onBack
                )
                else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(state.communities, key = { it.id }) { community ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(AvenSurface)
                                .border(1.dp, AvenBorder, RoundedCornerShape(16.dp))
                                .clickable { onOpenCommunity(community.id, community.name) }
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            Column {
                                Text(community.name, color = AvenLavender, style = MaterialTheme.typography.titleMedium)
                                if (community.description.isNotBlank()) {
                                    Text(
                                        community.description,
                                        color = TextMuted,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CommunityPostsScreen(
    communityId: String,
    communityName: String,
    onBack: () -> Unit,
    viewModel: CommunityDiscussionsViewModel = hiltViewModel()
) {
    val state = viewModel.uiState
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    LaunchedEffect(communityId) { viewModel.bind(communityId, communityName) }

    AvenGradientBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            AvenScreenHeader(
                title = state.communityName.ifBlank { "Community" },
                subtitle = "Discussions stay here. Rooms are for live chat.",
                onBack = { if (state.selectedPost != null) viewModel.closePost() else onBack() },
                action = {
                    if (state.isMember) {
                        TextButton(onClick = viewModel::openMembers) {
                            Text("Members", color = AvenLavenderMuted)
                        }
                    }
                }
            )
            if (state.error != null) {
                Text(
                    state.error.orEmpty(),
                    color = AvenVioletSoft,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 6.dp).clickable { viewModel.dismissError() }
                )
            }
            Spacer(Modifier.height(14.dp))

            val selected = state.selectedPost
            if (selected != null) {
                PostDetail(
                    post = selected,
                    state = state,
                    viewModel = viewModel,
                    modifier = Modifier.weight(1f)
                )
            } else {
                when {
                    state.loading -> AvenStatePanel(title = "Loading", message = "Getting discussions...")
                    state.error != null && state.posts.isEmpty() -> AvenStatePanel(
                        title = "Discussions are quiet",
                        message = state.error.orEmpty(),
                        primaryLabel = "Try again",
                        onPrimary = viewModel::loadAll
                    )
                    state.posts.isEmpty() -> {
                        // Empty community: intro + moderator prompts + CTA. No fake activity.
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Nothing here yet — and that's fine. The first real conversation starts it.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = TextSecondary
                            )
                            if (state.starters.isNotEmpty()) {
                                Spacer(Modifier.height(16.dp))
                                AvenSectionHeader(title = "START WITH ONE OF THESE")
                                Spacer(Modifier.height(10.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    state.starters.forEach { starter ->
                                        FilterChip(
                                            selected = false,
                                            onClick = { viewModel.openComposer(prefillTitle = starter.prompt) },
                                            label = { Text(starter.prompt, maxLines = 1) }
                                        )
                                    }
                                }
                            }
                            if (state.isModerator) {
                                Spacer(Modifier.height(18.dp))
                                AvenTextField(
                                    value = state.starterDraft,
                                    onValueChange = viewModel::onStarterDraftChange,
                                    label = "Discussion prompt for members",
                                    placeholder = "What are you building?"
                                )
                                Spacer(Modifier.height(8.dp))
                                AvenButton(
                                    text = "Add prompt",
                                    onClick = viewModel::addStarter,
                                    enabled = !state.busy && state.starterDraft.isNotBlank()
                                )
                            }
                        }
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(state.posts, key = { it.id }) { post ->
                                PostCard(
                                    post = post,
                                    isMine = post.authorId != null && post.authorId == state.myUserId,
                                    isModerator = state.isModerator,
                                    onOpen = { viewModel.openPost(post) }
                                )
                            }
                            if (state.hasMore) {
                                item {
                                    TextButton(
                                        onClick = viewModel::loadMore,
                                        enabled = !state.loadingMore,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(if (state.loadingMore) "Loading..." else "Load older posts", color = AvenVioletSoft)
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                if (state.isMember) {
                    AvenButton(text = "Start a discussion", onClick = { viewModel.openComposer() })
                } else if (!state.loading) {
                    AvenButton(
                        text = if (state.busy) "Joining..." else "Join to post here",
                        onClick = viewModel::joinCommunity,
                        enabled = !state.busy
                    )
                }
            }
        }
    }

    if (state.composerOpen) {
        ModalBottomSheet(
            onDismissRequest = viewModel::closeComposer,
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Text(
                    if (state.editingPostId != null) "Edit post" else "New post",
                    style = MaterialTheme.typography.titleMedium,
                    color = AvenLavender
                )
                Spacer(Modifier.height(14.dp))
                AvenTextField(
                    value = state.draftTitle,
                    onValueChange = viewModel::onDraftTitleChange,
                    label = "Title",
                    placeholder = "What's on your mind?"
                )
                Spacer(Modifier.height(10.dp))
                AvenTextField(
                    value = state.draftBody,
                    onValueChange = viewModel::onDraftBodyChange,
                    label = "Details (optional)",
                    placeholder = "Add context..."
                )
                Spacer(Modifier.height(10.dp))
                Text("Type", color = TextMuted, style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PostType.entries.forEach { type ->
                        FilterChip(
                            selected = state.draftType == type,
                            onClick = { viewModel.onDraftTypeChange(type) },
                            label = { Text(type.name.lowercase().replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }
                SpatialSpacer()
                AvenButton(
                    text = if (state.busy) "Posting..." else if (state.editingPostId != null) "Save changes" else "Post discussion",
                    onClick = viewModel::submitPost,
                    enabled = !state.busy && state.draftTitle.isNotBlank()
                )
                Spacer(Modifier.height(20.dp))
            }
        }
    }

    if (state.showMembers) {
        ModalBottomSheet(
            onDismissRequest = viewModel::closeMembers,
            sheetState = sheetState
        ) {
            MembersSheet(state = state, viewModel = viewModel)
        }
    }
}

@Composable
private fun SpatialSpacer() {
    Spacer(Modifier.height(16.dp))
}

@Composable
private fun PostCard(
    post: CommunityPost,
    isMine: Boolean,
    isModerator: Boolean,
    onOpen: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(AvenSurface)
            .border(1.dp, AvenBorder, RoundedCornerShape(16.dp))
            .clickable { onOpen() }
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (post.isPinned) {
                    Text("Pinned · ", color = MintAccent, style = MaterialTheme.typography.labelMedium)
                }
                Text(
                    post.postType.name.lowercase().replaceFirstChar { it.uppercase() },
                    color = AvenVioletSoft,
                    style = MaterialTheme.typography.labelMedium
                )
                Spacer(Modifier.weight(1f))
                Text(formatDay(post.createdAt), color = TextMuted, style = MaterialTheme.typography.labelSmall)
            }
            Spacer(Modifier.height(6.dp))
            Text(post.title, color = AvenLavender, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (post.body.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(post.body, color = TextSecondary, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                listOfNotNull(post.authorDisplayName?.takeIf { it.isNotBlank() } ?: post.authorUsername, if (isMine) "You" else null)
                    .joinToString(" · ")
                    .ifBlank { "Deleted user" },
                color = TextMuted,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun PostDetail(
    post: CommunityPost,
    state: CommunityDiscussionsUiState,
    viewModel: CommunityDiscussionsViewModel,
    modifier: Modifier = Modifier
) {
    val isMine = post.authorId != null && post.authorId == state.myUserId
    LazyColumn(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (post.isPinned) Text("Pinned · ", color = MintAccent, style = MaterialTheme.typography.labelMedium)
                    Text(post.postType.name, color = AvenVioletSoft, style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.weight(1f))
                    Text(formatDay(post.createdAt), color = TextMuted, style = MaterialTheme.typography.labelSmall)
                }
                Spacer(Modifier.height(6.dp))
                Text(post.title, color = AvenLavender, style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(6.dp))
                Text(
                    post.authorDisplayName?.takeIf { it.isNotBlank() } ?: post.authorUsername ?: "Deleted user",
                    color = TextMuted,
                    style = MaterialTheme.typography.bodySmall
                )
                if (post.body.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(post.body, color = TextSecondary, style = MaterialTheme.typography.bodyLarge)
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (state.isModerator) {
                        TextButton(onClick = { viewModel.togglePin(post) }) {
                            Text(if (post.isPinned) "Unpin" else "Pin", color = MintAccent)
                        }
                    }
                    if (isMine) {
                        TextButton(onClick = { viewModel.openEditor(post) }) { Text("Edit", color = AvenLavender) }
                        TextButton(onClick = { viewModel.deleteOwnPost(post) }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                    } else if (state.isModerator) {
                        TextButton(onClick = { viewModel.moderateDeletePost(post) }) { Text("Remove post", color = MaterialTheme.colorScheme.error) }
                    }
                    if (!isMine) {
                        TextButton(onClick = { viewModel.reportPost(post) }) { Text("Report", color = TextMuted) }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    if (state.commentsLoading) "Loading comments..." else "${state.comments.size} comments",
                    color = TextMuted,
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
        val repliesByParent = state.comments.filter { it.parentCommentId != null }.groupBy { it.parentCommentId }
        val topLevel = state.comments.filter { it.parentCommentId == null }
        topLevel.forEach { comment ->
            item(key = comment.id) {
                CommentRow(
                    comment = comment,
                    isMine = comment.authorId != null && comment.authorId == state.myUserId,
                    isModerator = state.isModerator,
                    indented = false,
                    onReply = { viewModel.startReply(comment) },
                    onDeleteOwn = { viewModel.deleteOwnComment(comment) },
                    onModerateDelete = { viewModel.moderateDeleteComment(comment) },
                    onReport = { viewModel.reportComment(comment) }
                )
            }
            repliesByParent[comment.id].orEmpty().forEach { reply ->
                item(key = reply.id) {
                    CommentRow(
                        comment = reply,
                        isMine = reply.authorId != null && reply.authorId == state.myUserId,
                        isModerator = state.isModerator,
                        indented = true,
                        onReply = { viewModel.startReply(reply) },
                        onDeleteOwn = { viewModel.deleteOwnComment(reply) },
                        onModerateDelete = { viewModel.moderateDeleteComment(reply) },
                        onReport = { viewModel.reportComment(reply) }
                    )
                }
            }
        }
        // Orphan replies (parent deleted/not loaded) still show, indented.
        val knownIds = state.comments.map { it.id }.toSet()
        state.comments.filter { it.parentCommentId != null && it.parentCommentId !in knownIds }.forEach { reply ->
            item(key = "orphan-${reply.id}") {
                CommentRow(
                    comment = reply,
                    isMine = reply.authorId != null && reply.authorId == state.myUserId,
                    isModerator = state.isModerator,
                    indented = true,
                    onReply = { viewModel.startReply(reply) },
                    onDeleteOwn = { viewModel.deleteOwnComment(reply) },
                    onModerateDelete = { viewModel.moderateDeleteComment(reply) },
                    onReport = { viewModel.reportComment(reply) }
                )
            }
        }
        item {
            Column {
                if (state.replyParentId != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Replying to a comment", color = AvenVioletSoft, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                        TextButton(onClick = viewModel::cancelReply) { Text("Cancel reply", color = TextMuted) }
                    }
                }
                if (state.isMember) {
                    AvenTextField(
                        value = state.commentDraft,
                        onValueChange = viewModel::onCommentDraftChange,
                        label = "Comment",
                        placeholder = "Add to the discussion..."
                    )
                    Spacer(Modifier.height(8.dp))
                    AvenButton(
                        text = if (state.busy) "Sending..." else "Comment",
                        onClick = viewModel::submitComment,
                        enabled = !state.busy && state.commentDraft.isNotBlank()
                    )
                } else {
                    Text("Join this community to comment.", color = TextMuted, style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun CommentRow(
    comment: PostComment,
    isMine: Boolean,
    isModerator: Boolean,
    indented: Boolean,
    onReply: () -> Unit,
    onDeleteOwn: () -> Unit,
    onModerateDelete: () -> Unit,
    onReport: () -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth().padding(start = if (indented) 24.dp else 0.dp)) {
        AvenAvatar(name = comment.authorLabel, size = 32.dp, avatarUrl = null)
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(comment.authorLabel, color = AvenLavender, style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.width(8.dp))
                Text(formatDay(comment.createdAt), color = TextMuted, style = MaterialTheme.typography.labelSmall)
            }
            Spacer(Modifier.height(2.dp))
            Text(comment.body, color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                TextButton(onClick = onReply) { Text("Reply", color = AvenVioletSoft) }
                if (isMine) {
                    TextButton(onClick = onDeleteOwn) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                } else if (isModerator) {
                    TextButton(onClick = onModerateDelete) { Text("Remove", color = MaterialTheme.colorScheme.error) }
                }
                if (!isMine) {
                    TextButton(onClick = onReport) { Text("Report", color = TextMuted) }
                }
            }
        }
    }
}

@Composable
private fun MembersSheet(
    state: CommunityDiscussionsUiState,
    viewModel: CommunityDiscussionsViewModel
) {
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 8.dp)) {
        Text("Members", style = MaterialTheme.typography.titleMedium, color = AvenLavender)
        Spacer(Modifier.height(12.dp))
        if (state.members.isEmpty()) {
            Text("No members loaded.", color = TextMuted, style = MaterialTheme.typography.bodyMedium)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(state.members, key = { it.userId }) { member ->
                    MemberRow(member = member, state = state, viewModel = viewModel)
                }
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun MemberRow(
    member: CommunityMemberInfo,
    state: CommunityDiscussionsUiState,
    viewModel: CommunityDiscussionsViewModel
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
    ) {
        AvenAvatar(name = member.label, size = 40.dp, avatarUrl = member.avatarUrl)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(member.label, style = MaterialTheme.typography.bodyLarge, color = AvenLavender)
            Text(
                listOf(member.role.lowercase(), member.status.lowercase())
                    .joinToString(" · ")
                    .replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
        }
        val canModerate = state.isModerator && member.userId != state.myUserId && member.role != "OWNER"
        if (canModerate) {
            TextButton(onClick = { viewModel.banMember(member) }) {
                Text(if (member.status == "BANNED") "Unban" else "Ban", color = AvenVioletSoft)
            }
            TextButton(onClick = { viewModel.removeMember(member) }) {
                Text("Remove", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

private fun formatDay(epochMs: Long): String {
    if (epochMs <= 0L) return ""
    return SimpleDateFormat("MMM d", Locale.US).format(Date(epochMs))
}

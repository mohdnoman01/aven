package com.aven.feature.community

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aven.core.common.result.Resource
import com.aven.core.domain.repository.AuthRepository
import com.aven.core.domain.repository.CommunityDiscussionRepository
import com.aven.core.domain.repository.CommunityRepository
import com.aven.core.domain.repository.SafetyRepository
import com.aven.core.model.Community
import com.aven.core.model.CommunityMemberInfo
import com.aven.core.model.CommunityPost
import com.aven.core.model.DiscussionStarter
import com.aven.core.model.PostComment
import com.aven.core.model.PostType
import com.aven.core.model.ReportReason
import com.aven.core.model.ReportTargetType
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

data class DiscussionsListUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val communities: List<Community> = emptyList()
)

@HiltViewModel
class DiscussionsListViewModel @Inject constructor(
    private val discussionRepository: CommunityDiscussionRepository
) : ViewModel() {

    var uiState by mutableStateOf(DiscussionsListUiState())
        private set

    init { load() }

    fun load() {
        viewModelScope.launch {
            uiState = uiState.copy(loading = true, error = null)
            uiState = when (val result = discussionRepository.getJoinedCommunities()) {
                is Resource.Success -> DiscussionsListUiState(loading = false, communities = result.data)
                is Resource.Error -> DiscussionsListUiState(loading = false, error = result.error.message)
                Resource.Loading -> uiState
            }
        }
    }
}

data class CommunityDiscussionsUiState(
    val communityId: String = "",
    val communityName: String = "",
    val loading: Boolean = true,
    val error: String? = null,
    val posts: List<CommunityPost> = emptyList(),
    val starters: List<DiscussionStarter> = emptyList(),
    val members: List<CommunityMemberInfo> = emptyList(),
    val myUserId: String? = null,
    val selectedPost: CommunityPost? = null,
    val comments: List<PostComment> = emptyList(),
    val commentsLoading: Boolean = false,
    val commentDraft: String = "",
    val replyParentId: String? = null,
    val composerOpen: Boolean = false,
    val editingPostId: String? = null,
    val draftTitle: String = "",
    val draftBody: String = "",
    val draftType: PostType = PostType.DISCUSSION,
    val starterDraft: String = "",
    val showMembers: Boolean = false,
    val busy: Boolean = false,
    val loadingMore: Boolean = false,
    val hasMore: Boolean = true
) {
    val myMember: CommunityMemberInfo? get() = members.firstOrNull { it.userId == myUserId }
    val isMember: Boolean get() = myMember?.status == "ACTIVE"
    val isModerator: Boolean get() = myMember?.isModerator == true
}

@HiltViewModel
class CommunityDiscussionsViewModel @Inject constructor(
    private val discussionRepository: CommunityDiscussionRepository,
    private val communityRepository: CommunityRepository,
    private val safetyRepository: SafetyRepository,
    private val authRepository: AuthRepository
) : ViewModel() {

    var uiState by mutableStateOf(CommunityDiscussionsUiState())
        private set

    private var boundCommunityId: String? = null

    fun bind(communityId: String, communityName: String) {
        if (boundCommunityId == communityId) return
        boundCommunityId = communityId
        uiState = CommunityDiscussionsUiState(communityId = communityId, communityName = communityName)
        viewModelScope.launch {
            val user = runCatching { authRepository.getCurrentUser().firstOrNull() }.getOrNull()
            if (user?.id != null) {
                uiState = uiState.copy(myUserId = user.id)
            }
            loadAll()
        }
    }

    fun loadAll() {
        val communityId = uiState.communityId
        if (communityId.isBlank()) return
        viewModelScope.launch {
            uiState = uiState.copy(loading = true, error = null)
            val postsResult = discussionRepository.getPosts(communityId)
            val startersResult = discussionRepository.getStarters(communityId)
            val membersResult = discussionRepository.getMembers(communityId)
            val posts = (postsResult as? Resource.Success)?.data.orEmpty()
            uiState = uiState.copy(
                loading = false,
                error = (postsResult as? Resource.Error)?.error?.message
                    ?: (startersResult as? Resource.Error)?.error?.message,
                posts = posts,
                hasMore = posts.size >= PAGE_SIZE,
                starters = (startersResult as? Resource.Success)?.data.orEmpty(),
                members = (membersResult as? Resource.Success)?.data.orEmpty())
            uiState.selectedPost?.let { selected ->
                // Null when the selected post was deleted/moderated away.
                uiState = uiState.copy(selectedPost = posts.firstOrNull { it.id == selected.id })
            }
        }
    }

    fun loadMore() {
        val state = uiState
        if (state.loadingMore || !state.hasMore || state.posts.isEmpty()) return
        val oldestIso = Instant.ofEpochMilli(state.posts.minOf { it.createdAt }).toString()
        viewModelScope.launch {
            uiState = state.copy(loadingMore = true)
            when (val result = discussionRepository.getPosts(state.communityId, oldestIso, PAGE_SIZE)) {
                is Resource.Success -> {
                    val merged = (state.posts + result.data).distinctBy { it.id }
                    uiState = uiState.copy(
                        posts = merged,
                        loadingMore = false,
                        hasMore = result.data.size >= PAGE_SIZE
                    )
                }
                is Resource.Error -> uiState = uiState.copy(loadingMore = false, error = result.error.message)
                Resource.Loading -> uiState = uiState.copy(loadingMore = false)
            }
        }
    }

    fun joinCommunity() {
        viewModelScope.launch {
            uiState = uiState.copy(busy = true)
            when (val result = communityRepository.joinCommunity(uiState.communityId)) {
                is Resource.Success -> {
                    uiState = uiState.copy(busy = false)
                    loadAll()
                }
                is Resource.Error -> uiState = uiState.copy(busy = false, error = result.error.message)
                Resource.Loading -> uiState = uiState.copy(busy = false)
            }
        }
    }

    // -- Composer -------------------------------------------------------------
    fun openComposer(prefillTitle: String? = null) {
        uiState = uiState.copy(
            composerOpen = true,
            editingPostId = null,
            draftTitle = prefillTitle.orEmpty(),
            draftBody = "",
            draftType = PostType.DISCUSSION
        )
    }

    fun openEditor(post: CommunityPost) {
        uiState = uiState.copy(
            composerOpen = true,
            editingPostId = post.id,
            draftTitle = post.title,
            draftBody = post.body,
            draftType = post.postType
        )
    }

    fun closeComposer() {
        uiState = uiState.copy(composerOpen = false, editingPostId = null)
    }

    fun onDraftTitleChange(value: String) { uiState = uiState.copy(draftTitle = value) }
    fun onDraftBodyChange(value: String) { uiState = uiState.copy(draftBody = value) }
    fun onDraftTypeChange(value: PostType) { uiState = uiState.copy(draftType = value) }

    fun submitPost() {
        val state = uiState
        if (state.busy || state.draftTitle.isBlank()) return
        viewModelScope.launch {
            uiState = state.copy(busy = true, error = null)
            val result = if (state.editingPostId != null) {
                discussionRepository.editPost(state.editingPostId, state.draftTitle, state.draftBody, state.draftType)
            } else {
                discussionRepository.createPost(state.communityId, state.draftTitle, state.draftBody, state.draftType)
            }
            uiState = when (result) {
                is Resource.Success -> uiState.copy(busy = false, composerOpen = false, editingPostId = null)
                is Resource.Error -> uiState.copy(busy = false, error = result.error.message)
                Resource.Loading -> uiState.copy(busy = false)
            }
            if (result is Resource.Success) loadAll()
        }
    }

    fun deleteOwnPost(post: CommunityPost) {
        runAction { discussionRepository.deletePost(post.id) }
    }

    fun togglePin(post: CommunityPost) {
        runAction { discussionRepository.setPostPinned(post.id, !post.isPinned) }
    }

    fun moderateDeletePost(post: CommunityPost) {
        runAction { discussionRepository.moderateDeletePost(post.id) }
    }

    fun reportPost(post: CommunityPost) {
        viewModelScope.launch {
            val result = safetyRepository.reportContent(ReportTargetType.POST, post.id, ReportReason.OTHER)
            if (result is Resource.Error) uiState = uiState.copy(error = result.error.message)
        }
    }

    // -- Detail / comments ----------------------------------------------------
    fun openPost(post: CommunityPost) {
        uiState = uiState.copy(selectedPost = post, comments = emptyList(), commentDraft = "", replyParentId = null, commentsLoading = true)
        viewModelScope.launch {
            when (val result = discussionRepository.getComments(post.id)) {
                is Resource.Success -> uiState = uiState.copy(comments = result.data, commentsLoading = false)
                is Resource.Error -> uiState = uiState.copy(commentsLoading = false, error = result.error.message)
                Resource.Loading -> Unit
            }
        }
    }

    fun closePost() {
        uiState = uiState.copy(selectedPost = null, comments = emptyList(), commentDraft = "", replyParentId = null)
    }

    fun onCommentDraftChange(value: String) { uiState = uiState.copy(commentDraft = value) }

    fun startReply(comment: PostComment) {
        uiState = uiState.copy(replyParentId = comment.id)
    }

    fun cancelReply() { uiState = uiState.copy(replyParentId = null) }

    fun submitComment() {
        val state = uiState
        val post = state.selectedPost ?: return
        if (state.busy || state.commentDraft.isBlank()) return
        viewModelScope.launch {
            uiState = state.copy(busy = true, error = null)
            when (val result = discussionRepository.addComment(post.id, state.commentDraft, state.replyParentId)) {
                is Resource.Success -> {
                    uiState = uiState.copy(
                        busy = false,
                        commentDraft = "",
                        replyParentId = null,
                        comments = uiState.comments + result.data
                    )
                }
                is Resource.Error -> uiState = uiState.copy(busy = false, error = result.error.message)
                Resource.Loading -> uiState = uiState.copy(busy = false)
            }
        }
    }

    fun deleteOwnComment(comment: PostComment) {
        runAction(refreshComments = true) { discussionRepository.deleteComment(comment.id) }
    }

    fun moderateDeleteComment(comment: PostComment) {
        runAction(refreshComments = true) { discussionRepository.moderateDeleteComment(comment.id) }
    }

    fun reportComment(comment: PostComment) {
        viewModelScope.launch {
            val result = safetyRepository.reportContent(ReportTargetType.COMMENT, comment.id, ReportReason.OTHER)
            if (result is Resource.Error) uiState = uiState.copy(error = result.error.message)
        }
    }

    // -- Starters & members -----------------------------------------------------
    fun onStarterDraftChange(value: String) { uiState = uiState.copy(starterDraft = value) }

    fun addStarter() {
        val state = uiState
        if (state.busy || state.starterDraft.isBlank()) return
        viewModelScope.launch {
            uiState = state.copy(busy = true)
            when (val result = discussionRepository.addStarter(state.communityId, state.starterDraft)) {
                is Resource.Success -> uiState = uiState.copy(
                    busy = false,
                    starterDraft = "",
                    starters = uiState.starters + result.data
                )
                is Resource.Error -> uiState = uiState.copy(busy = false, error = result.error.message)
                Resource.Loading -> uiState = uiState.copy(busy = false)
            }
        }
    }

    fun openMembers() { uiState = uiState.copy(showMembers = true) }
    fun closeMembers() { uiState = uiState.copy(showMembers = false) }

    fun removeMember(member: CommunityMemberInfo) {
        runAction { discussionRepository.removeMember(uiState.communityId, member.userId) }
    }

    fun banMember(member: CommunityMemberInfo) {
        val next = if (member.status == "BANNED") "ACTIVE" else "BANNED"
        runAction { discussionRepository.setMemberStatus(uiState.communityId, member.userId, next) }
    }

    fun dismissError() { uiState = uiState.copy(error = null) }

    private fun runAction(refreshComments: Boolean = false, block: suspend () -> Resource<Unit>) {
        viewModelScope.launch {
            uiState = uiState.copy(busy = true, error = null)
            when (val result = block()) {
                is Resource.Success -> {
                    uiState = uiState.copy(busy = false)
                    if (uiState.selectedPost != null && refreshComments) {
                        openPost(uiState.selectedPost!!)
                    }
                    loadAll()
                }
                is Resource.Error -> uiState = uiState.copy(busy = false, error = result.error.message)
                Resource.Loading -> uiState = uiState.copy(busy = false)
            }
        }
    }

    companion object {
        const val PAGE_SIZE = 30
    }
}

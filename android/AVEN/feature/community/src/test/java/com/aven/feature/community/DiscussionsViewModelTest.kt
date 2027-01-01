package com.aven.feature.community

import com.aven.core.common.result.Resource
import com.aven.core.domain.model.AuthState
import com.aven.core.domain.repository.AuthRepository
import com.aven.core.domain.repository.CommunityDiscussionRepository
import com.aven.core.domain.repository.CommunityRepository
import com.aven.core.domain.repository.SafetyRepository
import com.aven.core.model.BlockedUser
import com.aven.core.model.Community
import com.aven.core.model.CommunityMemberInfo
import com.aven.core.model.CommunityPost
import com.aven.core.model.DiscussionStarter
import com.aven.core.model.PostComment
import com.aven.core.model.PostType
import com.aven.core.model.ReportReason
import com.aven.core.model.ReportTargetType
import com.aven.core.model.User
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DiscussionsViewModelTest {

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FakeDiscussions(
        var posts: List<CommunityPost> = emptyList(),
        var members: List<CommunityMemberInfo> = emptyList()
    ) : CommunityDiscussionRepository {
        var createdPosts = mutableListOf<Triple<String, String, PostType>>()
        var addedComments = mutableListOf<Pair<String, String?>>()
        var commentsResult: List<PostComment> = emptyList()
        var pins = mutableListOf<Pair<String, Boolean>>()

        override suspend fun getJoinedCommunities(): Resource<List<Community>> = Resource.Success(emptyList())
        override suspend fun getPosts(communityId: String, beforeIso: String?, limit: Int): Resource<List<CommunityPost>> =
            Resource.Success(posts)
        override suspend fun createPost(communityId: String, title: String, body: String, postType: PostType): Resource<CommunityPost> {
            createdPosts += Triple(communityId, title, postType)
            val post = CommunityPost(id = "p-new", communityId = communityId, title = title, body = body, postType = postType)
            posts = listOf(post) + posts
            return Resource.Success(post)
        }
        override suspend fun editPost(postId: String, title: String, body: String, postType: PostType): Resource<CommunityPost> =
            Resource.Success(CommunityPost(id = postId, communityId = "c1", title = title, body = body, postType = postType))
        override suspend fun deletePost(postId: String): Resource<Unit> = Resource.Success(Unit)
        override suspend fun setPostPinned(postId: String, pinned: Boolean): Resource<Unit> {
            pins += postId to pinned
            return Resource.Success(Unit)
        }
        override suspend fun moderateDeletePost(postId: String): Resource<Unit> = Resource.Success(Unit)
        override suspend fun getComments(postId: String, limit: Int): Resource<List<PostComment>> =
            Resource.Success(commentsResult)
        override suspend fun addComment(postId: String, body: String, parentCommentId: String?): Resource<PostComment> {
            addedComments += postId to parentCommentId
            return Resource.Success(PostComment(id = "cm-new", postId = postId, authorId = "u1", body = body))
        }
        override suspend fun deleteComment(commentId: String): Resource<Unit> = Resource.Success(Unit)
        override suspend fun moderateDeleteComment(commentId: String): Resource<Unit> = Resource.Success(Unit)
        override suspend fun getStarters(communityId: String): Resource<List<DiscussionStarter>> =
            Resource.Success(listOf(DiscussionStarter(id = "s1", communityId = communityId, prompt = "What are you building?")))
        override suspend fun addStarter(communityId: String, prompt: String): Resource<DiscussionStarter> =
            Resource.Success(DiscussionStarter(id = "s2", communityId = communityId, prompt = prompt))
        override suspend fun getMembers(communityId: String): Resource<List<CommunityMemberInfo>> =
            Resource.Success(members)
        override suspend fun removeMember(communityId: String, userId: String): Resource<Unit> = Resource.Success(Unit)
        override suspend fun setMemberStatus(communityId: String, userId: String, status: String): Resource<Unit> =
            Resource.Success(Unit)
    }

    private class FakeCommunities : CommunityRepository {
        override fun getCommunities(): Flow<Resource<List<Community>>> = flowOf(Resource.Success(emptyList()))
        override suspend fun joinCommunity(communityId: String): Resource<Unit> = Resource.Success(Unit)
        override suspend fun leaveCommunity(communityId: String): Resource<Unit> = Resource.Success(Unit)
        override suspend fun createCommunity(community: Community): Resource<Community> = Resource.Success(community)
    }

    private class FakeSafety : SafetyRepository {
        override suspend fun blockUser(userId: String): Resource<Unit> = Resource.Success(Unit)
        override suspend fun unblockUser(userId: String): Resource<Unit> = Resource.Success(Unit)
        override suspend fun getBlockedUsers(): Resource<List<BlockedUser>> = Resource.Success(emptyList())
        override suspend fun reportContent(targetType: ReportTargetType, targetId: String, reason: ReportReason, details: String?): Resource<Unit> =
            Resource.Success(Unit)
        override suspend fun isBlockedBetween(a: String, b: String): Resource<Boolean> = Resource.Success(false)
    }

    private class FakeAuth(private val user: User?) : AuthRepository {
        override val authState: Flow<AuthState> = flowOf(AuthState.Unauthenticated)
        override suspend fun login(email: String, pass: String): Resource<User> = Resource.Success(user!!)
        override suspend fun signUp(email: String, pass: String, username: String): Resource<User> = Resource.Success(user!!)
        override suspend fun verifyEmailOtp(email: String, code: String): Resource<User> = Resource.Success(user!!)
        override suspend fun resendVerificationEmail(email: String): Resource<Unit> = Resource.Success(Unit)
        override suspend fun requestPasswordReset(email: String): Resource<Unit> = Resource.Success(Unit)
        override suspend fun resetPassword(email: String, code: String, newPassword: String): Resource<Unit> = Resource.Success(Unit)
        override suspend fun signUpWithPhone(phone: String, pass: String, username: String): Resource<Unit> = Resource.Success(Unit)
        override suspend fun verifyPhoneOtp(phone: String, code: String): Resource<User> = Resource.Success(user!!)
        override suspend fun resendPhoneOtp(phone: String): Resource<Unit> = Resource.Success(Unit)
        override suspend fun requestPhonePasswordReset(phone: String): Resource<Unit> = Resource.Success(Unit)
        override suspend fun resetPhonePassword(phone: String, code: String, newPassword: String): Resource<Unit> = Resource.Success(Unit)
        override suspend fun logout(): Resource<Unit> = Resource.Success(Unit)
        override suspend fun deleteAccount(): Resource<Unit> = Resource.Success(Unit)
        override suspend fun retrySessionRestore(): Resource<Unit> = Resource.Success(Unit)
        override fun getCurrentUser(): Flow<User?> = flowOf(user)
    }

    private fun post(id: String) = CommunityPost(
        id = id,
        communityId = "c1",
        authorId = "u2",
        authorUsername = "bob",
        title = "Post $id",
        createdAt = 1_000L
    )

    private fun vm(repo: FakeDiscussions) = CommunityDiscussionsViewModel(
        discussionRepository = repo,
        communityRepository = FakeCommunities(),
        safetyRepository = FakeSafety(),
        authRepository = FakeAuth(User(id = "u1", email = "a@b.c", username = "alice"))
    )

    @Test
    fun `bind loads posts starters and membership`() {
        val repo = FakeDiscussions(
            posts = listOf(post("p1"), post("p2")),
            members = listOf(CommunityMemberInfo(userId = "u1", username = "alice", role = "MODERATOR", status = "ACTIVE"))
        )
        val vm = vm(repo)
        vm.bind("c1", "Community One")

        assertEquals(2, vm.uiState.posts.size)
        assertEquals(1, vm.uiState.starters.size)
        assertTrue(vm.uiState.isMember)
        assertTrue(vm.uiState.isModerator)
    }

    @Test
    fun `submit post delegates and closes composer`() {
        val repo = FakeDiscussions()
        val vm = vm(repo)
        vm.bind("c1", "Community One")
        vm.openComposer()
        vm.onDraftTitleChange("Hello community")
        vm.onDraftBodyChange("body")
        vm.submitPost()

        assertEquals(listOf(Triple("c1", "Hello community", PostType.DISCUSSION)), repo.createdPosts)
        assertTrue(!vm.uiState.composerOpen)
        assertTrue(vm.uiState.posts.any { it.id == "p-new" })
    }

    @Test
    fun `open post loads comments and submit appends`() {
        val repo = FakeDiscussions(posts = listOf(post("p1")))
        repo.commentsResult = listOf(PostComment(id = "cm1", postId = "p1", authorId = "u2", body = "first"))
        val vm = vm(repo)
        vm.bind("c1", "Community One")
        vm.openPost(post("p1"))
        assertEquals(1, vm.uiState.comments.size)

        vm.onCommentDraftChange("second")
        vm.submitComment()

        assertEquals(listOf("p1" to null), repo.addedComments)
        assertEquals(2, vm.uiState.comments.size)
        assertEquals("", vm.uiState.commentDraft)
    }

    @Test
    fun `toggle pin delegates flipped value`() {
        val repo = FakeDiscussions(posts = listOf(post("p1")))
        val vm = vm(repo)
        vm.bind("c1", "Community One")
        vm.togglePin(post("p1"))

        assertEquals(listOf("p1" to true), repo.pins)
    }
}

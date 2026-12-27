package com.aven.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aven.core.common.result.Resource
import com.aven.core.designsystem.components.AvenGlassSurface
import com.aven.core.designsystem.components.AvenGradientBackground
import com.aven.core.designsystem.components.AvenInfoRow
import com.aven.core.designsystem.components.AvenScreenHeader
import com.aven.core.designsystem.components.AvenSectionHeader
import com.aven.core.designsystem.components.AvenStatePanel
import com.aven.core.designsystem.theme.TextSecondary
import com.aven.core.domain.repository.CommunityDiscussionRepository
import com.aven.core.domain.repository.ConversationRepository
import com.aven.core.domain.repository.FriendRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class InsightsUiState(
    val loading: Boolean = true,
    val friends: Int = 0,
    val directChats: Int = 0,
    val rooms: Int = 0,
    val communities: Int = 0
)

@HiltViewModel
class InsightsViewModel @Inject constructor(
    private val friendRepository: FriendRepository,
    private val conversationRepository: ConversationRepository,
    private val discussionRepository: CommunityDiscussionRepository
) : ViewModel() {

    var uiState by mutableStateOf(InsightsUiState())
        private set

    init { load() }

    fun load() {
        viewModelScope.launch {
            val friends = runCatching {
                (friendRepository.getFriends().first { it !is Resource.Loading } as? Resource.Success)?.data?.size
            }.getOrNull() ?: 0
            val conversations = (conversationRepository.getConversations(null, 100) as? Resource.Success)?.data.orEmpty()
            val communities = (discussionRepository.getJoinedCommunities() as? Resource.Success)?.data?.size ?: 0
            uiState = InsightsUiState(
                loading = false,
                friends = friends,
                directChats = conversations.count { it.kind == "DM" },
                rooms = conversations.count { it.kind == "ROOM" },
                communities = communities
            )
        }
    }
}

@Composable
fun InsightsScreen(
    onBack: () -> Unit,
    viewModel: InsightsViewModel = hiltViewModel()
) {
    val state = viewModel.uiState
    AvenGradientBackground {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 24.dp)
        ) {
            AvenScreenHeader(title = "Your activity", subtitle = "Connected time, not screen time.", onBack = onBack)
            Spacer(Modifier.height(20.dp))
            if (state.loading) {
                AvenStatePanel(title = "Loading", message = "Gathering your connections...")
            } else {
                Text(
                    "A small picture of where your conversations live. No scores, no streaks — just the shape of your circles.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(Modifier.height(16.dp))
                AvenSectionHeader(title = "PEOPLE & SPACES")
                Spacer(Modifier.height(10.dp))
                AvenGlassSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                        AvenInfoRow(label = "Friends", value = state.friends.toString())
                        AvenInfoRow(label = "Direct chats", value = state.directChats.toString())
                        AvenInfoRow(label = "Rooms joined", value = state.rooms.toString())
                        AvenInfoRow(label = "Communities", value = state.communities.toString())
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    "Every number here is a person or a place you chose. Spend less time scrolling, more time connecting.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        }
    }
}

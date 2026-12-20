package com.aven.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.aven.core.designsystem.components.AvenAvatar
import com.aven.core.designsystem.components.AvenGlassSurface
import com.aven.core.designsystem.components.AvenStatePanel
import com.aven.core.designsystem.theme.AvenLavenderMuted
import com.aven.core.designsystem.theme.MintAccent
import com.aven.core.designsystem.theme.TextSecondary

@Composable
fun BlockedUsersSection(
    viewModel: BlockedUsersViewModel = hiltViewModel()
) {
    val state = viewModel.uiState

    LaunchedEffect(Unit) { viewModel.load() }

    when {
        state.isLoading -> Text(
            text = "Loading blocked users...",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )
        state.error != null -> AvenStatePanel(
            title = "Could not load blocked users",
            message = state.error ?: "Try again.",
            primaryLabel = "Try again",
            onPrimary = viewModel::load
        )
        state.users.isEmpty() -> AvenStatePanel(
            title = "No blocked users",
            message = "When you block someone, they will appear here."
        )
        else -> Column {
            state.users.forEach { user ->
                AvenGlassSurface(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AvenAvatar(name = user.username, size = 40.dp, avatarUrl = user.avatarUrl)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(user.displayName, style = MaterialTheme.typography.bodyLarge)
                            Text("@${user.username}", style = MaterialTheme.typography.bodySmall, color = AvenLavenderMuted)
                        }
                        TextButton(
                            onClick = { viewModel.unblock(user.id) },
                            enabled = !state.actionInFlight
                        ) {
                            Text("Unblock", color = MintAccent)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

package com.aven.feature.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.aven.core.designsystem.components.AvenAvatar
import com.aven.core.designsystem.components.AvenButton
import com.aven.core.designsystem.components.AvenGlassSurface
import com.aven.core.designsystem.components.AvenGradientBackground
import com.aven.core.designsystem.components.AvenIconButton
import com.aven.core.designsystem.components.AvenScreenHeader
import com.aven.core.designsystem.components.AvenStatePanel
import com.aven.core.designsystem.icons.AvenIcons
import com.aven.core.designsystem.theme.AvenLavender
import com.aven.core.designsystem.theme.AvenLavenderMuted
import com.aven.core.designsystem.theme.MintAccent
import com.aven.core.designsystem.theme.TextSecondary
import com.aven.core.model.User

@Composable
fun ProfileScreen(
    user: User?,
    onOpenSettings: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val state = viewModel.uiState
    val account = state.user ?: user
    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let(viewModel::onAvatarPicked)
    }

    AvenGradientBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp)
        ) {
            AvenScreenHeader(
                title = "Profile",
                subtitle = "Your space, your rules.",
                action = {
                    AvenIconButton(
                        icon = AvenIcons.Settings,
                        contentDescription = "Settings",
                        onClick = onOpenSettings,
                        tint = AvenLavender
                    )
                }
            )

            if (state.isLoading && account == null) {
                Spacer(Modifier.height(24.dp))
                AvenStatePanel(title = "Loading profile", message = "Getting your space ready.")
                return@Column
            }

            if (account == null) {
                Spacer(Modifier.height(24.dp))
                AvenStatePanel(
                    eyebrow = "Nothing here yet",
                    title = "Make this space yours.",
                    message = state.error ?: "Your profile will show up here when you sign in.",
                    primaryLabel = if (state.error != null) "Try again" else null,
                    onPrimary = { viewModel.load() }
                )
                return@Column
            }

            Spacer(Modifier.height(32.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AvenAvatar(name = account.username, size = 76.dp, avatarUrl = account.avatarUrl)
                Spacer(Modifier.width(18.dp))
                Column {
                    Text(
                        text = account.username,
                        style = MaterialTheme.typography.headlineMedium,
                        color = AvenLavender
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "@${account.username}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AvenLavenderMuted
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "AVEN MEMBER",
                        style = MaterialTheme.typography.labelSmall,
                        color = MintAccent,
                        letterSpacing = 1.sp
                    )
                }
            }

            if (com.aven.core.common.BuildConfig.FOLLOWS_ENABLED) {
                Spacer(Modifier.height(20.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard(label = "Followers", value = state.followersCount, modifier = Modifier.weight(1f))
                    StatCard(label = "Following", value = state.followingCount, modifier = Modifier.weight(1f))
                }
            }

            Spacer(Modifier.height(20.dp))
            Text(
                text = account.bio?.takeIf { it.isNotBlank() } ?: "No bio yet.",
                style = MaterialTheme.typography.bodyLarge,
                color = TextSecondary
            )

            Spacer(Modifier.height(28.dp))
            AvenButton(text = "Edit profile", onClick = onOpenSettings)
            Spacer(Modifier.height(4.dp))
            TextButton(onClick = { avatarPicker.launch("image/*") }, enabled = !state.isSaving) {
                Text(if (state.isSaving) "Uploading photo..." else "Change photo", color = MintAccent)
            }
            state.error?.let { message ->
                Text(message, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            state.notice?.let { message ->
                Text(message, style = MaterialTheme.typography.bodySmall, color = MintAccent)
            }

            Spacer(Modifier.height(16.dp))
            Text(
                text = "You control what you share and who sees it.",
                style = MaterialTheme.typography.bodySmall,
                color = AvenLavenderMuted,
                textAlign = TextAlign.Start,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun StatCard(label: String, value: Int, modifier: Modifier = Modifier) {
    AvenGlassSurface(modifier = modifier) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
            Text(text = value.toString(), style = MaterialTheme.typography.headlineMedium, color = AvenLavender)
            Spacer(Modifier.height(4.dp))
            Text(text = label, style = MaterialTheme.typography.bodySmall, color = AvenLavenderMuted)
        }
    }
}

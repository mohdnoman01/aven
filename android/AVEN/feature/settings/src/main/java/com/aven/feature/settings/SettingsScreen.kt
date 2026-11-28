package com.aven.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.aven.core.designsystem.components.AvenButton
import com.aven.core.designsystem.components.AvenGlassSurface
import com.aven.core.designsystem.components.AvenGradientBackground
import com.aven.core.designsystem.components.AvenInfoRow
import com.aven.core.designsystem.components.AvenScreenHeader
import com.aven.core.designsystem.components.AvenSectionHeader
import com.aven.core.designsystem.components.AvenTextField
import com.aven.core.designsystem.icons.AvenIcons
import com.aven.core.designsystem.theme.AvenBorder
import com.aven.core.designsystem.theme.AvenLavender
import com.aven.core.designsystem.theme.AvenLavenderMuted
import com.aven.core.designsystem.theme.AvenSurfaceElevated
import com.aven.core.designsystem.theme.AvenViolet
import com.aven.core.designsystem.theme.MintAccent
import com.aven.core.designsystem.theme.TextMuted
import com.aven.core.designsystem.theme.TextSecondary
import com.aven.core.model.User
import com.aven.feature.profile.ProfileViewModel

@Composable
fun SettingsScreen(
    user: User?,
    onBack: () -> Unit,
    onLogout: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val state = viewModel.uiState
    var username by rememberSaveable { mutableStateOf("") }
    var bio by rememberSaveable { mutableStateOf("") }
    var emailUpdates by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(state.user?.username, state.user?.bio) {
        state.user?.let { profile ->
            username = profile.username
            bio = profile.bio.orEmpty()
        }
    }

    AvenGradientBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp)
        ) {
            AvenScreenHeader(
                title = "Settings",
                subtitle = "Only the controls you need.",
                onBack = onBack
            )

            Spacer(Modifier.height(24.dp))
            AvenSectionHeader(title = "Account")
            Spacer(Modifier.height(10.dp))
            AvenGlassSurface {
                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                    AvenInfoRow(
                        label = "Signed in as",
                        value = user?.email ?: "—"
                    )
                    AvenInfoRow(label = "Status", value = "Verified")
                }
            }
            Spacer(Modifier.height(20.dp))
            AvenSectionHeader(title = "Profile")
            Spacer(Modifier.height(10.dp))
            AvenGlassSurface {
                Column(modifier = Modifier.padding(20.dp)) {
                    AvenTextField(
                        value = username,
                        onValueChange = { username = it.lowercase() },
                        label = "Username",
                        placeholder = "lowercase_name"
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "3-24 lowercase letters, numbers or underscores. Once every 30 days.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(12.dp))
                    AvenButton(
                        text = if (state.isSaving) "Saving..." else "Save username",
                        onClick = { viewModel.saveUsername(username) }
                    )
                    Spacer(Modifier.height(20.dp))
                    AvenTextField(
                        value = bio,
                        onValueChange = { bio = it },
                        label = "Bio",
                        placeholder = "A line about you"
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${bio.length}/160",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(12.dp))
                    AvenButton(
                        text = if (state.isSaving) "Saving..." else "Save bio",
                        onClick = { viewModel.saveBio(bio) }
                    )
                    state.error?.let { message ->
                        Spacer(Modifier.height(12.dp))
                        Text(text = message, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                    state.notice?.let { message ->
                        Spacer(Modifier.height(12.dp))
                        Text(text = message, style = MaterialTheme.typography.bodyMedium, color = MintAccent)
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            AvenButton(text = "Sign out", onClick = onLogout)
            TextButton(
                onClick = {},
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(text = "Delete account", color = AvenLavenderMuted)
            }

            Spacer(Modifier.height(20.dp))
            AvenSectionHeader(title = "Preferences")
            Spacer(Modifier.height(10.dp))
            AvenGlassSurface {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Email updates",
                                style = MaterialTheme.typography.bodyLarge,
                                color = AvenLavender
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "A short digest, never a stream.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = emailUpdates,
                            onCheckedChange = { emailUpdates = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = AvenLavender,
                                checkedTrackColor = AvenViolet,
                                uncheckedThumbColor = TextMuted,
                                uncheckedTrackColor = AvenSurfaceElevated,
                                uncheckedBorderColor = AvenBorder
                            )
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    AvenInfoRow(label = "Theme", value = "Midnight violet")
                }
            }

            Spacer(Modifier.height(20.dp))
            AvenSectionHeader(title = "Privacy")
            Spacer(Modifier.height(10.dp))
            AvenGlassSurface {
                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                    AvenInfoRow(label = "Who can see you", value = "Friends")
                    AvenInfoRow(label = "Data controls", value = "Manage")
                }
            }

            Spacer(Modifier.height(20.dp))
            AvenSectionHeader(title = "About")
            Spacer(Modifier.height(10.dp))
            AvenGlassSurface {
                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                    AvenInfoRow(label = "App", value = "AVEN Android")
                    AvenInfoRow(label = "Version", value = "1.0.0")
                    AvenInfoRow(label = "Platform", value = "Android")
                }
            }

            Spacer(Modifier.height(20.dp))
            Text(
                text = "AVEN 1.0.0",
                style = MaterialTheme.typography.labelLarge,
                color = MintAccent,
                letterSpacing = 1.2.sp,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = "Small rooms. Real replies.",
                style = MaterialTheme.typography.bodyMedium,
                color = AvenLavenderMuted
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
fun NotificationsScreen(
    onBack: () -> Unit
) {
    AvenGradientBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp)
        ) {
            AvenScreenHeader(
                title = "Notifications",
                subtitle = "Only what needs you.",
                onBack = onBack
            )

            Spacer(Modifier.height(96.dp))
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .background(AvenViolet.copy(alpha = 0.22f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = AvenIcons.Notifications,
                    contentDescription = null,
                    tint = AvenLavender,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(Modifier.height(20.dp))
            Text(
                text = "You're all caught up.",
                style = MaterialTheme.typography.headlineMedium,
                color = AvenLavender
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Replies, room invites and mentions will show here — without the noise.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }
    }
}

package com.aven.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Switch
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
import com.aven.core.designsystem.theme.AvenLavenderMuted
import com.aven.core.designsystem.theme.MintAccent
import com.aven.core.designsystem.theme.TextSecondary
import com.aven.core.model.User
import com.aven.feature.profile.ProfileViewModel

@Composable
fun SettingsScreen(
    user: User?,
    onBack: () -> Unit,
    onLogout: () -> Unit,
    onOpenInsights: () -> Unit = {},
    appVersion: String = "1.0.0-beta.1",
    viewModel: ProfileViewModel = hiltViewModel(),
    feedbackViewModel: FeedbackViewModel = hiltViewModel(),
    updateViewModel: UpdateViewModel = hiltViewModel(),
    deleteViewModel: DeleteAccountViewModel = hiltViewModel(),
    notificationPrefsViewModel: NotificationPrefsViewModel = hiltViewModel()
) {
    val state = viewModel.uiState
    val feedback = feedbackViewModel.uiState
    val update = updateViewModel.uiState
    val context = LocalContext.current
    var username by rememberSaveable { mutableStateOf("") }
    var bio by rememberSaveable { mutableStateOf("") }
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }
    var deleteConfirmation by rememberSaveable { mutableStateOf("") }
    val deleteState = deleteViewModel.uiState

    LaunchedEffect(deleteState.deleted) {
        if (deleteState.deleted) {
            showDeleteDialog = false
            onLogout()
        }
    }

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
                        value = user?.email ?: "-"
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
                onClick = {
                    deleteConfirmation = ""
                    showDeleteDialog = true
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(text = "Delete account", color = AvenLavenderMuted)
            }
            deleteState.error?.let { message ->
                Text(text = message, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }

            Spacer(Modifier.height(20.dp))
            AvenSectionHeader(title = "Blocked users")
            Spacer(Modifier.height(10.dp))
            BlockedUsersSection()

            if (showDeleteDialog) {
                AlertDialog(
                    onDismissRequest = { if (!deleteState.isDeleting) showDeleteDialog = false },
                    title = { Text("Delete account?") },
                    text = {
                        Column {
                            Text(
                                text = "This permanently deletes your account and profile. Friendships, follows and room memberships are removed; messages you sent stay in shared rooms without your name. This cannot be undone.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                            Spacer(Modifier.height(16.dp))
                            AvenTextField(
                                value = deleteConfirmation,
                                onValueChange = { deleteConfirmation = it },
                                label = "Type DELETE to confirm",
                                placeholder = "DELETE"
                            )
                        }
                    },
                    confirmButton = {
                        TextButton(
                            onClick = { deleteViewModel.delete() },
                            enabled = deleteConfirmation.trim() == "DELETE" && !deleteState.isDeleting
                        ) {
                            Text(if (deleteState.isDeleting) "Deleting..." else "Delete account")
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = { showDeleteDialog = false },
                            enabled = !deleteState.isDeleting
                        ) {
                            Text("Cancel")
                        }
                    }
                )
            }

            Spacer(Modifier.height(20.dp))
            AvenSectionHeader(title = "Beta feedback")
            Spacer(Modifier.height(10.dp))
            AvenGlassSurface {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "Found a bug or have an idea? Send it directly to the AVEN team.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(12.dp))
                    AvenTextField(
                        value = feedback.message,
                        onValueChange = feedbackViewModel::onMessageChange,
                        label = "Feedback",
                        placeholder = "What happened? What did you expect?"
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${feedback.message.length}/2000",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(12.dp))
                    AvenButton(
                        text = if (feedback.isSending) "Sending..." else "Send feedback",
                        onClick = { feedbackViewModel.submit(appVersion) }
                    )
                    feedback.error?.let { message ->
                        Spacer(Modifier.height(12.dp))
                        Text(text = message, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                    if (feedback.sent) {
                        Spacer(Modifier.height(12.dp))
                        Text(text = "Thanks. Feedback received.", style = MaterialTheme.typography.bodyMedium, color = MintAccent)
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            AvenSectionHeader(title = "Preferences")
            Spacer(Modifier.height(10.dp))
            AvenGlassSurface {
                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                    AvenInfoRow(label = "Theme", value = "Midnight violet")
                }
            }

            if (com.aven.core.common.BuildConfig.FOLLOWS_ENABLED) {
                Spacer(Modifier.height(20.dp))
                AvenSectionHeader(title = "Privacy")
                Spacer(Modifier.height(10.dp))
                AvenGlassSurface {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Private account", style = MaterialTheme.typography.bodyLarge, color = AvenLavenderMuted)
                                Text(
                                    if (state.user?.isPrivate == true) "New followers need your approval."
                                    else "Anyone can follow you instantly.",
                                    style = MaterialTheme.typography.bodySmall, color = TextSecondary
                                )
                            }
                            Switch(
                                checked = state.user?.isPrivate == true,
                                onCheckedChange = { viewModel.setPrivate(it) },
                                enabled = !state.isSaving && state.user != null
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            AvenSectionHeader(title = "Message privacy")
            Spacer(Modifier.height(10.dp))
            AvenGlassSurface {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Show when seen", style = MaterialTheme.typography.bodyLarge, color = AvenLavenderMuted)
                            Text(
                                text = if (state.user?.showSeen != false) "People can see when you read their messages."
                                else "Your reads stay private.",
                                style = MaterialTheme.typography.bodySmall, color = TextSecondary
                            )
                        }
                        Switch(
                            checked = state.user?.showSeen != false,
                            onCheckedChange = { viewModel.setShowSeen(it) },
                            enabled = !state.isSaving && state.user != null
                        )
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            AvenSectionHeader(title = "Notifications & quiet time")
            Spacer(Modifier.height(10.dp))
            QuietHoursSection(viewModel = notificationPrefsViewModel)

            Spacer(Modifier.height(16.dp))
            AvenButton(text = "Your activity", onClick = onOpenInsights)

            Spacer(Modifier.height(20.dp))
            AvenSectionHeader(title = "About")
            Spacer(Modifier.height(10.dp))
            AvenGlassSurface {
                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                    AvenInfoRow(label = "App", value = "AVEN Android")
                    AvenInfoRow(label = "Version", value = appVersion)
                    AvenInfoRow(label = "Platform", value = "Android")
                }
            }
            Spacer(Modifier.height(12.dp))
            AvenButton(
                text = if (update.isChecking) "Checking..." else "Check for updates",
                onClick = { updateViewModel.check(appVersion) }
            )
            update.message?.let { message ->
                Spacer(Modifier.height(8.dp))
                Text(message, style = MaterialTheme.typography.bodyMedium, color = if (update.isNewer) MintAccent else TextSecondary)
            }
            if (update.isNewer && !update.apkUrl.isNullOrBlank()) {
                Spacer(Modifier.height(12.dp))
                when {
                    update.downloadProgress in 0..100 -> {
                        androidx.compose.material3.LinearProgressIndicator(
                            progress = { update.downloadProgress / 100f },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Downloading… ${update.downloadProgress}%",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    update.downloadProgress == 101 -> {
                        AvenButton(text = "Install update", onClick = { updateViewModel.installDownloaded() })
                    }
                    update.downloadFailed -> {
                        AvenButton(text = "Retry download", onClick = { updateViewModel.downloadAndInstall() })
                    }
                    else -> {
                        AvenButton(text = "Download update", onClick = { updateViewModel.downloadAndInstall() })
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            Text(
                text = "AVEN $appVersion",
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
private fun QuietHoursSection(viewModel: NotificationPrefsViewModel) {
    val state = viewModel.uiState
    AvenGlassSurface {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Quiet hours", style = MaterialTheme.typography.bodyLarge, color = AvenLavenderMuted)
                    Text(
                        text = if (state.quietEnabled) {
                            "Message notifications pause ${formatMinutesOfDay(state.quietStartMinLocal)} – ${formatMinutesOfDay(state.quietEndMinLocal)}."
                        } else {
                            "Off. Notifications arrive as usual."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                Switch(
                    checked = state.quietEnabled,
                    onCheckedChange = viewModel::onQuietEnabledChange,
                    enabled = !state.loading && !state.saving
                )
            }
            if (state.quietEnabled) {
                Spacer(Modifier.height(12.dp))
                QuietTimeRow(
                    label = "From",
                    minutes = state.quietStartMinLocal,
                    onStep = viewModel::stepStart
                )
                QuietTimeRow(
                    label = "Until",
                    minutes = state.quietEndMinLocal,
                    onStep = viewModel::stepEnd
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Daily community digest", style = MaterialTheme.typography.bodyLarge, color = AvenLavenderMuted)
                    Text(
                        text = "One quiet summary of your communities. Turn it off any time.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                Switch(
                    checked = state.digestEnabled,
                    onCheckedChange = viewModel::onDigestEnabledChange,
                    enabled = !state.loading && !state.saving
                )
            }
            state.error?.let { message ->
                Spacer(Modifier.height(10.dp))
                Text(text = message, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            if (state.saving) {
                Spacer(Modifier.height(8.dp))
                Text(text = "Saving...", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }
    }
}

@Composable
private fun QuietTimeRow(label: String, minutes: Int, onStep: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = TextSecondary, modifier = Modifier.weight(1f))
        TextButton(onClick = { onStep(-60) }) { Text("−", color = MintAccent) }
        Text(formatMinutesOfDay(minutes), style = MaterialTheme.typography.bodyLarge, color = AvenLavenderMuted)
        TextButton(onClick = { onStep(60) }) { Text("+", color = MintAccent) }
    }
}

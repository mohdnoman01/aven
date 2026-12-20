package com.aven.feature.community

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.aven.core.designsystem.components.AvenAvatar
import com.aven.core.designsystem.components.AvenButton
import com.aven.core.designsystem.components.AvenGlassSurface
import com.aven.core.designsystem.components.AvenGradientBackground
import com.aven.core.designsystem.components.AvenScreenHeader
import com.aven.core.designsystem.components.AvenStatePanel
import com.aven.core.designsystem.components.AvenTextField
import com.aven.core.designsystem.theme.AvenLavender
import com.aven.core.designsystem.theme.AvenLavenderMuted
import com.aven.core.designsystem.theme.MintAccent
import com.aven.core.designsystem.theme.TextSecondary
import com.aven.core.model.RoomRole

@Composable
fun RoomInfoScreen(
    roomId: String,
    onBack: () -> Unit,
    onOpenPublicProfile: (String) -> Unit = {},
    viewModel: RoomInfoViewModel = hiltViewModel()
) {
    val state = viewModel.uiState
    var confirmUserId by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmAction by rememberSaveable { mutableStateOf("") }
    var editing by rememberSaveable { mutableStateOf(false) }
    var editDescription by rememberSaveable { mutableStateOf("") }
    var editTags by rememberSaveable { mutableStateOf("") }
    var editRules by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(roomId) { viewModel.load(roomId) }
    LaunchedEffect(state.summary) {
        state.summary?.let { summary ->
            editDescription = summary.description.orEmpty()
            editTags = summary.tags.joinToString(", ")
            editRules = summary.rules.orEmpty()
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
                title = "About this room",
                subtitle = "Who this room is for.",
                onBack = onBack
            )

            state.error?.let { message ->
                Spacer(Modifier.height(12.dp))
                Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            }
            state.notice?.let { message ->
                Spacer(Modifier.height(12.dp))
                Text(message, style = MaterialTheme.typography.bodyMedium, color = MintAccent)
            }

            when {
                state.isLoading && state.summary == null -> {
                    Spacer(Modifier.height(24.dp))
                    AvenStatePanel(title = "Opening room info", message = "Finding the details.")
                }
                state.summary == null -> {
                    Spacer(Modifier.height(24.dp))
                    AvenStatePanel(
                        title = "Room info unavailable",
                        message = "This room could not be loaded right now.",
                        primaryLabel = "Try again",
                        onPrimary = { viewModel.load(roomId) }
                    )
                }
                else -> {
                    val summary = state.summary
                    val canAdmin = state.myRole == RoomRole.OWNER || state.myRole == RoomRole.ADMIN
                    val isOwner = state.myRole == RoomRole.OWNER

                    Spacer(Modifier.height(24.dp))
                    Text(summary.name, style = MaterialTheme.typography.headlineMedium, color = AvenLavender)
                    Text(
                        text = "${summary.memberCount} members" + (state.myRole?.let { " · ${it.name.lowercase()}" } ?: ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = AvenLavenderMuted
                    )

                    if (editing) {
                        Spacer(Modifier.height(18.dp))
                        AvenTextField(
                            value = editDescription,
                            onValueChange = { editDescription = it.take(280) },
                            label = "About this room",
                            placeholder = "Who is this room for?"
                        )
                        Spacer(Modifier.height(12.dp))
                        AvenTextField(
                            value = editTags,
                            onValueChange = { editTags = it },
                            label = "Tags (up to 5)",
                            placeholder = "gaming, chill"
                        )
                        Spacer(Modifier.height(12.dp))
                        AvenTextField(
                            value = editRules,
                            onValueChange = { editRules = it.take(600) },
                            label = "Room rules",
                            placeholder = "Be kind. Stay on topic."
                        )
                        Spacer(Modifier.height(16.dp))
                        AvenButton(
                            text = if (state.actionInFlight) "Saving..." else "Save changes",
                            enabled = !state.actionInFlight,
                            onClick = {
                                val tags = editTags.split(',', ' ', '\n')
                                    .map { it.trim().lowercase() }
                                    .filter { it.length in 2..24 }
                                    .distinct()
                                    .take(5)
                                viewModel.saveSettings(
                                    roomId = roomId,
                                    description = editDescription.trim().takeIf { it.isNotBlank() },
                                    tags = tags,
                                    rules = editRules.trim().takeIf { it.isNotBlank() }
                                ) { done ->
                                    if (done) editing = false
                                }
                            }
                        )
                        Spacer(Modifier.height(8.dp))
                        TextButton(onClick = { editing = false }, enabled = !state.actionInFlight) {
                            Text("Cancel", color = AvenLavenderMuted)
                        }
                    } else {
                        summary.description?.takeIf { it.isNotBlank() }?.let { desc ->
                            Spacer(Modifier.height(18.dp))
                            Text(desc, style = MaterialTheme.typography.bodyLarge, color = TextSecondary)
                        }
                        if (summary.tags.isNotEmpty()) {
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = summary.tags.joinToString(" · ") { "#$it" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MintAccent
                            )
                        }
                        summary.rules?.takeIf { it.isNotBlank() }?.let { rules ->
                            Spacer(Modifier.height(18.dp))
                            Text("Rules", style = MaterialTheme.typography.titleSmall, color = AvenLavender)
                            Spacer(Modifier.height(6.dp))
                            Text(rules, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                        if (canAdmin && summary.myRole != null) {
                            Spacer(Modifier.height(18.dp))
                            AvenButton(text = "Edit room info", onClick = { editing = true })
                        }
                    }

                    Spacer(Modifier.height(28.dp))
                    Text("Members", style = MaterialTheme.typography.titleMedium, color = AvenLavender)
                    Spacer(Modifier.height(12.dp))
                    when {
                        state.isLoadingMembers && state.members.isEmpty() -> Text(
                            text = "Loading members...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        state.members.isEmpty() -> Text(
                            text = "No members listed yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        else -> state.members.forEach { member ->
                            AvenGlassSurface(
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { onOpenPublicProfile(member.userId) }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AvenAvatar(name = member.username, size = 40.dp, avatarUrl = member.avatarUrl)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(member.displayName, style = MaterialTheme.typography.bodyLarge)
                                        Text(
                                            text = "@${member.username} · ${member.role.name.lowercase()}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = AvenLavenderMuted
                                        )
                                    }
                                    if (canAdmin && member.role != RoomRole.OWNER) {
                                        TextButton(onClick = { confirmAction = "role"; confirmUserId = member.userId }) {
                                            Text("Role", color = AvenLavenderMuted)
                                        }
                                        TextButton(onClick = { confirmAction = "remove"; confirmUserId = member.userId }) {
                                            Text("Remove", color = AvenLavenderMuted)
                                        }
                                        TextButton(onClick = { confirmAction = "ban"; confirmUserId = member.userId }) {
                                            Text("Ban", color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    val targetId = confirmUserId
    if (targetId != null) {
        val target = state.members.firstOrNull { it.userId == targetId }
        AlertDialog(
            onDismissRequest = { confirmUserId = null },
            title = {
                Text(
                    when (confirmAction) {
                        "ban" -> "Ban member?"
                        "remove" -> "Remove member?"
                        else -> "Change role"
                    }
                )
            },
            text = {
                Text(
                    text = when (confirmAction) {
                        "ban" -> "${target?.username ?: "This member"} will be removed and cannot rejoin this room."
                        "remove" -> "${target?.username ?: "This member"} will be removed from this room."
                        else -> "Make ${target?.username ?: "this member"} an admin? Admins can edit the room and remove members."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        when (confirmAction) {
                            "ban" -> viewModel.banMember(roomId, targetId)
                            "remove" -> viewModel.removeMember(roomId, targetId)
                            else -> viewModel.setRole(roomId, targetId, RoomRole.ADMIN)
                        }
                        confirmUserId = null
                    },
                    enabled = !state.actionInFlight
                ) {
                    Text(if (state.actionInFlight) "Working..." else "Confirm")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmUserId = null }, enabled = !state.actionInFlight) {
                    Text("Cancel")
                }
            }
        )
    }
}

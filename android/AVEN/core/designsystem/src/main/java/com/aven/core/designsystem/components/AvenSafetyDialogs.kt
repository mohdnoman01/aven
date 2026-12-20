package com.aven.core.designsystem.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.aven.core.designsystem.theme.TextSecondary

@Composable
fun AvenBlockDialog(
    username: String,
    busy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Block @$username?") },
        text = {
            Text(
                text = "They won't be able to message you, follow you, or see your profile. " +
                    "You can unblock them anytime in Settings.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = !busy) {
                Text(if (busy) "Blocking..." else "Block")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun AvenReportDialog(
    busy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (reason: String, details: String?) -> Unit
) {
    var reason by rememberSaveable { mutableStateOf("SPAM") }
    var details by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Report") },
        text = {
            Column {
                val reasons = listOf(
                    "SPAM" to "Spam",
                    "HARASSMENT" to "Harassment",
                    "HATE" to "Hate speech",
                    "SEXUAL" to "Sexual content",
                    "SELF_HARM" to "Self-harm",
                    "OTHER" to "Something else"
                )
                reasons.forEach { (code, label) ->
                    TextButton(
                        onClick = { reason = code },
                        enabled = !busy
                    ) {
                        Text(
                            text = (if (reason == code) "• " else "○ ") + label,
                            color = if (reason == code) MaterialTheme.colorScheme.primary else TextSecondary
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                AvenTextField(
                    value = details,
                    onValueChange = { details = it.take(500) },
                    label = "Details (optional)",
                    placeholder = "Anything that helps us understand"
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSubmit(reason, details.trim().takeIf { it.isNotBlank() }) },
                enabled = !busy
            ) {
                Text(if (busy) "Sending..." else "Send report")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) {
                Text("Cancel")
            }
        }
    )
}

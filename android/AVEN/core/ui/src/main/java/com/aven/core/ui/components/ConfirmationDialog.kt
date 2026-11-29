package com.aven.core.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.aven.core.designsystem.theme.DarkIndigoSurface
import com.aven.core.designsystem.theme.MintAccent
import com.aven.core.designsystem.theme.TextPrimary

@Composable
fun ConfirmationDialog(
    title: String,
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkIndigoSurface,
        title = { Text(text = title, color = TextPrimary) },
        text = { Text(text = message, color = TextPrimary) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(text = "Confirm", color = MintAccent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "Cancel", color = TextPrimary)
            }
        }
    )
}

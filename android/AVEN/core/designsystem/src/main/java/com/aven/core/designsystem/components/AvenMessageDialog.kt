package com.aven.core.designsystem.components

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.aven.core.designsystem.theme.AvenLavender
import com.aven.core.designsystem.theme.AvenSurfaceElevated
import com.aven.core.designsystem.theme.MintAccent

@Composable
fun AvenMessageDialog(
    title: String,
    message: String,
    onDismiss: () -> Unit,
    confirmLabel: String = "Got it"
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AvenSurfaceElevated,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(text = title, color = AvenLavender)
        },
        text = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = confirmLabel, color = MintAccent)
            }
        }
    )
}

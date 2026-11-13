package com.aven.core.designsystem.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.aven.core.designsystem.theme.DarkIndigoSurface
import com.aven.core.designsystem.theme.MintAccent
import com.aven.core.designsystem.theme.TextMuted
import com.aven.core.designsystem.theme.TextPrimary

@Composable
fun AvenTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    isSingleLine: Boolean = true
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = { Text(placeholder) },
        singleLine = isSingleLine,
        modifier = modifier.fillMaxWidth(),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MintAccent,
            unfocusedBorderColor = TextMuted,
            focusedContainerColor = DarkIndigoSurface,
            unfocusedContainerColor = DarkIndigoSurface,
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary
        )
    )
}

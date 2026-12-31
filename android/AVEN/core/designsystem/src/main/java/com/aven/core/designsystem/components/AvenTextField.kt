package com.aven.core.designsystem.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.VisualTransformation
import com.aven.core.designsystem.theme.AvenBorder
import com.aven.core.designsystem.theme.AvenLavenderMuted
import com.aven.core.designsystem.theme.AvenSurface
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
    isSingleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    isError: Boolean = false,
    supportingText: String? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    autofillHint: String? = null
) {
    // Compose 1.6 has no autofillType semantics property; the hint is
    // exposed as a content description so password managers (which also
    // read KeyboardType) can identify email/password fields. Proper
    // AutofillType lands with the Compose upgrade.
    val fieldModifier = if (autofillHint != null) {
        modifier.fillMaxWidth().semantics { contentDescription = autofillHint }
    } else {
        modifier.fillMaxWidth()
    }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = { Text(placeholder) },
        singleLine = isSingleLine,
        keyboardOptions = keyboardOptions,
        visualTransformation = visualTransformation,
        isError = isError,
        supportingText = supportingText?.let { text -> { Text(text = text) } },
        trailingIcon = trailingIcon,
        modifier = fieldModifier,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MintAccent,
            unfocusedBorderColor = AvenBorder,
            focusedContainerColor = AvenSurface,
            unfocusedContainerColor = AvenSurface,
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary,
            focusedLabelColor = MintAccent,
            unfocusedLabelColor = AvenLavenderMuted,
            focusedPlaceholderColor = TextMuted,
            unfocusedPlaceholderColor = TextMuted
        )
    )
}

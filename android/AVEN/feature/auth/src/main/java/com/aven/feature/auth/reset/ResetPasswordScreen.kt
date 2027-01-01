package com.aven.feature.auth.reset

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.aven.core.designsystem.components.AvenButton
import com.aven.core.designsystem.components.AvenTextField
import com.aven.core.designsystem.theme.MintAccent
import com.aven.feature.auth.components.AuthError
import com.aven.feature.auth.components.AuthScaffold
import com.aven.feature.auth.components.PasswordTextField

@Composable
fun ResetPasswordScreen(
    email: String,
    onBack: () -> Unit,
    onResetComplete: () -> Unit,
    viewModel: ResetPasswordViewModel = hiltViewModel()
) {
    val state = viewModel.uiState

    LaunchedEffect(email) {
        viewModel.setIdentifier(email)
    }
    LaunchedEffect(state.isReset) {
        if (state.isReset) onResetComplete()
    }

    AuthScaffold(
        title = "Reset password",
        subtitle = if (state.codeSent) {
            "Enter the code sent to ${state.identifier} and choose a new password."
        } else {
            "We will send a 6-digit reset code to your email or phone."
        },
        onBack = onBack
    ) {
        if (!state.codeSent) {
            AvenTextField(
                value = state.identifier,
                onValueChange = viewModel::onIdentifierChange,
                label = "Email or phone",
                placeholder = "you@example.com or +91 98765 43210",
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (
                        state.identifier.isNotBlank() && !state.identifier.contains('@')
                    ) {
                        KeyboardType.Phone
                    } else {
                        KeyboardType.Email
                    }
                ),
                autofillHint = "Email or phone number"
            )
            AuthError(state.error)
            Spacer(modifier = Modifier.height(8.dp))
            AvenButton(
                text = if (state.isLoading) "Sending..." else "Send reset code",
                onClick = viewModel::sendCode,
                enabled = !state.isLoading
            )
        } else {
            AvenTextField(
                value = state.code,
                onValueChange = viewModel::onCodeChange,
                label = "Reset code",
                placeholder = "123456",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            Spacer(modifier = Modifier.height(12.dp))
            PasswordTextField(
                value = state.newPassword,
                onValueChange = viewModel::onNewPasswordChange,
                label = "New password",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
            )
            Spacer(modifier = Modifier.height(12.dp))
            PasswordTextField(
                value = state.confirmPassword,
                onValueChange = viewModel::onConfirmPasswordChange,
                label = "Confirm new password",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
            )
            AuthError(state.error)
            state.message?.let { message ->
                Text(
                    text = message,
                    color = MintAccent,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            AvenButton(
                text = if (state.isLoading) "Updating..." else "Update password",
                onClick = viewModel::reset,
                enabled = !state.isLoading && state.code.length == 6
            )
            Spacer(modifier = Modifier.height(8.dp))
            TextButton(onClick = viewModel::sendCode, enabled = !state.isLoading) {
                Text(text = "Resend code", color = MintAccent)
            }
        }
    }
}

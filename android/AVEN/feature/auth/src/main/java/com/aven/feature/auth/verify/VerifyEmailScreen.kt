package com.aven.feature.auth.verify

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

@Composable
fun VerifyEmailScreen(
    email: String,
    onBack: () -> Unit,
    viewModel: VerifyEmailViewModel = hiltViewModel()
) {
    val state = viewModel.uiState

    LaunchedEffect(email) {
        viewModel.setEmail(email)
    }

    AuthScaffold(
        title = "Check your email",
        subtitle = "If this email is available for a new account, a 6-digit code will arrive at " +
            "${state.email.ifBlank { email }}. Already have an account? Go back and sign in.",
        onBack = onBack
    ) {
        AvenTextField(
            value = state.code,
            onValueChange = viewModel::onCodeChange,
            label = "Verification code",
            placeholder = "123456",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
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
            text = if (state.isLoading) "Verifying..." else "Verify email",
            onClick = viewModel::verify,
            enabled = !state.isLoading && !state.isResending && state.code.length == 6
        )
        Spacer(modifier = Modifier.height(8.dp))
        TextButton(
            onClick = viewModel::resend,
            enabled = !state.isResending && !state.isLoading
        ) {
            Text(
                text = if (state.isResending) "Sending..." else "Resend code",
                color = MintAccent
            )
        }
    }
}

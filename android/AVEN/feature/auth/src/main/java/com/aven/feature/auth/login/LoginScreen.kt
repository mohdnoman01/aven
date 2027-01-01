package com.aven.feature.auth.login

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.aven.core.designsystem.components.AvenButton
import com.aven.core.designsystem.components.AvenTextField
import com.aven.core.designsystem.theme.MintAccent
import com.aven.feature.auth.components.AuthError
import com.aven.feature.auth.components.AuthScaffold
import com.aven.feature.auth.components.PasswordTextField

@Composable
fun LoginScreen(
    onSignUpClick: () -> Unit,
    onForgotPasswordClick: (String) -> Unit,
    onVerifyEmailClick: (String) -> Unit,
    viewModel: LoginViewModel = hiltViewModel()
) {
    val state = viewModel.uiState

    AuthScaffold(
        title = "Welcome back",
        subtitle = "Sign in to find your people."
    ) {
        AvenTextField(
            value = state.identifier,
            onValueChange = viewModel::onIdentifierChange,
            label = "Email, username, or phone",
            placeholder = "Email, @username, or phone",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            autofillHint = "Email or username"
        )
        Spacer(modifier = Modifier.height(12.dp))
        PasswordTextField(
            value = state.password,
            onValueChange = viewModel::onPasswordChange,
            label = "Password",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
        )
        AuthError(state.error)
        Spacer(modifier = Modifier.height(8.dp))
        AvenButton(
            text = if (state.isLoading) "Signing in..." else "Sign in",
            onClick = viewModel::login,
            enabled = !state.isLoading
        )
        Spacer(modifier = Modifier.height(8.dp))
        TextButton(
            onClick = { onForgotPasswordClick(state.identifier.takeIf { it.contains('@') } ?: "") }
        ) {
            Text(text = "Forgot password?", color = MintAccent)
        }
        TextButton(
            onClick = { onVerifyEmailClick(state.identifier) },
            enabled = state.identifier.contains('@')
        ) {
            Text(text = "Need to verify your email?", color = MintAccent)
        }
        TextButton(onClick = onSignUpClick) {
            Text(text = "New to AVEN? Create an account", color = MintAccent)
        }
    }
}

package com.aven.feature.auth.signup

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
fun SignUpScreen(
    onBack: () -> Unit,
    onRegistered: (String) -> Unit,
    viewModel: SignUpViewModel = hiltViewModel()
) {
    val state = viewModel.uiState

    LaunchedEffect(state.registeredEmail) {
        state.registeredEmail?.let(onRegistered)
    }

    AuthScaffold(
        title = "Create your account",
        subtitle = "Choose a username and confirm your email.",
        onBack = onBack
    ) {
        AvenTextField(
            value = state.username,
            onValueChange = viewModel::onUsernameChange,
            label = "Username",
            placeholder = "your_name",
            supportingText = "3-24 lowercase letters, numbers or underscores."
        )
        Spacer(modifier = Modifier.height(12.dp))
        AvenTextField(
            value = state.email,
            onValueChange = viewModel::onEmailChange,
            label = "Email",
            placeholder = "you@example.com",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            autofillHint = "Email address"
        )
        Spacer(modifier = Modifier.height(12.dp))
        PasswordTextField(
            value = state.password,
            onValueChange = viewModel::onPasswordChange,
            label = "Password",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            isNewPassword = true
        )
        Spacer(modifier = Modifier.height(12.dp))
        PasswordTextField(
            value = state.confirmPassword,
            onValueChange = viewModel::onConfirmPasswordChange,
            label = "Confirm password",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            isNewPassword = true
        )
        AuthError(state.error)
        Spacer(modifier = Modifier.height(8.dp))
        AvenButton(
            text = if (state.isLoading) "Creating account..." else "Create account",
            onClick = viewModel::signUp,
            enabled = !state.isLoading
        )
        Spacer(modifier = Modifier.height(8.dp))
        TextButton(onClick = onBack) {
            Text(text = "Already have an account? Sign in", color = MintAccent)
        }
    }
}

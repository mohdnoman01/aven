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
    onPhoneOtpSent: (String) -> Unit,
    viewModel: SignUpViewModel = hiltViewModel()
) {
    val state = viewModel.uiState

    LaunchedEffect(state.registeredEmail) {
        state.registeredEmail?.let(onRegistered)
    }
    LaunchedEffect(state.registeredPhone) {
        state.registeredPhone?.let(onPhoneOtpSent)
    }

    AuthScaffold(
        title = "Create your account",
        subtitle = if (state.useEmail) {
            "Choose a username and confirm your email."
        } else {
            "Choose a username and confirm your phone number."
        },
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
        if (state.useEmail) {
            AvenTextField(
                value = state.email,
                onValueChange = viewModel::onEmailChange,
                label = "Email",
                placeholder = "you@example.com",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                autofillHint = "Email address"
            )
        } else {
            AvenTextField(
                value = state.phone,
                onValueChange = viewModel::onPhoneChange,
                label = "Phone number",
                placeholder = "+91 98765 43210",
                supportingText = "We will text a 6-digit code to this number.",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                autofillHint = "Phone number"
            )
        }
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
            text = when {
                state.isLoading && !state.useEmail -> "Sending code..."
                state.isLoading -> "Creating account..."
                state.useEmail -> "Create account"
                else -> "Send OTP"
            },
            onClick = viewModel::signUp,
            enabled = !state.isLoading
        )
        Spacer(modifier = Modifier.height(8.dp))
        TextButton(onClick = { viewModel.setUseEmail(!state.useEmail) }) {
            Text(
                text = if (state.useEmail) {
                    "Sign up with phone instead"
                } else {
                    "Sign up with email instead"
                },
                color = MintAccent
            )
        }
        TextButton(onClick = onBack) {
            Text(text = "Already have an account? Sign in", color = MintAccent)
        }
    }
}

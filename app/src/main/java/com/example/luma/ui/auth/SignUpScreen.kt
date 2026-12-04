package com.example.luma.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.luma.data.local.auth.OAuthProviderType
import com.example.luma.ui.components.LumaPasswordTextField
import com.example.luma.ui.components.LumaTextButton
import com.example.luma.ui.components.LumaTextField
import com.example.luma.ui.theme.LumaTheme

@Composable
fun SignUpScreen(
    viewModel: AuthViewModel = viewModel(factory = AuthViewModelFactory),
    onNavigateToLogin: () -> Unit = {}
) {
    val authUiState by viewModel.authUiState.collectAsStateWithLifecycle()
    val activity = LocalContext.current.findActivity()

    SignUpContent(
        isLoading = authUiState is AuthUiState.Loading,
        errorMessage = (authUiState as? AuthUiState.Error)?.message,
        onSignUpClick = viewModel::onSignUp,
        onOAuthClick = { provider ->
            activity?.let { viewModel.onOAuthLogin(it, provider) }
        },
        onNavigateToLogin = onNavigateToLogin
    )
}

@Composable
fun SignUpContent(
    isLoading: Boolean = false,
    errorMessage: String? = null,
    onSignUpClick: (String, String, String, String) -> Unit = { _, _, _, _ -> },
    onOAuthClick: (OAuthProviderType) -> Unit = {},
    onNavigateToLogin: () -> Unit = {}
) {
    val firstNameState = rememberTextFieldState()
    val lastNameState = rememberTextFieldState()
    val emailState = rememberTextFieldState()
    val passwordState = rememberTextFieldState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Sign Up",
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        LumaTextField(
            state = firstNameState,
            label = "First Name",
            maxHeightInLines = 1
        )

        LumaTextField(
            state = lastNameState,
            label = "Last Name",
            maxHeightInLines = 1
        )

        LumaTextField(
            state = emailState,
            label = "Email",
            maxHeightInLines = 1
        )

        LumaPasswordTextField(
            state = passwordState,
            label = "Password"
        )

        if (errorMessage != null) {
            Text(
                text = errorMessage,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        Button(
            onClick = {
                onSignUpClick(
                    firstNameState.text.toString(),
                    lastNameState.text.toString(),
                    emailState.text.toString(),
                    passwordState.text.toString()
                )
            },
            enabled = !isLoading,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text(if (isLoading) "Loading..." else "Create Account")
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HorizontalDivider(modifier = Modifier.weight(1f))
            Text(
                text = "or",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            HorizontalDivider(modifier = Modifier.weight(1f))
        }

        OAuthProviderType.entries.forEach { provider ->
            OutlinedButton(
                onClick = { onOAuthClick(provider) },
                enabled = !isLoading,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("Sign up with ${provider.displayName}")
            }
        }

        LumaTextButton(
            text = "Back to Login",
            onClick = onNavigateToLogin,
            enabled = !isLoading
        )
    }
}

@Preview
@Composable
fun SignUpScreenPreview() {
    LumaTheme {
        SignUpContent()
    }
}

package com.example.luma.ui.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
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
import androidx.compose.material3.TextButton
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
import com.example.luma.ui.components.LumaTextField
import com.example.luma.ui.theme.LumaTheme

internal tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun LoginScreen(
    viewModel: AuthViewModel = viewModel(factory = AuthViewModelFactory),
    onNavigateToSignUp: () -> Unit = {}
) {
    val authUiState by viewModel.authUiState.collectAsStateWithLifecycle()
    val activity = LocalContext.current.findActivity()

    LoginContent(
        isLoading = authUiState is AuthUiState.Loading,
        errorMessage = (authUiState as? AuthUiState.Error)?.message,
        onLoginClick = viewModel::onLogin,
        onOAuthClick = { provider ->
            activity?.let { viewModel.onOAuthLogin(it, provider) }
        },
        onNavigateToSignUp = onNavigateToSignUp
    )
}

@Composable
fun LoginContent(
    isLoading: Boolean = false,
    errorMessage: String? = null,
    onLoginClick: (String, String) -> Unit = { _, _ -> },
    onOAuthClick: (OAuthProviderType) -> Unit = {},
    onNavigateToSignUp: () -> Unit = {}
) {
    val emailState = rememberTextFieldState()
    val passwordState = rememberTextFieldState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Login",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold
            )

            TextButton(
                onClick = onNavigateToSignUp,
                enabled = !isLoading
            ) {
                Text("Sign Up")
            }
        }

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
                onLoginClick(
                    emailState.text.toString(),
                    passwordState.text.toString()
                )
            },
            enabled = !isLoading,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text(if (isLoading) "Loading..." else "Log In")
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
                Text("Continue with ${provider.displayName}")
            }
        }
    }
}

@Preview
@Composable
fun LoginScreenPreview() {
    LumaTheme {
        LoginContent()
    }
}

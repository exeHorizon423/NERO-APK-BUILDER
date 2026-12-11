package com.nero.apkbuilder.ui.screens.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nero.apkbuilder.ui.components.GlowButton
import com.nero.apkbuilder.ui.components.NeonCard
import com.nero.apkbuilder.ui.theme.NeroBlack
import com.nero.apkbuilder.ui.theme.NeroError
import com.nero.apkbuilder.ui.theme.NeroNeonBlue
import com.nero.apkbuilder.ui.theme.NeroTextSecondary

@Composable
fun GitHubAuthScreen(
    onAuthenticated: () -> Unit,
    viewModel: GitHubAuthViewModel = viewModel()
) {
    var token by remember { mutableStateOf("") }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        if (viewModel.alreadyAuthenticated()) onAuthenticated()
    }
    LaunchedEffect(uiState) {
        if (uiState is AuthUiState.Success) onAuthenticated()
    }

    Column(
        modifier = Modifier.fillMaxSize().background(NeroBlack).padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text("Connect GitHub", color = NeroNeonBlue, style = MaterialTheme.typography.headlineLarge)
        Text(
            "Paste a Personal Access Token with 'repo' and 'workflow' scopes.",
            color = NeroTextSecondary,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(top = 8.dp, bottom = 20.dp)
        )

        NeonCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = androidx.compose.ui.Modifier.padding(20.dp)) {
                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it },
                    label = { Text("GitHub PAT") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeroNeonBlue,
                        cursorColor = NeroNeonBlue
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                if (uiState is AuthUiState.Error) {
                    Text(
                        (uiState as AuthUiState.Error).message,
                        color = NeroError,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        }

        Column(modifier = Modifier.fillMaxWidth().padding(top = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (uiState is AuthUiState.Loading) {
                CircularProgressIndicator(color = NeroNeonBlue)
            } else {
                GlowButton(text = "Authenticate", modifier = Modifier.fillMaxWidth()) {
                    viewModel.authenticate(token)
                }
            }
        }
    }
}

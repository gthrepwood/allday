package com.gthrepwood.allday.ui

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gthrepwood.allday.R
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoogleLoginScreen(
    googleClientId: String,
    onLoginSuccess: (GoogleSignInAccount) -> Unit,
    onLoginError: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var signInSteps by remember { mutableStateOf<List<String>>(emptyList()) }
    var showStepsDialog by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val googleSignInClient = remember(context, googleClientId) {
        val builder = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestEmail()
        if (googleClientId.isNotBlank()) {
            builder.requestIdToken(googleClientId)
        }
        GoogleSignIn.getClient(context, builder.build())
    }

    val signInLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        showStepsDialog = false
        if (result.data != null) {
            val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
            try {
                val account: GoogleSignInAccount = task.getResult(ApiException::class.java)
                    ?: throw IllegalStateException("Google sign-in returned no account")
                val idToken = account.idToken
                    ?: throw IllegalStateException("Google account has no ID token")
                signInSteps = listOf(
                    "✓ Google Sign-In started",
                    "✓ Google account selected: ${account.email ?: "unknown"}",
                    "✓ ID token received (${idToken.length} chars)",
                    "✓ Signed in successfully"
                )
                showStepsDialog = true
                onLoginSuccess(account)
            } catch (e: ApiException) {
                val detail = "GoogleSignIn ApiException: status code ${e.statusCode}${e.message?.let { " - $it" } ?: ""}"
                signInSteps = listOf(
                    "✗ Google Sign-In failed",
                    "✗ ${e.message ?: "Unknown error"}",
                    "✗ ApiException status code: ${e.statusCode}"
                )
                errorMessage = detail
                showStepsDialog = true
                onLoginError(detail)
            } catch (e: Exception) {
                val detail = "Google sign-in failed: ${e.message ?: e.toString()}"
                signInSteps = listOf(
                    "✗ Google Sign-In failed",
                    "✗ ${e.message ?: e.toString()}"
                )
                errorMessage = detail
                showStepsDialog = true
                onLoginError(detail)
            }
        } else {
            val detail = "Google Sign-In did not complete: resultCode=${result.resultCode} data=null"
            signInSteps = listOf(
                "✗ Google Sign-In failed",
                "✗ resultCode=${result.resultCode} data=null"
            )
            errorMessage = detail
            showStepsDialog = true
            onLoginError(detail)
        }
    }

    val startSignIn = {
        errorMessage = null
        signInSteps = listOf("⏳ Google Sign-In started")
        showStepsDialog = true
        scope.launch {
            // Sign out first so the account chooser appears every time instead of
            // silently reusing the previously selected Google account.
            runCatching { googleSignInClient.signOut() }
            signInLauncher.launch(googleSignInClient.signInIntent)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.google_sign_in)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Text("←")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
                .fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.google_sign_in),
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = stringResource(R.string.google_sign_in_description),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (googleClientId.isBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "❌",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    Text(
                        text = stringResource(R.string.google_client_id_missing),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            Button(
                onClick = { startSignIn(); Unit },
                enabled = googleClientId.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = "ℹ️")
                    Text(text = stringResource(R.string.google_sign_in_button))
                }
            }

            val error = errorMessage
            if (error != null) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "❌",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = stringResource(R.string.google_sign_in_error),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            TextButton(onClick = onBack) {
                Text(stringResource(R.string.back_to_settings))
            }
        }
    }

    if (showStepsDialog && signInSteps.isNotEmpty()) {
        val hasFailed = signInSteps.any { it.startsWith("✗") }
        val allSucceeded = signInSteps.all { it.startsWith("✓") }
        AlertDialog(
            onDismissRequest = { showStepsDialog = false },
            title = {
                Text(
                    text = if (allSucceeded) stringResource(R.string.google_sign_in_success)
                    else if (hasFailed) stringResource(R.string.google_sign_in_failed)
                    else stringResource(R.string.google_sign_in_cancelled),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (allSucceeded) MaterialTheme.colorScheme.primary
                    else if (hasFailed) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            text = {
                Column(
                    modifier = Modifier.padding(16.dp).fillMaxWidth().width(320.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    signInSteps.forEach { step ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            when {
                                step.startsWith("✓") -> {
                                    Text(
                                        text = "✓",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                step.startsWith("✗") -> {
                                    Text(
                                        text = "✗",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                                else -> {
                                    Text(
                                        text = "ℹ️",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Text(
                                text = stripMarker(step),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showStepsDialog = false }) {
                    Text(stringResource(R.string.ok))
                }
            }
        )
    }
}

private fun stripMarker(step: String): String =
    if (step.startsWith("✓ ")) step.substring(2)
    else if (step.startsWith("✗ ")) step.substring(2)
    else if (step.startsWith("ℹ️ ")) step.substring(2)
    else if (step.startsWith("⏳ ")) step.substring(2)
    else step

package com.metrolist.android.suro.pass.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.android.suro.pass.SuroAuthManager
import com.metrolist.android.suro.pass.SuroAuthResult
import com.metrolist.android.suro.pass.SuroPassManager
import com.metrolist.shared.ui.theme.SuroColors
import com.metrolist.shared.ui.theme.suroDisplayFontFamily
import com.metrolist.shared.ui.theme.suroPressScale
import kotlinx.coroutines.launch

private enum class SuroAuthMode(val label: String) {
    SIGN_IN("Sign In"),
    CREATE_ACCOUNT("Create Account"),
    FORGOT_PASSWORD("Reset Password"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuroAuthSheet(
    onAuthenticated: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val googleOneTapConfigured =
        remember(context) {
            SuroAuthManager.isFirebaseAvailable(context) &&
                context.resources.getIdentifier("default_web_client_id", "string", context.packageName) != 0
        }

    var mode by remember { mutableStateOf(SuroAuthMode.SIGN_IN) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var isBusy by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }
    var showResetSpamPopup by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SuroColors.Surface,
        scrimColor = Color(0xD9020303),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = { SuroPassDragHandle() },
    ) {
        SuroPassSheetSurface(
            modifier = Modifier.verticalScroll(rememberScrollState()),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SuroPassBadge(text = "SURO ACCOUNT")
                Text(
                    text = "Sign in with Gmail",
                    fontFamily = suroDisplayFontFamily(),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = SuroColors.TextPrimary,
                )
                Text(
                    text = "Quick 1-tap Suro Pass sign-in (separate from your Suro Music library login) to activate your Pass, 3-day trial & sync up to 3 devices.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SuroColors.TextSecondary,
                )
            }

            if (googleOneTapConfigured) {
                SuroPrimaryCtaButton(
                    text = "Continue with Google (1-Tap)",
                    loading = isBusy,
                    onClick = {
                        errorMessage = null
                        infoMessage = null
                        scope.launch {
                            isBusy = true
                            when (val result = SuroAuthManager.signInWithGoogle(context)) {
                                is SuroAuthResult.Success -> {
                                    SuroPassManager.refresh(context)
                                    isBusy = false
                                    onAuthenticated()
                                }
                                SuroAuthResult.Cancelled -> {
                                    isBusy = false
                                }
                                is SuroAuthResult.Unavailable -> {
                                    isBusy = false
                                    infoMessage = result.message
                                }
                                is SuroAuthResult.Failure -> {
                                    isBusy = false
                                    errorMessage = result.message
                                }
                            }
                        }
                    },
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(modifier = Modifier.weight(1f).height(1.dp).background(SuroColors.Divider.copy(alpha = 0.65f)))
                    Text(
                        text = "OR GMAIL & PASSWORD",
                        style = MaterialTheme.typography.labelSmall,
                        color = SuroColors.TextSecondary,
                        letterSpacing = 0.8.sp,
                    )
                    Box(modifier = Modifier.weight(1f).height(1.dp).background(SuroColors.Divider.copy(alpha = 0.65f)))
                }
            }

            // Mode switcher pill
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = CircleShape,
                color = SuroColors.BgSecondary,
                border = BorderStroke(1.dp, SuroColors.Divider.copy(alpha = 0.65f)),
            ) {
                Row(
                    modifier = Modifier.padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf(SuroAuthMode.SIGN_IN, SuroAuthMode.CREATE_ACCOUNT).forEach { option ->
                        val selected = mode == option
                        val interactionSource = remember { MutableInteractionSource() }
                        Surface(
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .suroPressScale(interactionSource)
                                    .clip(CircleShape)
                                    .clickable(interactionSource = interactionSource, indication = null) {
                                        mode = option
                                        errorMessage = null
                                        infoMessage = null
                                    },
                            shape = CircleShape,
                            color = if (selected) SuroColors.SurfaceRaised else Color.Transparent,
                            border = if (selected) BorderStroke(1.dp, SuroColors.Brass.copy(alpha = 0.65f)) else null,
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = option.label,
                                    color = if (selected) SuroColors.GoldLight else SuroColors.TextSecondary,
                                    fontSize = 12.5.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                )
                            }
                        }
                    }
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = SuroColors.Surface.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, SuroColors.Divider.copy(alpha = 0.7f)),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SuroRecessedTextField(
                        value = email,
                        onValueChange = {
                            email = it
                            errorMessage = null
                        },
                        placeholder = "yourname@gmail.com",
                        isError = errorMessage != null && email.isBlank(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    )

                    if (mode != SuroAuthMode.FORGOT_PASSWORD) {
                        SuroRecessedTextField(
                            value = password,
                            onValueChange = {
                                password = it
                                errorMessage = null
                            },
                            placeholder = "Password (min 6 characters)",
                            isError = errorMessage != null && password.length < 6,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            visualTransformation =
                                if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingContent = {
                                Text(
                                    text = if (showPassword) "Hide" else "Show",
                                    color = SuroColors.Accent,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.clickable { showPassword = !showPassword },
                                )
                            },
                        )
                    }

                    if (errorMessage != null) {
                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = SuroColors.Error,
                        )
                    }
                    if (infoMessage != null) {
                        Text(
                            text = infoMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = SuroColors.Sage,
                        )
                    }

                    val actionLabel =
                        when (mode) {
                            SuroAuthMode.SIGN_IN -> "Sign In with Gmail"
                            SuroAuthMode.CREATE_ACCOUNT -> "Create Suro Account"
                            SuroAuthMode.FORGOT_PASSWORD -> "Send Reset Email"
                        }

                    SuroPrimaryCtaButton(
                        text = actionLabel,
                        loading = isBusy,
                        enabled = email.isNotBlank() && (mode == SuroAuthMode.FORGOT_PASSWORD || password.isNotEmpty()),
                        onClick = {
                            errorMessage = null
                            infoMessage = null
                            scope.launch {
                                isBusy = true
                                when (mode) {
                                    SuroAuthMode.SIGN_IN -> {
                                        when (val res = SuroAuthManager.signInWithEmailPassword(context, email, password)) {
                                            is SuroAuthResult.Success -> {
                                                SuroPassManager.refresh(context)
                                                isBusy = false
                                                onAuthenticated()
                                            }
                                            is SuroAuthResult.Unavailable -> {
                                                isBusy = false
                                                errorMessage = res.message
                                            }
                                            is SuroAuthResult.Failure -> {
                                                isBusy = false
                                                errorMessage = res.message
                                            }
                                            SuroAuthResult.Cancelled -> isBusy = false
                                        }
                                    }

                                    SuroAuthMode.CREATE_ACCOUNT -> {
                                        when (val res = SuroAuthManager.signUpWithEmailPassword(context, email, password)) {
                                            is SuroAuthResult.Success -> {
                                                SuroPassManager.refresh(context)
                                                isBusy = false
                                                onAuthenticated()
                                            }
                                            is SuroAuthResult.Unavailable -> {
                                                isBusy = false
                                                errorMessage = res.message
                                            }
                                            is SuroAuthResult.Failure -> {
                                                isBusy = false
                                                errorMessage = res.message
                                            }
                                            SuroAuthResult.Cancelled -> isBusy = false
                                        }
                                    }

                                    SuroAuthMode.FORGOT_PASSWORD -> {
                                        val res = SuroAuthManager.sendPasswordReset(context, email)
                                        isBusy = false
                                        res.fold(
                                            onSuccess = {
                                                infoMessage = "Password reset link sent to ${email.trim()}."
                                                showResetSpamPopup = true
                                                mode = SuroAuthMode.SIGN_IN
                                            },
                                            onFailure = { err ->
                                                errorMessage = err.message ?: "Could not send reset email."
                                            },
                                        )
                                    }
                                }
                            }
                        },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (mode == SuroAuthMode.FORGOT_PASSWORD) "Back to Sign In" else "Forgot password?",
                    color = SuroColors.Accent,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    modifier =
                        Modifier
                            .clip(CircleShape)
                            .clickable {
                                mode =
                                    if (mode == SuroAuthMode.FORGOT_PASSWORD) {
                                        SuroAuthMode.SIGN_IN
                                    } else {
                                        SuroAuthMode.FORGOT_PASSWORD
                                    }
                                errorMessage = null
                                infoMessage = null
                            }.padding(horizontal = 6.dp, vertical = 4.dp),
                )
                Text(
                    text = "Close",
                    color = SuroColors.TextSecondary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    modifier =
                        Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onDismiss)
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                )
            }
        }
    }
    if (showResetSpamPopup) {
        SuroLuxuryBackdropDialog(onDismiss = { showResetSpamPopup = false }) { smoothClose ->
            SuroMetallicPassPill(text = "PASSWORD RESET ✦")
            Spacer(Modifier.height(10.dp))
            Text(text = "Check Your Gmail Spam Folder", fontWeight = FontWeight.Bold, fontSize = 19.sp, color = SuroColors.TextPrimary)
            Spacer(Modifier.height(8.dp))
            Text(text = "Reset link sent to ${email.trim()}. If it is not in your Inbox, please check your Gmail Spam / Junk folder.", fontSize = 13.sp, color = SuroColors.TextSecondary, lineHeight = 19.sp)
            Spacer(Modifier.height(16.dp))
            SuroPrimaryCtaButton(text = "Got it", onClick = smoothClose)
        }
    }
}

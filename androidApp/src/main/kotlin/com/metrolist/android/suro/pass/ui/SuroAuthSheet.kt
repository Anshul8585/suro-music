package com.metrolist.android.suro.pass.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.metrolist.android.suro.pass.SuroAuthManager
import com.metrolist.android.suro.pass.SuroPassManager
import kotlinx.coroutines.launch
import music.suro.pass.sheets.SuroAuthSheet as SuroAuthSheetV3

@Composable
fun SuroAuthSheet(
    onAuthenticated: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    fun finishIfSignedIn(errMsg: String) {
        if (SuroAuthManager.currentUserOrNull(context) != null) {
            scope.launch { SuroPassManager.refresh(context); onAuthenticated() }
        } else {
            Toast.makeText(context, errMsg, Toast.LENGTH_SHORT).show()
        }
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.64f)).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss), contentAlignment = Alignment.BottomCenter) {
            Box(modifier = Modifier.navigationBarsPadding().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})) {
                SuroAuthSheetV3(
                    onGoogleOneTap = { scope.launch { SuroAuthManager.signInWithGoogle(context); finishIfSignedIn("Google sign-in could not complete") } },
                    onEmailSignIn = { email, pass -> scope.launch { SuroAuthManager.signInWithEmailPassword(context, email, pass); finishIfSignedIn("Invalid email or password") } },
                    onEmailCreate = { email, pass -> scope.launch { SuroAuthManager.signUpWithEmailPassword(context, email, pass); finishIfSignedIn("Could not create account") } },
                    onSendResetLink = { email -> scope.launch { SuroAuthManager.sendPasswordReset(context, email) } },
                    onDismiss = onDismiss,
                )
            }
        }
    }
}

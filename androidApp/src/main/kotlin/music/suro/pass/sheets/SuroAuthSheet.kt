package music.suro.pass.sheets

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import music.suro.pass.core.SuroBrassPrimaryButton
import music.suro.pass.core.SuroLuxuryColors
import music.suro.pass.core.SuroLuxuryTypography
import music.suro.pass.core.SuroPassPricing
import music.suro.pass.core.suroBrassHairlineBorder
import music.suro.pass.core.suroInnerVignette
import music.suro.pass.core.suroPressScale

enum class SuroAuthTab(val label: String) {
    SIGN_IN("Sign In"),
    CREATE("Create"),
    RESET("Reset")
}

/**
 * Tab 05 (100% Prototype-Identical): Suro Account Auth Sheet.
 * Includes:
 * - Top row: SURO ACCOUNT pill + 3 Devices sync dots emblem
 * - Continue with Google (1-Tap) button
 * - OR GMAIL & PASSWORD divider + Sign In / Create / Reset segmented tabs
 * - Password Show/Hide toggle + inline "Check Your Gmail Spam Folder" Reset overlay
 */
@Composable
fun SuroAuthSheet(
    onGoogleOneTap: () -> Unit,
    onEmailSignIn: (email: String, password: String) -> Unit,
    onEmailCreate: (email: String, password: String) -> Unit,
    onSendResetLink: (email: String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTab by remember { mutableStateOf(SuroAuthTab.SIGN_IN) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var resetSentEmail by remember { mutableStateOf<String?>(null) }

    Box(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            SuroLuxuryColors.ElevatedSurface,
                            SuroLuxuryColors.ObsidianOlive,
                            SuroLuxuryColors.Void
                        )
                    )
                )
                .suroInnerVignette(0.32f)
                .suroBrassHairlineBorder(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            // Drag handle
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(42.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(SuroLuxuryColors.MutedBone.copy(alpha = 0.35f))
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Top row: SURO ACCOUNT pill + 3 Devices sync dots
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(SuroLuxuryColors.WarmBrass.copy(alpha = 0.14f))
                        .suroBrassHairlineBorder(RoundedCornerShape(50), width = 0.75.dp)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "SURO ACCOUNT",
                        color = SuroLuxuryColors.Champagne,
                        fontSize = SuroLuxuryTypography.MinLegibleFloor,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.sp
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(SuroLuxuryColors.ObsidianOlive)
                        .suroBrassHairlineBorder(RoundedCornerShape(50), width = 0.7.dp)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    repeat(SuroPassPricing.MAX_SYNC_DEVICES) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(SuroLuxuryColors.BotanicalSage)
                        )
                    }
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = "${SuroPassPricing.MAX_SYNC_DEVICES} Devices",
                        color = SuroLuxuryColors.BotanicalSage,
                        fontSize = SuroLuxuryTypography.MinLegibleFloor,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Sign in with Gmail",
                color = SuroLuxuryColors.BoneWhite,
                fontSize = 21.sp,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Quick 1-tap Suro Pass sign-in (separate from your Suro Music library login) to activate your Pass, ${SuroPassPricing.FREE_TRIAL_DAYS}-day trial & sync up to ${SuroPassPricing.MAX_SYNC_DEVICES} devices.",
                color = SuroLuxuryColors.MutedBone,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Continue with Google (1-Tap)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .suroPressScale()
                    .clip(RoundedCornerShape(15.dp))
                    .background(SuroLuxuryColors.BoneWhite)
                    .clickable(onClick = onGoogleOneTap)
                    .padding(vertical = 13.dp, horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "G",
                    color = SuroLuxuryColors.Void,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Continue with Google (1-Tap)",
                    color = SuroLuxuryColors.Void,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Divider: OR GMAIL & PASSWORD
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(1.dp)
                        .background(SuroLuxuryColors.WarmBrass.copy(alpha = 0.22f))
                )
                Text(
                    text = "OR GMAIL & PASSWORD",
                    color = SuroLuxuryColors.MutedBone,
                    fontSize = SuroLuxuryTypography.MinLegibleFloor,
                    letterSpacing = 0.9.sp
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(1.dp)
                        .background(SuroLuxuryColors.WarmBrass.copy(alpha = 0.22f))
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Segmented 3-Tab Switcher: Sign In | Create | Reset
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(13.dp))
                    .background(SuroLuxuryColors.Void)
                    .suroBrassHairlineBorder(RoundedCornerShape(13.dp), width = 0.7.dp)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SuroAuthTab.entries.forEach { tab ->
                    val selected = tab == activeTab
                    val bg by animateColorAsState(
                        targetValue = if (selected) SuroLuxuryColors.ElevatedSurface else Color.Transparent,
                        animationSpec = tween(200),
                        label = "auth_seg_$tab"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .suroPressScale()
                            .clip(RoundedCornerShape(10.dp))
                            .background(bg)
                            .clickable { activeTab = tab }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tab.label,
                            color = if (selected) SuroLuxuryColors.Champagne else SuroLuxuryColors.MutedBone,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Gmail input
            AuthInputField(
                value = email,
                onValueChange = { email = it },
                placeholder = "you@gmail.com"
            )

            if (activeTab != SuroAuthTab.RESET) {
                Spacer(modifier = Modifier.height(10.dp))
                AuthInputField(
                    value = password,
                    onValueChange = { password = it },
                    placeholder = "Password",
                    isPassword = true,
                    showPassword = showPassword,
                    onTogglePassword = { showPassword = !showPassword }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            val ctaLabel = when (activeTab) {
                SuroAuthTab.SIGN_IN -> "Sign In with Gmail"
                SuroAuthTab.CREATE -> "Create Suro Account"
                SuroAuthTab.RESET -> "Send Reset Link"
            }

            SuroBrassPrimaryButton(
                text = ctaLabel,
                enabled = email.contains("@") && (activeTab == SuroAuthTab.RESET || password.length >= 6),
                onClick = {
                    val trimmed = email.trim()
                    when (activeTab) {
                        SuroAuthTab.SIGN_IN -> onEmailSignIn(trimmed, password)
                        SuroAuthTab.CREATE -> onEmailCreate(trimmed, password)
                        SuroAuthTab.RESET -> {
                            onSendResetLink(trimmed)
                            resetSentEmail = trimmed
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Footer links
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Forgot password?",
                    color = SuroLuxuryColors.BotanicalSage,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .suroPressScale()
                        .clickable { activeTab = SuroAuthTab.RESET }
                        .padding(vertical = 4.dp)
                )
                Text(
                    text = "Close",
                    color = SuroLuxuryColors.MutedBone,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .suroPressScale()
                        .clickable(onClick = onDismiss)
                        .padding(vertical = 4.dp)
                )
            }
        }

        // Password Reset Confirmation Overlay (exact prototype card)
        val sentTo = resetSentEmail
        if (sentTo != null) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(SuroLuxuryColors.Void.copy(alpha = 0.86f))
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(SuroLuxuryColors.ElevatedSurface)
                        .suroBrassHairlineBorder(RoundedCornerShape(24.dp))
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(SuroLuxuryColors.WarmBrass.copy(alpha = 0.15f))
                            .padding(horizontal = 11.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "PASSWORD RESET ✦",
                            color = SuroLuxuryColors.RimGold,
                            fontSize = SuroLuxuryTypography.MinLegibleFloor,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Check Your Gmail Spam Folder",
                        color = SuroLuxuryColors.BoneWhite,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = buildAnnotatedString {
                            append("Reset link sent to ")
                            withStyle(SpanStyle(color = SuroLuxuryColors.Champagne, fontWeight = FontWeight.SemiBold)) {
                                append(sentTo)
                            }
                            append(". If it isn't in your primary inbox within a minute, check Spam or Promotions.")
                        },
                        color = SuroLuxuryColors.MutedBone,
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    SuroBrassPrimaryButton(
                        text = "Got it",
                        onClick = { resetSentEmail = null },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    isPassword: Boolean = false,
    showPassword: Boolean = false,
    onTogglePassword: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SuroLuxuryColors.Void)
            .suroBrassHairlineBorder(RoundedCornerShape(14.dp), width = 0.75.dp)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    color = SuroLuxuryColors.MutedBone.copy(alpha = 0.55f),
                    fontSize = 13.sp
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                visualTransformation = if (isPassword && !showPassword) {
                    PasswordVisualTransformation()
                } else {
                    VisualTransformation.None
                },
                textStyle = TextStyle(color = SuroLuxuryColors.BoneWhite, fontSize = 13.sp),
                cursorBrush = SolidColor(SuroLuxuryColors.WarmBrass),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (isPassword && onTogglePassword != null) {
            Text(
                text = if (showPassword) "Hide" else "Show",
                color = SuroLuxuryColors.WarmBrass,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clickable(onClick = onTogglePassword)
                    .padding(start = 8.dp)
            )
        }
    }
}
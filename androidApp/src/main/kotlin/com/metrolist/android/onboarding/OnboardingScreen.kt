package com.metrolist.android.onboarding

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.theme.SuroColors
import com.metrolist.shared.ui.theme.SuroMotion
import com.metrolist.shared.ui.theme.suroPressScale

/**
 * Redesigned Suro v14.1.7 Onboarding — sleek 2-step flow:
 * Step 1: Notification permission (background playback & download progress)
 * Step 2: Optional YouTube Music sign-in / Backup restore / Start Listening
 */
@Composable
internal fun OnboardingScreen(
    migration: LegacyInstallMigration,
    onComplete: (sendCrashReports: Boolean, destination: OnboardingDestination) -> Unit,
    hasLegacyInstallationOverride: Boolean? = null,
) {
    val context = LocalContext.current
    val needsNotificationStep =
        remember {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
        }

    // 0 = Notifications, 1 = Account / Start Listening
    var step by rememberSaveable { mutableIntStateOf(if (needsNotificationStep) 0 else 1) }
    var deniedNotice by rememberSaveable { mutableStateOf(false) }

    val notificationsLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            Settings.shared.updateNotifications = granted
            if (granted) {
                deniedNotice = false
                step = 1
            } else {
                deniedNotice = true
            }
        }

    BackHandler(enabled = step == 1 && needsNotificationStep) {
        step = 0
    }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF131D18), SuroColors.Background, Color(0xFF070A08)),
                    ),
                ),
    ) {
        // Subtle ambient botanical radial glow at top
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(280.dp)
                    .background(
                        Brush.radialGradient(
                            colors =
                                listOf(
                                    SuroColors.Accent.copy(alpha = 0.12f),
                                    SuroColors.Brass.copy(alpha = 0.05f),
                                    Color.Transparent,
                                ),
                        ),
                    ),
        )

        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 22.dp, vertical = 18.dp),
        ) {
            // Top Brand + Step Indicator
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier =
                            Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(SuroColors.SurfaceRaised)
                                .border(1.dp, SuroColors.Brass.copy(alpha = 0.55f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = MetrolistIcons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = SuroColors.GoldLight,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Suro",
                        style = MaterialTheme.typography.titleLarge,
                        color = SuroColors.TextPrimary,
                    )
                }

                if (needsNotificationStep) {
                    Surface(
                        shape = CircleShape,
                        color = SuroColors.Surface,
                        border = BorderStroke(1.dp, SuroColors.Divider.copy(alpha = 0.75f)),
                    ) {
                        Text(
                            text = "Step ${step + 1} of 2",
                            style = MaterialTheme.typography.labelMedium,
                            color = SuroColors.GoldLight,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(32.dp))

            AnimatedContent(
                targetState = step,
                modifier = Modifier.weight(1f),
                transitionSpec = {
                    val forward = targetState >= initialState
                    (
                        fadeIn(SuroMotion.screenSpec()) +
                            slideInHorizontally(SuroMotion.screenSpec()) { if (forward) it / 5 else -it / 5 }
                    ) togetherWith (
                        fadeOut(SuroMotion.microSpec()) +
                            slideOutHorizontally(SuroMotion.microSpec()) { if (forward) -it / 6 else it / 6 }
                    )
                },
                label = "suroOnboardingStep",
            ) { currentStep ->
                if (currentStep == 0) {
                    NotificationsStepBody(deniedNotice = deniedNotice)
                } else {
                    AccountReadyStepBody(
                        onSignIn = { onComplete(false, OnboardingDestination.LOGIN) },
                        onRestoreBackup = { onComplete(false, OnboardingDestination.BACKUP_RESTORE) },
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // Bottom Action Bar
            if (step == 0) {
                val allowInteraction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = {
                            Settings.shared.updateNotifications = false
                            step = 1
                        },
                        modifier = Modifier.height(54.dp),
                    ) {
                        Text(
                            text = "Not now",
                            style = MaterialTheme.typography.labelLarge,
                            color = SuroColors.TextSecondary,
                        )
                    }

                    Button(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationsLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                Settings.shared.updateNotifications = true
                                step = 1
                            }
                        },
                        interactionSource = allowInteraction,
                        modifier =
                            Modifier
                                .weight(1f)
                                .height(54.dp)
                                .suroPressScale(allowInteraction),
                        shape = CircleShape,
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = SuroColors.Accent,
                                contentColor = SuroColors.Background,
                            ),
                    ) {
                        Text(
                            text = "Allow Notifications",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                }
            } else {
                val startInteraction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (needsNotificationStep) {
                        IconButton(
                            onClick = { step = 0 },
                            modifier =
                                Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .background(SuroColors.Surface)
                                    .border(1.dp, SuroColors.Divider.copy(alpha = 0.75f), CircleShape),
                        ) {
                            Icon(
                                imageVector = MetrolistIcons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = SuroColors.TextPrimary,
                            )
                        }
                    }

                    Button(
                        onClick = { onComplete(false, OnboardingDestination.HOME) },
                        interactionSource = startInteraction,
                        modifier =
                            Modifier
                                .weight(1f)
                                .height(54.dp)
                                .suroPressScale(startInteraction),
                        shape = CircleShape,
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = SuroColors.Accent,
                                contentColor = SuroColors.Background,
                            ),
                    ) {
                        Text(
                            text = "Start Listening",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        )
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            imageVector = MetrolistIcons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationsStepBody(deniedNotice: Boolean) {
    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier =
                Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(SuroColors.SurfaceRaised)
                    .border(1.dp, SuroColors.Brass.copy(alpha = 0.55f), RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = MetrolistIcons.Outlined.NotificationsNone,
                contentDescription = null,
                tint = SuroColors.Brass,
                modifier = Modifier.size(28.dp),
            )
        }

        Spacer(Modifier.height(22.dp))

        Text(
            text = "Stay in the rhythm",
            style = MaterialTheme.typography.headlineLarge,
            color = SuroColors.TextPrimary,
        )

        Spacer(Modifier.height(10.dp))

        Text(
            text = "Allow notifications so music keeps playing smoothly in the background and downloads stay visible.",
            style = MaterialTheme.typography.bodyLarge,
            color = SuroColors.TextSecondary,
        )

        Spacer(Modifier.height(28.dp))

        OnboardingInfoCard(
            icon = MetrolistIcons.Rounded.PlayArrow,
            iconTint = SuroColors.Accent,
            title = "Reliable background playback",
            subtitle = "Instant lock-screen & shade controls while your screen is off.",
        )

        Spacer(Modifier.height(12.dp))

        OnboardingInfoCard(
            icon = MetrolistIcons.Outlined.Download,
            iconTint = SuroColors.Brass,
            title = "Live download progress",
            subtitle = "Track offline albums and playlists without keeping Suro open.",
        )

        if (deniedNotice) {
            Spacer(Modifier.height(18.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0x22D49A5B),
                border = BorderStroke(1.dp, SuroColors.Brass.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Notifications are currently off. You can enable them anytime in Android settings, or tap Not now to continue.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SuroColors.GoldLight,
                    modifier = Modifier.padding(14.dp),
                )
            }
        }
    }
}

@Composable
private fun AccountReadyStepBody(
    onSignIn: () -> Unit,
    onRestoreBackup: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier =
                Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(SuroColors.SurfaceRaised)
                    .border(1.dp, SuroColors.Accent.copy(alpha = 0.5f), RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = MetrolistIcons.Rounded.MusicNote,
                contentDescription = null,
                tint = SuroColors.Accent,
                modifier = Modifier.size(28.dp),
            )
        }

        Spacer(Modifier.height(22.dp))

        Text(
            text = "Your music, your way",
            style = MaterialTheme.typography.headlineLarge,
            color = SuroColors.TextPrimary,
        )

        Spacer(Modifier.height(10.dp))

        Text(
            text = "Sign in to sync your YouTube Music playlists and liked songs, or jump straight in — Suro is completely open and free.",
            style = MaterialTheme.typography.bodyLarge,
            color = SuroColors.TextSecondary,
        )

        Spacer(Modifier.height(28.dp))

        OnboardingActionCard(
            icon = MetrolistIcons.AutoMirrored.Outlined.Login,
            accent = SuroColors.Accent,
            title = "Sign in with YouTube Music",
            subtitle = "Sync playlists, history & recommendations",
            highlighted = true,
            onClick = onSignIn,
        )

        Spacer(Modifier.height(12.dp))

        OnboardingActionCard(
            icon = MetrolistIcons.Outlined.History,
            accent = SuroColors.Brass,
            title = "Restore from backup",
            subtitle = "Import your saved library & settings",
            highlighted = false,
            onClick = onRestoreBackup,
        )

        Spacer(Modifier.height(18.dp))

        Text(
            text = "You can always sign in or switch accounts later from the profile icon.",
            style = MaterialTheme.typography.bodySmall,
            color = SuroColors.TextSecondary.copy(alpha = 0.85f),
        )
    }
}

@Composable
private fun OnboardingInfoCard(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = SuroColors.Surface,
        border = BorderStroke(1.dp, SuroColors.Divider.copy(alpha = 0.72f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(SuroColors.SurfaceRaised),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = SuroColors.TextPrimary,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = SuroColors.TextSecondary,
                )
            }
        }
    }
}

@Composable
private fun OnboardingActionCard(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    highlighted: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = if (highlighted) SuroColors.SurfaceRaised else SuroColors.Surface,
        border =
            BorderStroke(
                1.dp,
                if (highlighted) accent.copy(alpha = 0.55f) else SuroColors.Divider.copy(alpha = 0.75f),
            ),
        modifier =
            Modifier
                .fillMaxWidth()
                .suroPressScale(interactionSource)
                .clip(RoundedCornerShape(22.dp))
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(21.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                    color = SuroColors.TextPrimary,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = SuroColors.TextSecondary,
                )
            }
            Icon(
                imageVector = MetrolistIcons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

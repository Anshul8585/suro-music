package com.metrolist.shared.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.BuildConfig
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.theme.SuroColors
import com.metrolist.shared.utils.getAppArchitecture

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(
    logo: Painter,
    modifier: Modifier = Modifier,
    appName: String = "",
    version: String = BuildConfig.APP_VERSION,
    architecture: String = remember { getAppArchitecture().uppercase() },
    isDebug: Boolean = BuildConfig.DEBUG,
    colorScheme: ColorScheme = MaterialTheme.colorScheme,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    bottomInset: Dp = 0.dp,
    onNavigateBack: (() -> Unit)? = null,
    onOpenCommunityLink: ((AboutCommunityLink) -> Unit)? = null,
    onDevtoolsUnlocked: () -> Unit = {},
    onPlayFavoriteSong: ((videoId: String) -> Unit)? = null,
) {
    val uriHandler = LocalUriHandler.current
    var devTaps by remember { mutableIntStateOf(0) }
    val buildTag = if (isDebug) "Debug" else "Release"

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 16.dp, bottom = bottomInset + 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        if (onNavigateBack != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onNavigateBack) {
                    Text(text = "Back", color = SuroColors.TextPrimary)
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = SuroColors.SurfaceRaised,
            border = BorderStroke(1.dp, SuroColors.Brass.copy(alpha = 0.45f)),
            modifier =
                Modifier
                    .size(88.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .clickable {
                        devTaps += 1
                        if (devTaps == 7) {
                            devTaps = 0
                            Settings.shared.devtoolsUnlocked = true
                            onDevtoolsUnlocked()
                        }
                    },
        ) {
            Image(
                painter = logo,
                contentDescription = "Suro App Icon",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Suro",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = SuroColors.TextPrimary,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SharedAboutPill(text = "v$version")
                SharedAboutPill(text = buildTag)
                if (architecture.isNotBlank()) {
                    SharedAboutPill(text = architecture)
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = SuroColors.SurfaceRaised.copy(alpha = 0.85f),
            border = BorderStroke(1.dp, SuroColors.Divider.copy(alpha = 0.7f)),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "DEVELOPER",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = SuroColors.Brass,
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Anshul Raj",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = SuroColors.TextPrimary,
                    )
                    Text(
                        text = "Creator & Developer · @suro.labs",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SuroColors.TextSecondary,
                    )
                }
                OutlinedButton(
                    onClick = {
                        runCatching { uriHandler.openUri("https://instagram.com/suro.labs") }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, SuroColors.Brass.copy(alpha = 0.45f)),
                ) {
                    Text(text = "Follow @suro.labs", color = SuroColors.GoldLight)
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = SuroColors.SurfaceRaised.copy(alpha = 0.7f),
            border = BorderStroke(1.dp, SuroColors.Divider.copy(alpha = 0.65f)),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "ABOUT SURO",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = SuroColors.Brass,
                )
                Text(
                    text =
                        "Suro is a crafted, distraction-free music experience built for listeners who care about sound, atmosphere, and thoughtful design. Every detail from adaptive themes and tactile audio to synced lyrics is tuned to keep the focus on your music.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SuroColors.TextSecondary,
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = "Suro is licensed under GPL-3.0",
            style = MaterialTheme.typography.labelMedium,
            color = SuroColors.TextSecondary.copy(alpha = 0.72f),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun SharedAboutPill(text: String) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = SuroColors.SurfaceRaised,
        border = BorderStroke(1.dp, SuroColors.Divider.copy(alpha = 0.7f)),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = SuroColors.TextSecondary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

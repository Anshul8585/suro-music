package music.suro.pass.identity

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import music.suro.pass.core.SuroBrassPrimaryButton
import music.suro.pass.core.SuroLuxuryColors
import music.suro.pass.core.SuroLuxuryTypography
import music.suro.pass.core.SuroOverlayEvent
import music.suro.pass.core.SuroPassStore
import music.suro.pass.core.SuroProfileBadgeId
import music.suro.pass.core.suroBrassHairlineBorder
import music.suro.pass.core.suroInnerVignette
import music.suro.pass.core.suroPressScale

@Immutable
data class SuroBadgeSpec(
    val id: SuroProfileBadgeId,
    val name: String,
    val subtitle: String
)

/**
 * Tab 16 (100% Prototype-Identical): Profile Flex (Warm Brass Animated Ring + 4 Collector Badges).
 * Official Default #8 (SuroProfileBadgeId.NONE + brassRingEnabled = false) renders clean with zero ring or badge.
 */
object SuroBadgeCatalog {
    val collectorBadges: List<SuroBadgeSpec> = listOf(
        SuroBadgeSpec(SuroProfileBadgeId.FOUNDER, "Founder", "OG #001–#100"),
        SuroBadgeSpec(SuroProfileBadgeId.VINYL, "Vinyl", "33⅓ Collector"),
        SuroBadgeSpec(SuroProfileBadgeId.STUDIO, "Studio", "Hi-Res Master"),
        SuroBadgeSpec(SuroProfileBadgeId.ROYAL, "Royal", "Sovereign Crest")
    )
}

/**
 * Drop-in avatar wrapper for Home header & Profile screen.
 * When [brassRingEnabled] is false and [badgeId] is NONE, renders the untouched default avatar.
 */
@Composable
fun SuroAvatarWithFlex(
    initialLetter: String,
    brassRingEnabled: Boolean,
    badgeId: SuroProfileBadgeId,
    size: Dp = 54.dp,
    modifier: Modifier = Modifier
) {
    val ringRotation = if (brassRingEnabled) {
        val transition = rememberInfiniteTransition(label = "brass_avatar_ring")
        val angle by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(5_200, easing = LinearEasing)),
            label = "ring_angle"
        )
        angle
    } else 0f

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        if (brassRingEnabled) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                rotate(ringRotation) {
                    drawCircle(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                SuroLuxuryColors.WarmBrass,
                                SuroLuxuryColors.RimGold,
                                SuroLuxuryColors.WarmBrassDeep,
                                SuroLuxuryColors.Champagne,
                                SuroLuxuryColors.WarmBrass
                            )
                        ),
                        style = Stroke(width = 2.6.dp.toPx())
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .size(if (brassRingEnabled) size - 7.dp else size)
                .clip(CircleShape)
                .background(SuroLuxuryColors.ElevatedSurface),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initialLetter.take(1).uppercase(),
                color = SuroLuxuryColors.BoneWhite,
                fontSize = (size.value * 0.36f).sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        if (badgeId != SuroProfileBadgeId.NONE) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(SuroLuxuryColors.Void)
                    .suroBrassHairlineBorder(CircleShape, width = 0.9.dp),
                contentAlignment = Alignment.Center
            ) {
                SuroCollectorBadgeIcon(badgeId = badgeId, modifier = Modifier.size(12.dp))
            }
        }
    }
}

@Composable
fun SuroCollectorBadgeIcon(
    badgeId: SuroProfileBadgeId,
    color: Color = SuroLuxuryColors.Champagne,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (badgeId) {
            SuroProfileBadgeId.FOUNDER -> {
                val star = Path().apply {
                    moveTo(w * 0.50f, h * 0.08f)
                    lineTo(w * 0.62f, h * 0.35f)
                    lineTo(w * 0.92f, h * 0.38f)
                    lineTo(w * 0.70f, h * 0.59f)
                    lineTo(w * 0.76f, h * 0.88f)
                    lineTo(w * 0.50f, h * 0.74f)
                    lineTo(w * 0.24f, h * 0.88f)
                    lineTo(w * 0.30f, h * 0.59f)
                    lineTo(w * 0.08f, h * 0.38f)
                    lineTo(w * 0.38f, h * 0.35f)
                    close()
                }
                drawPath(star, color = color, style = stroke)
            }
            SuroProfileBadgeId.VINYL -> {
                drawCircle(color, radius = size.minDimension * 0.42f, style = stroke)
                drawCircle(color, radius = size.minDimension * 0.12f)
            }
            SuroProfileBadgeId.STUDIO -> {
                val diamond = Path().apply {
                    moveTo(w * 0.5f, h * 0.08f)
                    lineTo(w * 0.92f, h * 0.5f)
                    lineTo(w * 0.5f, h * 0.92f)
                    lineTo(w * 0.08f, h * 0.5f)
                    close()
                }
                drawPath(diamond, color = color, style = stroke)
            }
            SuroProfileBadgeId.ROYAL -> {
                val crown = Path().apply {
                    moveTo(w * 0.12f, h * 0.74f)
                    lineTo(w * 0.20f, h * 0.34f)
                    lineTo(w * 0.42f, h * 0.52f)
                    lineTo(w * 0.50f, h * 0.24f)
                    lineTo(w * 0.58f, h * 0.52f)
                    lineTo(w * 0.80f, h * 0.34f)
                    lineTo(w * 0.88f, h * 0.74f)
                    close()
                }
                drawPath(crown, color = color, style = stroke)
            }
            SuroProfileBadgeId.NONE -> Unit
        }
    }
}

@Composable
fun SuroProfileFlexSheet(
    store: SuroPassStore,
    displayName: String = "Aarav Sharma",
    ogNumber: String = "OG #042",
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by store.state.collectAsState()
    var ringOn by remember { mutableStateOf(uiState.brassRingEnabled) }
    var selectedBadge by remember {
        mutableStateOf(
            if (uiState.profileBadge == SuroProfileBadgeId.NONE) SuroProfileBadgeId.FOUNDER
            else uiState.profileBadge
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(SuroLuxuryColors.ElevatedSurface, SuroLuxuryColors.Void)
                )
            )
            .suroInnerVignette(0.32f)
            .suroBrassHairlineBorder(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 18.dp)
    ) {
        Text(
            text = "PROFILE FLEX • WARM BRASS + 4 BADGES",
            color = SuroLuxuryColors.WarmBrass,
            fontSize = SuroLuxuryTypography.MinLegibleFloor,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.sp
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Live Header Flex Preview Card
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(SuroLuxuryColors.ObsidianOlive)
                .suroBrassHairlineBorder(RoundedCornerShape(20.dp), width = 0.9.dp)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SuroAvatarWithFlex(
                initialLetter = displayName.firstOrNull()?.toString() ?: "S",
                brassRingEnabled = ringOn,
                badgeId = selectedBadge,
                size = 58.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayName,
                    color = SuroLuxuryColors.BoneWhite,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = ogNumber,
                        color = SuroLuxuryColors.Champagne,
                        fontSize = SuroLuxuryTypography.MinLegibleFloor,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "• Live Header Flex Preview",
                        color = SuroLuxuryColors.MutedBone,
                        fontSize = SuroLuxuryTypography.MinLegibleFloor
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Warm Brass Animated Ring Toggle (ON / Hidden)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            RingToggleCard(
                title = "Brass Ring ON",
                subtitle = "Spinning molten shimmer",
                selected = ringOn,
                onClick = { ringOn = true },
                modifier = Modifier.weight(1f)
            )
            RingToggleCard(
                title = "Ring Hidden",
                subtitle = "Badge only preview",
                selected = !ringOn,
                onClick = { ringOn = false },
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = "4 COLLECTOR BADGES",
            color = SuroLuxuryColors.MutedBone,
            fontSize = SuroLuxuryTypography.MinLegibleFloor,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.sp
        )

        Spacer(modifier = Modifier.height(8.dp))

        SuroBadgeCatalog.collectorBadges.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { spec ->
                    val selected = spec.id == selectedBadge
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .suroPressScale()
                            .clip(RoundedCornerShape(15.dp))
                            .background(
                                if (selected) SuroLuxuryColors.WarmBrass.copy(alpha = 0.18f)
                                else SuroLuxuryColors.ObsidianOlive
                            )
                            .suroBrassHairlineBorder(RoundedCornerShape(15.dp), if (selected) 1.15.dp else 0.7.dp)
                            .clickable { selectedBadge = spec.id }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SuroCollectorBadgeIcon(badgeId = spec.id, modifier = Modifier.size(18.dp))
                        Column {
                            Text(
                                text = spec.name,
                                color = if (selected) SuroLuxuryColors.Champagne else SuroLuxuryColors.BoneWhite,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = spec.subtitle,
                                color = SuroLuxuryColors.MutedBone,
                                fontSize = SuroLuxuryTypography.MinLegibleFloor
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        SuroBrassPrimaryButton(
            text = "Save Profile Flex ✦",
            onClick = {
                if (uiState.hasPassEntitlement) {
                    store.setProfileFlex(badge = selectedBadge, brassRingEnabled = ringOn)
                    onDismiss()
                } else {
                    store.dispatchOverlay(SuroOverlayEvent.OpenContextualUnlock("Profile Flex & Badges", "profile_flex"))
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun RingToggleCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .suroPressScale()
            .clip(RoundedCornerShape(15.dp))
            .background(
                if (selected) SuroLuxuryColors.WarmBrass.copy(alpha = 0.16f)
                else SuroLuxuryColors.ObsidianOlive
            )
            .suroBrassHairlineBorder(RoundedCornerShape(15.dp), if (selected) 1.1.dp else 0.7.dp)
            .clickable(onClick = onClick)
            .padding(12.dp)
    ) {
        Text(
            text = title,
            color = if (selected) SuroLuxuryColors.Champagne else SuroLuxuryColors.BoneWhite,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = subtitle,
            color = SuroLuxuryColors.MutedBone,
            fontSize = SuroLuxuryTypography.MinLegibleFloor
        )
    }
}
package id.its.mia.core.designsystem

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.LockReset
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Lightweight animated ambient backdrop that mimics a soft Gaussian blur
 * using Canvas radial gradients (no RenderEffect/GPU blur pass, API 26+ safe).
 * Adds a subtle architectural dot grid fading downward for tactile depth.
 */
@Composable
fun AmbientBackdrop(
    modifier: Modifier = Modifier,
    showDotGrid: Boolean = true,
) {
    val bg = MaterialTheme.colorScheme.background
    val isDark = bg.luminance() < 0.5f
    val primaryTint = MaterialTheme.colorScheme.primary
    val secondaryTint = MaterialTheme.colorScheme.secondary
    val dotTint = MaterialTheme.colorScheme.onBackground

    val transition = rememberInfiniteTransition(label = "ambientBackdrop")
    val driftPrimary by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 14_000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "driftPrimary",
    )
    val driftSecondary by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 19_000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "driftSecondary",
    )

    val primaryAlpha = if (isDark) 0.17f else 0.09f
    val secondaryAlpha = if (isDark) 0.10f else 0.055f
    val dotAlphaBase = if (isDark) 0.055f else 0.045f

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(bg),
    ) {
        val w = size.width
        val h = size.height

        // Top-right soft radial pool (drifts gently)
        val c1 = Offset(
            x = w * (0.86f - 0.16f * driftPrimary),
            y = h * (0.10f + 0.08f * driftPrimary),
        )
        val r1 = maxOf(w, h) * 0.58f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primaryTint.copy(alpha = primaryAlpha),
                    Color.Transparent,
                ),
                center = c1,
                radius = r1,
            ),
            radius = r1,
            center = c1,
        )

        // Mid-left soft radial pool (slower, counter-phase)
        val c2 = Offset(
            x = w * (0.10f + 0.18f * driftSecondary),
            y = h * (0.42f - 0.10f * driftSecondary),
        )
        val r2 = maxOf(w, h) * 0.52f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    secondaryTint.copy(alpha = secondaryAlpha),
                    Color.Transparent,
                ),
                center = c2,
                radius = r2,
            ),
            radius = r2,
            center = c2,
        )

        // Subtle architectural dot grid fading softly downward
        if (showDotGrid) {
            val spacing = 26.dp.toPx()
            val dotRadius = 1.1.dp.toPx()
            val maxFadeY = h * 0.55f
            var y = spacing * 0.6f
            while (y < maxFadeY) {
                val fade = (1f - (y / maxFadeY)).coerceIn(0f, 1f)
                val alpha = dotAlphaBase * fade * fade
                var x = spacing * 0.5f
                while (x < w) {
                    drawCircle(
                        color = dotTint.copy(alpha = alpha),
                        radius = dotRadius,
                        center = Offset(x, y),
                    )
                    x += spacing
                }
                y += spacing
            }
        }
    }
}

@Composable
fun HeroGradientCard(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.extraLarge,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(ItsCobaltDeep, ItsBlueSeed, ItsCobaltMuted),
                    start = Offset.Zero,
                    end = Offset(1000f, 650f),
                ),
            ),
    ) {
        content()
    }
}

@Composable
fun InitialsAvatar(
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
) {
    val initials = name
        .trim()
        .split(Regex("\\s+"))
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercaseChar().toString() }
        .ifBlank { "M" }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(containerColor),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initials,
            style = if (size >= 56.dp) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = contentColor,
        )
    }
}

@Composable
fun ExpressiveSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        trailing?.invoke()
    }
}

@Composable
fun OfflineStatusChip(
    lastSyncedLabel: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.CloudOff,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = "Offline · $lastSyncedLabel",
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

@Composable
fun SessionExpiredBanner(
    onReloginClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.LockReset,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = "Sesi berakhir — Masuk ulang untuk memperbarui data",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            TextButton(onClick = onReloginClick) {
                Text(
                    text = "Masuk ulang",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }
    }
}

@Composable
fun ExpressiveShimmerCard(
    modifier: Modifier = Modifier,
    height: Dp = 120.dp,
) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "shimmerAlpha",
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .alpha(alpha)
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceVariant),
    )
}

package org.example.mobile.ui.components

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.example.mobile.core.domain.risk.RiskLevel
import org.example.mobile.ui.theme.SecuritySpacing
import kotlin.math.cos
import kotlin.math.sin

/**
 * True when the user turned animations off (Settings → Accessibility → Remove animations).
 * Decorative motion (shimmer, sparkles, breathing halos) is skipped then.
 */
@Composable
fun rememberReducedMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember(resolver) {
        Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

/**
 * One haptic tick when a verdict appears: a "reject" buzz for high or critical risk, a light
 * "confirm" for low risk, nothing for moderate or unknown (unknown must never feel reassuring).
 */
@Composable
fun RiskHaptics(level: RiskLevel, key: Any?) {
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(key) {
        when (level) {
            RiskLevel.HIGH, RiskLevel.CRITICAL -> haptics.performHapticFeedback(HapticFeedbackType.Reject)
            RiskLevel.LOW -> haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            RiskLevel.MODERATE, RiskLevel.UNKNOWN -> Unit
        }
    }
}

/** Soft moving highlight for skeleton placeholders. */
@Composable
fun Modifier.shimmer(): Modifier {
    val base = MaterialTheme.colorScheme.surfaceVariant
    if (rememberReducedMotion()) return background(base)
    val shift by rememberInfiniteTransition(label = "shimmer").animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(tween(1300, easing = LinearEasing)),
        label = "shimmer-x",
    )
    val highlight = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
    return drawBehind {
        val width = size.width
        drawRect(
            Brush.linearGradient(
                colors = listOf(base, highlight, base),
                start = Offset(width * shift - width * 0.5f, 0f),
                end = Offset(width * shift + width * 0.5f, size.height),
            ),
        )
    }
}

/** Placeholder card rows shown while content loads, instead of a bare spinner. */
@Composable
fun SkeletonRows(modifier: Modifier = Modifier, rows: Int = 3) {
    Column(
        modifier.fillMaxWidth().clearAndSetSemantics { },
        verticalArrangement = Arrangement.spacedBy(SecuritySpacing.sm),
    ) {
        repeat(rows) { index ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(SecuritySpacing.md),
                horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).shimmer())
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(SecuritySpacing.xs)) {
                    Box(Modifier.fillMaxWidth(if (index % 2 == 0) 0.7f else 0.55f).height(14.dp).clip(CircleShape).shimmer())
                    Box(Modifier.fillMaxWidth(0.9f).height(10.dp).clip(CircleShape).shimmer())
                }
            }
        }
    }
}

/**
 * Illustration for empty and first-run states: a gradient disc with a white icon, framed by
 * soft concentric rings that gently pulse (static when animations are off).
 */
@Composable
fun IllustratedBadge(
    icon: ImageVector,
    colors: List<Color>,
    modifier: Modifier = Modifier,
    size: Dp = 96.dp,
) {
    val reduced = rememberReducedMotion()
    val pulse = if (reduced) {
        0.5f
    } else {
        val value by rememberInfiniteTransition(label = "badge-pulse").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "badge-pulse-value",
        )
        value
    }
    val ring = colors.first()
    Box(
        modifier
            .size(size * 1.6f)
            .drawBehind {
                val center = Offset(this.size.width / 2, this.size.height / 2)
                val base = size.toPx() / 2
                drawCircle(ring.copy(alpha = 0.08f + 0.06f * pulse), base * (1.45f + 0.08f * pulse), center)
                drawCircle(ring.copy(alpha = 0.22f), base * 1.22f, center, style = Stroke(1.5.dp.toPx()))
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(size).clip(CircleShape).background(Brush.linearGradient(colors)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.46f))
        }
    }
}

/**
 * A one-off burst of sparkles, used only when every device check has passed. Purely
 * decorative: hidden from accessibility services and skipped when animations are off.
 */
@Composable
fun CelebrationBurst(modifier: Modifier = Modifier, trigger: Any? = Unit) {
    if (rememberReducedMotion()) return
    val progress = remember(trigger) { Animatable(0f) }
    LaunchedEffect(trigger) { progress.animateTo(1f, tween(1600, easing = FastOutSlowInEasing)) }
    val colors = listOf(Color(0xFFFDE68A), Color.White, Color(0xFFA7F3D0), Color(0xFFBFDBFE))
    Canvas(modifier.fillMaxSize().clearAndSetSemantics { }) {
        val t = progress.value
        if (t >= 1f) return@Canvas
        val origin = Offset(size.width * 0.22f, size.height * 0.32f)
        val reach = size.minDimension * 0.75f
        for (i in 0 until 18) {
            val angle = Math.toRadians((i * 20.0) + 7.0 * (i % 3))
            val distance = reach * t * (0.55f + 0.45f * ((i * 37) % 10) / 10f)
            val center = Offset(
                origin.x + (cos(angle) * distance).toFloat(),
                origin.y + (sin(angle) * distance).toFloat(),
            )
            drawCircle(colors[i % colors.size].copy(alpha = (1f - t) * 0.9f), (3.5f - 2f * t).dp.toPx(), center)
        }
    }
}

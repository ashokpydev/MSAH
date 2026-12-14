package org.example.mobile.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.example.mobile.ui.theme.SecurityShapes
import org.example.mobile.ui.theme.SecuritySpacing

/**
 * Text colour for content placed inside a hero panel. Gradient heroes provide white; the
 * surface-based [ConsolePanel] provides the normal on-surface colour, so shared pieces such as
 * [HeroStat] read correctly on both.
 */
val LocalHeroContent = staticCompositionLocalOf { Color.White }

@Composable
fun isDarkSurface(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

/**
 * Icon tint for an accent gradient. The gradients are tuned for white icons on a fill; used as a
 * tint on the navy dark surface they are lifted so they keep enough contrast.
 */
@Composable
fun accentTint(colors: List<Color>): Color {
    val base = colors.first()
    return if (isDarkSurface()) lerp(base, Color.White, 0.38f) else base
}

/** Small uppercase label above a heading. Decorative grouping only; it never carries status. */
@Composable
fun Eyebrow(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(
        text.uppercase(),
        modifier = modifier,
        color = color,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.4.sp,
    )
}

/** Icon on a soft tinted square, used for tiles and list rows. */
@Composable
fun IconWell(icon: ImageVector, tint: Color, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.3f))
            .background(tint.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(size * 0.52f))
    }
}

/**
 * Surface panel with a soft accent wash and a faint grid that fades out downwards. Works in light
 * and dark themes because the text stays on the normal surface colours; only decoration is tinted.
 */
@Composable
fun ConsolePanel(
    accent: Color,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val surface = MaterialTheme.colorScheme.surface
    val dark = isDarkSurface()
    val shape = RoundedCornerShape(24.dp)
    CompositionLocalProvider(LocalHeroContent provides MaterialTheme.colorScheme.onSurface) {
        Column(
            modifier
                .fillMaxWidth()
                .clip(shape)
                .background(surface)
                .drawBehind {
                    drawRect(
                        Brush.radialGradient(
                            listOf(accent.copy(alpha = if (dark) 0.20f else 0.12f), Color.Transparent),
                            center = Offset(size.width * 0.2f, size.height * 0.15f),
                            radius = size.width * 0.95f,
                        ),
                    )
                    val step = 24.dp.toPx()
                    val fade = size.height * 0.7f
                    val lineAlpha = if (dark) 0.07f else 0.06f
                    var x = step
                    while (x < size.width) {
                        drawLine(
                            Brush.verticalGradient(
                                listOf(accent.copy(alpha = lineAlpha), Color.Transparent),
                                endY = fade,
                            ),
                            Offset(x, 0f), Offset(x, fade), 1f,
                        )
                        x += step
                    }
                    var y = step
                    while (y < fade) {
                        drawLine(accent.copy(alpha = lineAlpha * (1f - y / fade)), Offset(0f, y), Offset(size.width, y), 1f)
                        y += step
                    }
                }
                .border(1.dp, accent.copy(alpha = 0.32f), shape)
                .padding(SecuritySpacing.lg),
            verticalArrangement = Arrangement.spacedBy(SecuritySpacing.md),
            content = content,
        )
    }
}

/** Status pill with a glowing dot that gently pulses (static when animations are off). */
@Composable
fun LivePill(text: String, color: Color, modifier: Modifier = Modifier) {
    val reduced = rememberReducedMotion()
    val glow by rememberInfiniteTransition(label = "live").animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1300), RepeatMode.Reverse),
        label = "live-glow",
    )
    Row(
        modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.12f))
            .border(1.dp, color.copy(alpha = 0.35f), CircleShape)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(8.dp)) {
            drawCircle(color.copy(alpha = 0.35f * (if (reduced) 1f else glow)), radius = size.minDimension / 2)
            drawCircle(color, radius = size.minDimension / 4)
        }
        Text(text, color = color, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
    }
}

/**
 * Full-circle gauge in the verdict colour. The arc sweeps in and the number counts up; with
 * animations off both appear at once. A missing score shows "?" and no arc, never zero or full.
 */
@Composable
fun GaugeRing(score: Int?, color: Color, caption: String, modifier: Modifier = Modifier, size: Dp = 124.dp) {
    val reduced = rememberReducedMotion()
    var started by remember { mutableStateOf(reduced) }
    LaunchedEffect(Unit) { started = true }
    val target = if (started) score ?: 0 else 0
    val duration = if (reduced) 0 else 1100
    val sweep by animateFloatAsState(target / 100f, tween(duration, easing = FastOutSlowInEasing), label = "gauge")
    val shown by animateIntAsState(target, tween(duration, easing = FastOutSlowInEasing), label = "gauge-count")
    val onSurface = MaterialTheme.colorScheme.onSurface
    Box(
        modifier
            .size(size)
            .semantics(mergeDescendants = true) { contentDescription = "${score ?: "?"} $caption" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(size)) {
            val stroke = 9.dp.toPx()
            val inset = stroke / 2
            val arcSize = androidx.compose.ui.geometry.Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(color.copy(alpha = 0.18f), 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
            if (score != null && sweep > 0f) {
                drawArc(
                    color, -90f, 360f * sweep, false, Offset(inset, inset), arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                if (score == null) "?" else shown.toString(),
                color = onSurface,
                fontSize = 38.sp,
                lineHeight = 40.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-1.5).sp,
            )
            Text(caption, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
        }
    }
}

/** Compact figure card. The value colour repeats what the label says; it is never the only cue. */
@Composable
fun StatTile(value: String, label: String, modifier: Modifier = Modifier, valueColor: Color = MaterialTheme.colorScheme.onSurface) {
    Surface(
        modifier = modifier.semantics(mergeDescendants = true) {},
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(Modifier.padding(horizontal = SecuritySpacing.sm, vertical = SecuritySpacing.sm)) {
            Text(value, color = valueColor, fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp)
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
        }
    }
}

/** Section title with an optional text action on the right, for example "View all". */
@Composable
fun SectionRow(title: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    Row(
        modifier.fillMaxWidth().padding(top = SecuritySpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            modifier = Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        if (action != null) {
            TextButton(onClick = onAction) { Text(action, fontWeight = FontWeight.SemiBold) }
        }
    }
}

/** Compact two-column tool tile: tinted icon, chevron, title and one line of help. */
@Composable
fun ToolTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    colors: List<Color>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tint = accentTint(colors)
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(SecurityShapes.card))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {},
        shape = RoundedCornerShape(SecurityShapes.card),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(Modifier.padding(14.dp).heightIn(min = 96.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                IconWell(icon, tint)
                Box(Modifier.weight(1f))
                Icon(
                    Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Full-width invitation card, for example to the assistant. */
@Composable
fun BannerCard(
    title: String,
    body: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(SecurityShapes.card)
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.16f), accent.copy(alpha = 0.05f))))
            .border(1.dp, accent.copy(alpha = 0.35f), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .padding(SecuritySpacing.md),
        horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconWell(icon, accent, size = 44.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = accent)
    }
}

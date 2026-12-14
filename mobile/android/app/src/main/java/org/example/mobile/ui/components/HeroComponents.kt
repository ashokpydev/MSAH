package org.example.mobile.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.example.mobile.core.domain.risk.RiskLevel
import org.example.mobile.ui.theme.SecuritySpacing

/** Accent gradients for icons. Colour is decoration only; every tile is also labelled. */
object AccentGradients {
    val violet = listOf(Color(0xFF7C3AED), Color(0xFF4F46E5))
    val blue = listOf(Color(0xFF2563EB), Color(0xFF0891B2))
    val teal = listOf(Color(0xFF0D9488), Color(0xFF059669))
    val amber = listOf(Color(0xFFEA580C), Color(0xFFD97706))
    val rose = listOf(Color(0xFFE11D48), Color(0xFFC026D3))
    val indigo = listOf(Color(0xFF4338CA), Color(0xFF2563EB))
    val slate = listOf(Color(0xFF475569), Color(0xFF334155))
}

/**
 * Hero background for a risk level. All stops keep white text at 4.5:1 or better. Unknown uses
 * the neutral brand blue, never green, so missing evidence never looks safe.
 */
fun heroColors(level: RiskLevel): List<Color> = when (level) {
    RiskLevel.LOW -> listOf(Color(0xFF065F46), Color(0xFF0F766E), Color(0xFF0E7490))
    RiskLevel.MODERATE -> listOf(Color(0xFF7C2D12), Color(0xFF92400E), Color(0xFFB45309))
    RiskLevel.HIGH -> listOf(Color(0xFF7C2D12), Color(0xFF9A3412), Color(0xFFC2410C))
    RiskLevel.CRITICAL -> listOf(Color(0xFF7F1D1D), Color(0xFF991B1B), Color(0xFFB91C1C))
    RiskLevel.UNKNOWN -> listOf(Color(0xFF1E3A8A), Color(0xFF1D4ED8), Color(0xFF4338CA))
}

/** Rounded gradient panel with soft decorative circles. */
@Composable
fun GradientHero(
    colors: List<Color>,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    androidx.compose.runtime.CompositionLocalProvider(LocalHeroContent provides Color.White) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(colors))
            .drawBehind {
                drawCircle(Color.White.copy(alpha = 0.07f), size.width * 0.42f, Offset(size.width * 0.98f, 0f))
                drawCircle(Color.White.copy(alpha = 0.05f), size.width * 0.28f, Offset(0f, size.height))
                drawCircle(
                    Color.White.copy(alpha = 0.06f),
                    size.width * 0.18f,
                    Offset(size.width * 0.86f, size.height * 0.92f),
                    style = Stroke(1.5.dp.toPx()),
                )
            }
            .padding(SecuritySpacing.lg),
        verticalArrangement = Arrangement.spacedBy(SecuritySpacing.md),
        content = content,
    )
    }
}

/**
 * Score ring for gradient backgrounds: the arc sweeps in, the number counts up and a soft halo
 * breathes behind it. The number is always shown as text.
 */
@Composable
fun HeroScoreRing(score: Int?, caption: String, modifier: Modifier = Modifier, size: Dp = 116.dp) {
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }
    val target = if (started) score ?: 0 else 0
    val sweep by animateFloatAsState(
        targetValue = target / 100f,
        animationSpec = tween(1100, easing = FastOutSlowInEasing),
        label = "hero-sweep",
    )
    val shown by animateIntAsState(target, tween(1100, easing = FastOutSlowInEasing), label = "hero-count")
    val halo by rememberInfiniteTransition(label = "hero-halo").animateFloat(
        initialValue = 0.10f,
        targetValue = 0.24f,
        animationSpec = infiniteRepeatable(tween(1800), RepeatMode.Reverse),
        label = "hero-halo-alpha",
    )
    Box(
        modifier
            .size(size)
            .semantics(mergeDescendants = true) { contentDescription = "${score ?: "?"} $caption" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(size)) {
            val stroke = 11.dp.toPx()
            drawCircle(Color.White.copy(alpha = halo), radius = this.size.minDimension / 2)
            val inset = stroke / 2 + 6.dp.toPx()
            val arc = Size(this.size.width - inset * 2, this.size.height - inset * 2)
            drawArc(
                Color.White.copy(alpha = 0.22f), 135f, 270f, false,
                topLeft = Offset(inset, inset), size = arc, style = Stroke(stroke, cap = StrokeCap.Round),
            )
            if (score != null) {
                drawArc(
                    Color.White, 135f, 270f * sweep, false,
                    topLeft = Offset(inset, inset), size = arc, style = Stroke(stroke, cap = StrokeCap.Round),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                if (score == null) "?" else shown.toString(),
                color = Color.White,
                fontSize = 34.sp,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(caption, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelMedium)
        }
    }
}

/** Small translucent figure tile used inside a hero panel; follows [LocalHeroContent]. */
@Composable
fun HeroStat(value: String, label: String, modifier: Modifier = Modifier) {
    val content = LocalHeroContent.current
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(content.copy(alpha = if (content == Color.White) 0.15f else 0.06f))
            .padding(horizontal = SecuritySpacing.sm, vertical = SecuritySpacing.xs)
            .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(value, color = content, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(label, color = content.copy(alpha = 0.8f), style = MaterialTheme.typography.labelMedium)
    }
}

/** Rounded square with a gradient fill and a white icon. */
@Composable
fun GradientIconBadge(icon: ImageVector, colors: List<Color>, modifier: Modifier = Modifier, size: Dp = 48.dp) {
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.3f))
            .background(Brush.linearGradient(colors)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.5f))
    }
}

data class SafetyTip(val icon: ImageVector, val colors: List<Color>, val title: String, val body: String)

/** Swipeable tips with a peek of the next card and page dots. */
@Composable
fun TipCarousel(tips: List<SafetyTip>, modifier: Modifier = Modifier) {
    val pager = rememberPagerState { tips.size }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(SecuritySpacing.sm)) {
        HorizontalPager(
            state = pager,
            pageSpacing = SecuritySpacing.sm,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(end = 40.dp),
        ) { page ->
            val tip = tips[page]
            SecurityCard(shape = 20.dp) {
                Row(
                    Modifier.padding(SecuritySpacing.md).semantics(mergeDescendants = true) {},
                    horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.sm),
                ) {
                    IconWell(tip.icon, accentTint(tip.colors), size = 44.dp)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(tip.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            tip.body,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            minLines = 3,
                        )
                    }
                }
            }
        }
        PageDots(count = tips.size, selected = pager.currentPage, modifier = Modifier.align(Alignment.CenterHorizontally))
    }
}

@Composable
fun PageDots(count: Int, selected: Int, modifier: Modifier = Modifier, onDark: Boolean = false) {
    val active = if (onDark) Color.White else MaterialTheme.colorScheme.primary
    val idle = if (onDark) Color.White.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outline
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(count) { index ->
            val width by animateFloatAsState(if (index == selected) 22f else 8f, tween(250), label = "dot")
            Box(
                Modifier
                    .size(width = width.dp, height = 8.dp)
                    .clip(CircleShape)
                    .background(if (index == selected) active else idle),
            )
        }
    }
}

/**
 * Header for secondary screens, matching the Home hero: a surface panel with a soft accent wash,
 * an icon on a tinted tile, a title and a short explanation, then optional extra content (stats,
 * status pill). The title is a heading for screen readers.
 */
@Composable
fun PageHero(
    icon: ImageVector,
    title: String,
    body: String,
    colors: List<Color>,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    val accent = accentTint(colors)
    ConsolePanel(accent, modifier) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconWell(icon, accent, size = 52.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.semantics { heading() },
                )
                Text(body, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
        }
        content()
    }
}

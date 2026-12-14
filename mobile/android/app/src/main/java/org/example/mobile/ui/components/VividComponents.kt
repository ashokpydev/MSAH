package org.example.mobile.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.example.mobile.ui.theme.LocalSecuritySemanticColors
import org.example.mobile.ui.theme.SecuritySpacing

/**
 * Deeper gradients for cards that carry white text. Every stop keeps white text at 4.5:1 or
 * better (the lighter [AccentGradients] are meant for icons only).
 */
object CardGradients {
    val violet = listOf(Color(0xFF7C3AED), Color(0xFF4338CA))
    val blue = listOf(Color(0xFF1D4ED8), Color(0xFF0E7490))
    val teal = listOf(Color(0xFF0F766E), Color(0xFF047857))
    val amber = listOf(Color(0xFFC2410C), Color(0xFFB45309))
    val rose = listOf(Color(0xFFBE123C), Color(0xFFA21CAF))
    val indigo = listOf(Color(0xFF4338CA), Color(0xFF1D4ED8))
}

/** Shrinks slightly while pressed, with a springy release. Static when animations are off. */
@Composable
fun Modifier.pressScale(interaction: MutableInteractionSource): Modifier {
    if (rememberReducedMotion()) return this
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 600f),
        label = "press-scale",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Fades and slides content up when it first appears, delayed by [index] so a group cascades in.
 * Plays once per screen state (it does not replay when returning to the screen) and is skipped
 * when animations are off. Only drawing is affected; layout and accessibility are unchanged.
 */
@Composable
fun Modifier.entrance(index: Int = 0): Modifier {
    if (rememberReducedMotion()) return this
    var played by rememberSaveable { mutableStateOf(false) }
    val progress = remember { Animatable(if (played) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!played) {
            delay(60L * index)
            progress.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
            played = true
        }
    }
    return graphicsLayer {
        val t = progress.value
        alpha = t
        translationY = (1f - t) * 24.dp.toPx()
    }
}

/**
 * Large rounded gradient panel with slowly drifting light blobs and a soft shine that sweeps
 * across now and then. Content is white ([LocalHeroContent]); the colours passed in must keep
 * white text readable. Motion is decorative and stops when animations are off.
 */
@Composable
fun VividHero(
    colors: List<Color>,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    // Animated values are read only while drawing, so the motion redraws the panel without
    // recomposing its content (and accessibility services see a stable tree).
    val reduced = rememberReducedMotion()
    val transition = rememberInfiniteTransition(label = "vivid-hero")
    val driftState = transition.animateFloat(
        initialValue = 0f,
        targetValue = if (reduced) 0f else 1f,
        animationSpec = infiniteRepeatable(tween(6000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "vivid-drift",
    )
    val shineState = transition.animateFloat(
        initialValue = -0.6f,
        targetValue = if (reduced) -0.6f else 2.6f,
        animationSpec = infiniteRepeatable(tween(5200, easing = LinearEasing)),
        label = "vivid-shine",
    )
    val shape = RoundedCornerShape(28.dp)
    CompositionLocalProvider(LocalHeroContent provides Color.White) {
        Column(
            modifier
                .fillMaxWidth()
                .clip(shape)
                .background(Brush.linearGradient(colors))
                .drawBehind {
                    val drift = if (reduced) 0.5f else driftState.value
                    val w = size.width
                    val h = size.height
                    drawCircle(
                        Color.White.copy(alpha = 0.10f),
                        w * 0.46f,
                        Offset(w * (0.88f + 0.10f * drift), h * (-0.05f + 0.12f * drift)),
                    )
                    drawCircle(
                        Color.White.copy(alpha = 0.08f),
                        w * 0.30f,
                        Offset(w * (0.05f + 0.08f * drift), h * (1.0f - 0.10f * drift)),
                    )
                    drawCircle(
                        Color.White.copy(alpha = 0.10f),
                        w * 0.16f,
                        Offset(w * 0.80f, h * 0.95f),
                        style = Stroke(1.5.dp.toPx()),
                    )
                }
                .drawWithContent {
                    drawContent()
                    val shine = if (reduced) -1f else shineState.value
                    if (shine > -0.6f && shine < 1.6f) {
                        val x = size.width * shine
                        drawRect(
                            Brush.linearGradient(
                                listOf(Color.Transparent, Color.White.copy(alpha = 0.10f), Color.Transparent),
                                start = Offset(x - size.width * 0.25f, 0f),
                                end = Offset(x + size.width * 0.25f, size.height),
                            ),
                        )
                    }
                }
                .padding(SecuritySpacing.lg),
            verticalArrangement = Arrangement.spacedBy(SecuritySpacing.md),
            content = content,
        )
    }
}

/** Full-width white button for use on a [VividHero]; the label takes the hero's first colour. */
@Composable
fun HeroWhiteButton(text: String, textColor: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .pressScale(interaction)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White)
            .clickable(interactionSource = interaction, indication = androidx.compose.material3.ripple(), role = Role.Button, onClick = onClick)
            .padding(horizontal = SecuritySpacing.md, vertical = SecuritySpacing.sm),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, color = textColor, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleSmall)
        Icon(
            Icons.AutoMirrored.Outlined.ArrowForward,
            contentDescription = null,
            tint = textColor,
            modifier = Modifier.padding(start = SecuritySpacing.xs).size(18.dp),
        )
    }
}

/**
 * Bold gradient tile for a check or tool: white icon on a frosted square, title and one line of
 * help, an optional [badge] (for example "New"). Springs when pressed.
 */
@Composable
fun GradientActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    colors: List<Color>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: String? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier
            .pressScale(interaction)
            .clip(shape)
            .background(Brush.linearGradient(colors))
            .drawBehind {
                drawCircle(Color.White.copy(alpha = 0.12f), size.width * 0.42f, Offset(size.width * 1.02f, size.height * 0.02f))
                drawCircle(Color.White.copy(alpha = 0.06f), size.width * 0.22f, Offset(size.width * 0.9f, size.height * 1.0f))
            }
            .clickable(interactionSource = interaction, indication = androidx.compose.material3.ripple(), role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .heightIn(min = 124.dp)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(Color.White.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
            }
            Box(Modifier.weight(1f))
            if (badge != null) {
                Text(
                    badge.uppercase(),
                    color = colors.first(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
            } else {
                Icon(
                    Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Box(Modifier.weight(1f, fill = false))
        Text(title, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(subtitle, color = Color.White.copy(alpha = 0.92f), style = MaterialTheme.typography.bodySmall)
    }
}

/** Text colour for a status line. Unknown and neutral stay grey: no evidence never looks safe. */
@Composable
fun StatusTone.textColor(): Color {
    val semantic = LocalSecuritySemanticColors.current
    return when (this) {
        StatusTone.SUCCESS -> semantic.success
        StatusTone.WARNING -> semantic.warning
        StatusTone.HIGH -> semantic.highRisk
        StatusTone.CRITICAL -> semantic.critical
        StatusTone.UNKNOWN -> semantic.unknown
        StatusTone.NEUTRAL -> MaterialTheme.colorScheme.onSurfaceVariant
    }
}

/**
 * Small white tile: tinted icon square, area name and a coloured status line. The status is
 * always written out; the colour only repeats it.
 */
@Composable
fun StatusChip(
    icon: ImageVector,
    colors: List<Color>,
    title: String,
    status: String,
    tone: StatusTone,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier
            .pressScale(interaction)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline, shape)
            .clickable(interactionSource = interaction, indication = androidx.compose.material3.ripple(), role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .heightIn(min = 48.dp)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(Brush.linearGradient(colors)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        }
        Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 2)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(tone.textColor()))
            Text(
                status,
                color = tone.textColor(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                modifier = Modifier.padding(start = 5.dp),
            )
        }
    }
}

/**
 * Rose banner for the cyber-crime helpline. Tapping opens the dialler; the user still places the
 * call. The phone icon rings gently unless animations are off.
 */
@Composable
fun HelplineBanner(
    title: String,
    body: String,
    action: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val critical = LocalSecuritySemanticColors.current.critical
    val dark = isDarkSurface()
    val background = if (dark) critical.copy(alpha = 0.14f) else Color(0xFFFFF1F2)
    val border = if (dark) critical.copy(alpha = 0.4f) else Color(0xFFFECDD3)
    val reduced = rememberReducedMotion()
    val ringState = rememberInfiniteTransition(label = "helpline-ring").animateFloat(
        initialValue = 0f,
        targetValue = if (reduced) 0f else 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing)),
        label = "helpline-ring-t",
    )
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(22.dp)
    Row(
        modifier
            .fillMaxWidth()
            .pressScale(interaction)
            .clip(shape)
            .background(background)
            .border(1.dp, border, shape)
            .clickable(interactionSource = interaction, indication = androidx.compose.material3.ripple(), role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .padding(SecuritySpacing.md),
        horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.sm),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.linearGradient(listOf(Color(0xFFE11D48), Color(0xFFBE123C)))),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Outlined.Call,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(22.dp).graphicsLayer {
                    // Brief wiggle in the first fifth of each cycle, then still.
                    val ring = if (reduced) 1f else ringState.value
                    rotationZ = if (ring < 0.2f) {
                        kotlin.math.sin(ring * 30f * Math.PI.toFloat()) * 12f * (1f - ring * 5f)
                    } else {
                        0f
                    }
                },
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                action,
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .padding(top = 6.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFBE123C))
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            )
        }
    }
}

/** Row in a white list: gradient icon square, title, help line, optional badge and a chevron. */
@Composable
fun NavListRow(
    icon: ImageVector,
    colors: List<Color>,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: String? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .heightIn(min = 64.dp)
            .padding(horizontal = SecuritySpacing.md, vertical = SecuritySpacing.sm),
        horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GradientIconBadge(icon, colors, size = 42.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                if (badge != null) {
                    Text(
                        badge.uppercase(),
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier
                            .padding(start = SecuritySpacing.xs)
                            .clip(CircleShape)
                            .background(Color(0xFFBE123C))
                            .padding(horizontal = 7.dp, vertical = 1.dp),
                    )
                }
            }
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(
            Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

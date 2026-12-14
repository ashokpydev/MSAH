package org.example.mobile.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.example.mobile.R
import org.example.mobile.core.domain.risk.Assessment
import org.example.mobile.core.domain.risk.RiskLevel
import org.example.mobile.ui.text.description
import org.example.mobile.ui.text.label
import org.example.mobile.ui.theme.LocalSecuritySemanticColors
import org.example.mobile.ui.theme.SecurityShapes
import org.example.mobile.ui.theme.SecuritySpacing

@Composable
fun riskColor(level: RiskLevel): Color {
    val semantic = LocalSecuritySemanticColors.current
    return when (level) {
        RiskLevel.UNKNOWN -> semantic.unknown
        RiskLevel.LOW -> semantic.success
        RiskLevel.MODERATE -> semantic.warning
        RiskLevel.HIGH -> semantic.highRisk
        RiskLevel.CRITICAL -> semantic.critical
    }
}

fun RiskLevel.tone(): StatusTone = when (this) {
    RiskLevel.UNKNOWN -> StatusTone.UNKNOWN
    RiskLevel.LOW -> StatusTone.SUCCESS
    RiskLevel.MODERATE -> StatusTone.WARNING
    RiskLevel.HIGH -> StatusTone.HIGH
    RiskLevel.CRITICAL -> StatusTone.CRITICAL
}

/**
 * A ring that fills to [fraction] (0..1). Colour is never the only signal: the centre
 * label and the adjacent text always state the value.
 */
@Composable
fun ScoreRing(
    fraction: Float?,
    color: Color,
    centerLabel: String,
    modifier: Modifier = Modifier,
    size: Dp = 112.dp,
    caption: String? = null,
) {
    val animated by animateFloatAsState(
        targetValue = (fraction ?: 0f).coerceIn(0f, 1f),
        animationSpec = tween(600),
        label = "score-ring",
    )
    val track = MaterialTheme.colorScheme.outline
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val stroke = 10.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(
                color = track,
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
            if (fraction != null) {
                drawArc(
                    color = color,
                    startAngle = 135f,
                    sweepAngle = 270f * animated,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                centerLabel,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = if (fraction == null) MaterialTheme.colorScheme.onSurfaceVariant else color,
            )
            if (caption != null) {
                Text(
                    caption,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Threat-details header: risk score gauge, level and what the level means. */
@Composable
fun RiskHeader(assessment: Assessment, modifier: Modifier = Modifier, compact: Boolean = false) {
    val color = riskColor(assessment.level)
    val levelText = stringResource(assessment.level.label())
    val description = stringResource(assessment.level.description())
    if (!compact) {
        GradientHero(heroColors(assessment.level), modifier.semantics(mergeDescendants = true) {}) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HeroScoreRing(assessment.score, stringResource(R.string.risk_score_caption), size = 104.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(SecuritySpacing.xxs)) {
                    Text(
                        stringResource(assessment.kind.label()),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.85f),
                    )
                    Text(
                        levelText,
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(description, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                }
            }
        }
        return
    }
    SecurityCard(modifier = modifier, shape = SecurityShapes.featuredCard) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(color.copy(alpha = 0.06f))
                .padding(if (compact) SecuritySpacing.md else SecuritySpacing.lg)
                .semantics(mergeDescendants = true) {},
            horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ScoreRing(
                fraction = assessment.score?.div(100f),
                color = color,
                centerLabel = assessment.score?.toString() ?: "?",
                size = if (compact) 72.dp else 104.dp,
                caption = if (compact) null else stringResource(R.string.risk_score_caption),
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(SecuritySpacing.xxs)) {
                Text(
                    stringResource(assessment.kind.label()),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    levelText,
                    style = if (compact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall,
                    color = color,
                    fontWeight = FontWeight.Bold,
                )
                Text(description, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

enum class RowKind { FINDING, ADVICE, PASS, UNKNOWN }

@Composable
fun InfoRow(
    text: String,
    kind: RowKind,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    supporting: String? = null,
) {
    val semantic = LocalSecuritySemanticColors.current
    val (icon: ImageVector, color: Color) = when (kind) {
        RowKind.FINDING -> Icons.Outlined.WarningAmber to (tint ?: semantic.warning)
        RowKind.ADVICE -> Icons.Outlined.Lightbulb to (tint ?: MaterialTheme.colorScheme.secondary)
        RowKind.PASS -> Icons.Outlined.CheckCircle to semantic.success
        RowKind.UNKNOWN -> Icons.AutoMirrored.Outlined.HelpOutline to semantic.unknown
    }
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.sm),
        verticalAlignment = Alignment.Top,
    ) {
        Surface(shape = CircleShape, color = color.copy(alpha = 0.12f)) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.padding(6.dp).size(18.dp))
        }
        Column(Modifier.weight(1f).padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text, style = MaterialTheme.typography.bodyLarge)
            if (supporting != null) {
                Text(
                    supporting,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun TitledCard(
    title: String,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    content: @Composable () -> Unit,
) {
    SecurityCard(modifier = modifier) {
        Column(
            Modifier.padding(SecuritySpacing.md),
            verticalArrangement = Arrangement.spacedBy(SecuritySpacing.sm),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (supporting != null) {
                Text(
                    supporting,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            content()
        }
    }
}

/** Large tappable tile used on the dashboard and scan centre. */
@Composable
fun ActionTile(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    accent: Color = MaterialTheme.colorScheme.primary,
    gradient: List<Color>? = null,
) {
    SecurityCard(
        modifier = modifier
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {},
        shape = SecurityShapes.actionCard,
    ) {
        Column(
            Modifier
                .padding(SecuritySpacing.md)
                .heightIn(min = 96.dp),
            verticalArrangement = Arrangement.spacedBy(SecuritySpacing.xs),
        ) {
            if (gradient != null) {
                GradientIconBadge(icon, gradient)
            } else {
                Surface(shape = RoundedCornerShape(14.dp), color = accent.copy(alpha = 0.12f)) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.padding(10.dp).size(24.dp))
                }
            }
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** A navigable row with a status pill, used for protection status lists. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StatusRow(
    title: String,
    status: String,
    tone: StatusTone,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    iconGradient: List<Color>? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = listOfNotNull(title, supporting, status).joinToString(". ")
            }
            .padding(horizontal = SecuritySpacing.md, vertical = SecuritySpacing.sm),
        horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconWell(icon, if (iconGradient != null) accentTint(iconGradient) else MaterialTheme.colorScheme.primary, size = 42.dp)
        // Title and pill share the top line so the description below gets the full width.
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.xs),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                StatusPill(status, tone)
            }
            if (supporting != null) {
                Text(
                    supporting,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Icon(
            Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            null,
            Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun ErrorBanner(text: String, modifier: Modifier = Modifier) {
    val semantic = LocalSecuritySemanticColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(SecurityShapes.card),
        color = semantic.critical.copy(alpha = 0.10f),
    ) {
        Row(
            Modifier.padding(SecuritySpacing.md),
            horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.ErrorOutline, null, tint = semantic.critical)
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

package org.example.mobile.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import org.example.mobile.R
import org.example.mobile.core.domain.ThemePreference
import org.example.mobile.ui.theme.LocalSecuritySemanticColors
import org.example.mobile.ui.theme.SecurityTheme
import org.example.mobile.ui.theme.SecurityShapes
import org.example.mobile.ui.theme.SecuritySpacing

@Composable
fun SecurityCard(
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.unit.Dp = SecurityShapes.card,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(shape),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        // iOS-style grouped cards: no outline on the light grey background; a faint one in
        // dark mode, where the surface is close to the background.
        border = if (isDarkSurface()) BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else null,
    ) {
        content()
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(SecuritySpacing.xxs),
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        if (supportingText != null) {
            Text(
                supportingText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun StatusPill(
    label: String,
    tone: StatusTone = StatusTone.NEUTRAL,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalSecuritySemanticColors.current
    val foreground = when (tone) {
        StatusTone.NEUTRAL -> MaterialTheme.colorScheme.secondary
        StatusTone.UNKNOWN -> semantic.unknown
        StatusTone.SUCCESS -> semantic.success
        StatusTone.WARNING -> semantic.warning
        StatusTone.HIGH -> semantic.highRisk
        StatusTone.CRITICAL -> semantic.critical
    }
    val background = when (tone) {
        StatusTone.NEUTRAL -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f)
        StatusTone.UNKNOWN -> semantic.unknown.copy(alpha = 0.12f)
        StatusTone.SUCCESS -> semantic.success.copy(alpha = 0.12f)
        StatusTone.WARNING -> semantic.warning.copy(alpha = 0.12f)
        StatusTone.HIGH -> semantic.highRisk.copy(alpha = 0.12f)
        StatusTone.CRITICAL -> semantic.critical.copy(alpha = 0.12f)
    }

    Surface(
        modifier = modifier.defaultMinSize(minHeight = 32.dp),
        shape = RoundedCornerShape(SecurityShapes.pill),
        color = background,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(foreground, CircleShape)
            )
            Text(
                label,
                color = foreground,
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

enum class StatusTone {
    NEUTRAL,
    UNKNOWN,
    SUCCESS,
    WARNING,
    HIGH,
    CRITICAL,
}

@Composable
fun QuickScanAction(
    title: String,
    description: String,
    status: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: StatusTone = StatusTone.NEUTRAL,
) {
    SecurityCard(
        modifier = modifier
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {},
        shape = SecurityShapes.actionCard,
    ) {
        Column(
            modifier = Modifier.padding(SecuritySpacing.md),
            verticalArrangement = Arrangement.spacedBy(SecuritySpacing.xs),
        ) {
            Surface(
                modifier = Modifier.size(44.dp),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
            )
            if (description.isNotBlank()) Text(
                text = description,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
            StatusPill(label = status, tone = tone)
        }
    }
}

@Composable
fun FeatureCard(
    title: String,
    description: String,
    status: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: StatusTone = StatusTone.NEUTRAL,
) {
    SecurityCard(
        modifier = modifier
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {},
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 88.dp)
                .padding(SecuritySpacing.md),
            horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                modifier = Modifier.size(48.dp),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(SecuritySpacing.xxs),
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    description,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
                StatusPill(status, tone)
            }
            Icon(
                imageVector = Icons.Outlined.ArrowForward,
                contentDescription = stringResource(R.string.cd_open_details, title),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun MetricCard(
    title: String,
    value: String,
    supportingText: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    SecurityCard(modifier = modifier) {
        Column(
            modifier = Modifier.padding(SecuritySpacing.md),
            verticalArrangement = Arrangement.spacedBy(SecuritySpacing.xs),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(22.dp),
            )
            Text(value, style = MaterialTheme.typography.titleLarge)
            Text(title, style = MaterialTheme.typography.labelLarge)
            Text(
                supportingText,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
fun EmptyState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Outlined.Info,
    colors: List<Color> = AccentGradients.indigo,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = SecuritySpacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(SecuritySpacing.sm),
    ) {
        IllustratedBadge(icon, colors, size = 76.dp)
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        Text(
            message,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = SecuritySpacing.md),
        )
        action?.invoke()
    }
}

@Composable
fun UnavailableState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
) {
    SecurityCard(modifier = modifier) {
        Row(
            modifier = Modifier.padding(SecuritySpacing.md),
            horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.md),
            verticalAlignment = Alignment.Top,
        ) {
            IconWell(Icons.Outlined.Security, accentTint(AccentGradients.slate), size = 40.dp)
            Column(verticalArrangement = Arrangement.spacedBy(SecuritySpacing.xxs)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    message,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

/** Skeleton placeholders with a caption; the caption is what screen readers announce. */
@Composable
fun LoadingState(
    label: String,
    modifier: Modifier = Modifier,
    rows: Int = 2,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(SecuritySpacing.sm),
    ) {
        SkeletonRows(rows = rows)
        Text(
            label,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

@Composable
fun ErrorState(
    message: String,
    modifier: Modifier = Modifier,
    retry: (@Composable () -> Unit)? = null,
) {
    SecurityCard(modifier = modifier) {
        Column(
            modifier = Modifier.padding(SecuritySpacing.md),
            verticalArrangement = Arrangement.spacedBy(SecuritySpacing.sm),
        ) {
            Text(
                stringResource(R.string.error_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.error,
            )
            Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant)
            retry?.invoke()
        }
    }
}

/**
 * Switch colours with a visible "off" state. The default unchecked border uses the theme
 * outline, which is deliberately faint for card borders and nearly disappears on the navy
 * dark surface.
 */
@Composable
fun securitySwitchColors() = androidx.compose.material3.SwitchDefaults.colors(
    uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
    uncheckedBorderColor = MaterialTheme.colorScheme.onSurfaceVariant,
    uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant,
)

@Composable
fun ThinDivider(modifier: Modifier = Modifier) {
    Spacer(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(MaterialTheme.colorScheme.outline),
    )
}

@Preview(name = "Quick action - dark", showBackground = true)
@Composable
private fun QuickScanActionDarkPreview() {
    SecurityTheme(ThemePreference.DARK) {
        QuickScanAction(
            title = "Check a message",
            description = "Private on-device wording preview",
            status = "Local preview",
            icon = Icons.Outlined.Security,
            onClick = {},
            modifier = Modifier.padding(SecuritySpacing.md),
        )
    }
}

@Preview(name = "Quick action - light", showBackground = true)
@Composable
private fun QuickScanActionLightPreview() {
    SecurityTheme(ThemePreference.LIGHT) {
        QuickScanAction(
            title = "Check a URL",
            description = "Format only; reputation remains unknown",
            status = "Local preview",
            icon = Icons.Outlined.Security,
            onClick = {},
            modifier = Modifier.padding(SecuritySpacing.md),
        )
    }
}

@Preview(name = "Quick action - large text", showBackground = true, fontScale = 1.5f)
@Composable
private fun QuickScanActionLargeTextPreview() {
    SecurityTheme(ThemePreference.DARK) {
        QuickScanAction(
            title = "Check a suspicious message",
            description = "This bounded preview stays on the device",
            status = "Local preview",
            icon = Icons.Outlined.Security,
            onClick = {},
            modifier = Modifier.padding(SecuritySpacing.md),
        )
    }
}

/** Small empty state for a list inside a card: a soft icon badge beside one line of text. */
@Composable
fun InlineEmpty(
    text: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    colors: List<Color> = AccentGradients.slate,
) {
    Row(
        modifier.fillMaxWidth().padding(vertical = SecuritySpacing.xs),
        horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconWell(icon, accentTint(colors), size = 36.dp)
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
    }
}

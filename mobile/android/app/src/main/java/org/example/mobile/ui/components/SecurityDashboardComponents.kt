package org.example.mobile.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.example.mobile.ui.theme.SecuritySpacing

/** Decorative original shield; status is always expressed by adjacent text. */
@Composable
fun ShieldMark(modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.secondary
    val border = MaterialTheme.colorScheme.outline
    Canvas(modifier.size(76.dp)) {
        drawCircle(border, style = Stroke(2.dp.toPx()))
        drawCircle(accent.copy(alpha = .08f), radius = size.minDimension * .40f)
        val w = size.width
        val h = size.height
        val shield = Path().apply {
            moveTo(w * .5f, h * .23f)
            lineTo(w * .72f, h * .33f)
            lineTo(w * .70f, h * .56f)
            quadraticTo(w * .66f, h * .70f, w * .5f, h * .78f)
            quadraticTo(w * .34f, h * .70f, w * .30f, h * .56f)
            lineTo(w * .28f, h * .33f)
            close()
        }
        drawPath(shield, accent.copy(alpha = .12f))
        drawPath(shield, accent, style = Stroke(2.dp.toPx()))
        drawLine(accent, Offset(w * .5f, h * .36f), Offset(w * .5f, h * .58f), 2.dp.toPx())
        drawCircle(accent, 1.5.dp.toPx(), Offset(w * .5f, h * .65f))
    }
}

@Composable
fun ProtectionFeatureRow(
    title: String,
    description: String,
    status: String,
    icon: ImageVector,
    tone: StatusTone,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .padding(SecuritySpacing.md),
        horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
            Icon(icon, null, Modifier.padding(12.dp).size(22.dp), tint = MaterialTheme.colorScheme.secondary)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            StatusPill(status, tone)
        }
        Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Uses one column for larger fonts; does not truncate action labels. */
@Composable
fun <T> AdaptiveActionGrid(items: List<T>, content: @Composable (T) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth < 340.dp || LocalDensity.current.fontScale > 1.25f) 1 else 2
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { item -> Box(Modifier.weight(1f)) { content(item) } }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

package org.example.mobile.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.example.mobile.R
import org.example.mobile.ui.theme.LocalSecuritySemanticColors
import org.example.mobile.ui.theme.SecuritySpacing

/**
 * Counts of protection areas by what their status pill already says. Only a SUCCESS pill counts
 * as "good"; neutral and unknown results are never shown as safe.
 */
data class ProtectionTally(val attention: Int, val good: Int, val other: Int) {
    val total: Int get() = attention + good + other

    companion object {
        fun of(tones: List<StatusTone>): ProtectionTally = ProtectionTally(
            attention = tones.count { it == StatusTone.WARNING || it == StatusTone.HIGH || it == StatusTone.CRITICAL },
            good = tones.count { it == StatusTone.SUCCESS },
            other = tones.count { it == StatusTone.NEUTRAL || it == StatusTone.UNKNOWN },
        )
    }
}

/**
 * Summary at the top of the protection list: a navy hero with three concentric rings (iOS
 * Activity style) for areas that need attention, areas that are good and areas with no verdict.
 * The counts are always written out; the rings only repeat them. Only "good" uses green, and
 * no-verdict areas stay grey.
 */
@Composable
fun ProtectionSummaryPanel(tally: ProtectionTally, modifier: Modifier = Modifier) {
    val attentionColor = Color(0xFFFB923C)
    val goodColor = Color(0xFF4ADE80)
    val otherColor = Color(0xFFCBD5E1)
    val headline = if (tally.attention > 0) {
        pluralStringResource(R.plurals.protection_areas_attention, tally.attention, tally.attention)
    } else {
        stringResource(R.string.protection_nothing_flagged)
    }
    val total = tally.total.coerceAtLeast(1).toFloat()
    VividHero(listOf(Color(0xFF0F172A), Color(0xFF1E3A8A), Color(0xFF4338CA)), modifier) {
        Row(horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.md), verticalAlignment = Alignment.CenterVertically) {
            ActivityRings(
                rings = listOf(
                    tally.attention / total to attentionColor,
                    tally.good / total to goodColor,
                    tally.other / total to otherColor,
                ),
                description = stringResource(R.string.protection_split_cd, tally.attention, tally.good, tally.other),
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(SecuritySpacing.xxs)) {
                Eyebrow(stringResource(R.string.protection_summary_eyebrow), color = Color.White.copy(alpha = 0.8f))
                Text(
                    headline,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    modifier = Modifier.semantics { heading() },
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.sm)) {
            LegendCount(tally.attention, stringResource(R.string.protection_legend_attention), attentionColor, Modifier.weight(1f))
            LegendCount(tally.good, stringResource(R.string.protection_legend_good), goodColor, Modifier.weight(1f))
            LegendCount(tally.other, stringResource(R.string.protection_legend_other), otherColor, Modifier.weight(1f))
        }
    }
}

/** Concentric progress rings that sweep in once. Decorative; [description] carries the numbers. */
@Composable
fun ActivityRings(
    rings: List<Pair<Float, Color>>,
    description: String,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 104.dp,
) {
    val reduced = rememberReducedMotion()
    val progress = remember { androidx.compose.animation.core.Animatable(if (reduced) 1f else 0f) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        progress.animateTo(1f, androidx.compose.animation.core.tween(1200, easing = IosEasing))
    }
    androidx.compose.foundation.Canvas(
        modifier.size(size).clearAndSetSemantics { contentDescription = description },
    ) {
        val stroke = 11.dp.toPx()
        val gap = 3.dp.toPx()
        rings.forEachIndexed { index, (fraction, color) ->
            val inset = stroke / 2 + index * (stroke + gap)
            val arcSize = androidx.compose.ui.geometry.Size(this.size.width - inset * 2, this.size.height - inset * 2)
            val topLeft = androidx.compose.ui.geometry.Offset(inset, inset)
            val style = androidx.compose.ui.graphics.drawscope.Stroke(stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            drawArc(color.copy(alpha = 0.22f), -90f, 360f, false, topLeft, arcSize, style = style)
            val sweep = 360f * fraction.coerceIn(0f, 1f) * progress.value
            if (sweep > 0f) drawArc(color, -90f, sweep, false, topLeft, arcSize, style = style)
        }
    }
}

/** Horizontal bar split into proportional coloured parts; empty parts are skipped. */
@Composable
fun SegmentBar(segments: List<Pair<Int, Color>>, description: String, modifier: Modifier = Modifier) {
    val visible = segments.filter { it.first > 0 }
    Row(
        modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            .clearAndSetSemantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        visible.forEach { (count, color) ->
            Box(
                Modifier
                    .weight(count.toFloat())
                    .height(10.dp)
                    .background(color),
            )
        }
    }
}

@Composable
private fun LegendCount(count: Int, label: String, color: Color, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(count.toString(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color.White)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.size(8.dp).background(color, CircleShape))
            Text(label, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.88f))
        }
    }
}

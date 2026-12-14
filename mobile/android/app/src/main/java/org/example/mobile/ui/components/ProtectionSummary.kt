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

/** Summary at the top of the protection list: how many areas need attention, with a split bar. */
@Composable
fun ProtectionSummaryPanel(tally: ProtectionTally, modifier: Modifier = Modifier) {
    val semantic = LocalSecuritySemanticColors.current
    val attentionColor = semantic.highRisk
    val goodColor = semantic.success
    val otherColor = semantic.unknown
    val accent = when {
        tally.attention > 0 -> attentionColor
        tally.good > 0 -> goodColor
        else -> otherColor
    }
    val headline = if (tally.attention > 0) {
        pluralStringResource(R.plurals.protection_areas_attention, tally.attention, tally.attention)
    } else {
        stringResource(R.string.protection_nothing_flagged)
    }
    ConsolePanel(accent = accent, modifier = modifier) {
        Eyebrow(stringResource(R.string.protection_summary_eyebrow))
        Text(
            headline,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = if (tally.attention > 0) attentionColor else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        SegmentBar(
            segments = listOf(tally.attention to attentionColor, tally.good to goodColor, tally.other to otherColor),
            description = stringResource(
                R.string.protection_split_cd,
                tally.attention,
                tally.good,
                tally.other,
            ),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.sm)) {
            LegendCount(tally.attention, stringResource(R.string.protection_legend_attention), attentionColor, Modifier.weight(1f))
            LegendCount(tally.good, stringResource(R.string.protection_legend_good), goodColor, Modifier.weight(1f))
            LegendCount(tally.other, stringResource(R.string.protection_legend_other), otherColor, Modifier.weight(1f))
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
        Text(count.toString(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.size(8.dp).background(color, CircleShape))
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

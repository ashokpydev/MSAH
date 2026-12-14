package org.example.mobile.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import org.example.mobile.R
import org.example.mobile.core.domain.risk.RiskLevel
import org.example.mobile.ui.theme.SecuritySpacing

/**
 * "What to do now" as numbered steps. The first step is the most important one for the
 * verdict and is shown on the verdict's colour so it cannot be missed.
 */
@Composable
fun ActionStepsCard(title: String, steps: List<String>, level: RiskLevel, modifier: Modifier = Modifier) {
    if (steps.isEmpty()) return
    val accent = heroColors(level)
    SecurityCard(modifier) {
        Column(Modifier.padding(SecuritySpacing.md), verticalArrangement = Arrangement.spacedBy(SecuritySpacing.sm)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.semantics { heading() },
            )
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Brush.linearGradient(accent))
                    .padding(SecuritySpacing.md),
                verticalArrangement = Arrangement.spacedBy(SecuritySpacing.xxs),
            ) {
                Text(
                    stringResource(R.string.result_do_first),
                    color = Color.White.copy(alpha = 0.85f),
                    style = MaterialTheme.typography.labelLarge,
                )
                Text(
                    steps.first(),
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            // The theme's risk colour is tuned per theme, so the numbers stay readable in dark mode.
            val number = riskColor(level)
            steps.drop(1).forEachIndexed { index, step ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.sm),
                    verticalAlignment = Alignment.Top,
                ) {
                    Box(
                        Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(number.copy(alpha = 0.16f))
                            .border(1.dp, number.copy(alpha = 0.55f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "${index + 2}",
                            color = number,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(step, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f).padding(top = 3.dp))
                }
            }
        }
    }
}

/**
 * Shows the checked text with the warning phrases marked: bold, underlined and on a tinted
 * background (colour is never the only signal).
 */
@Composable
fun HighlightedText(
    text: String,
    spans: List<IntRange>,
    highlight: Color,
    modifier: Modifier = Modifier,
    fontFamily: FontFamily? = null,
    maxLines: Int = 10,
) {
    val annotated = remember(text, spans, highlight) {
        buildAnnotatedString {
            var cursor = 0
            for (range in spans) {
                if (range.first < cursor || range.last >= text.length) continue
                append(text.substring(cursor, range.first))
                withStyle(
                    SpanStyle(
                        background = highlight.copy(alpha = 0.22f),
                        fontWeight = FontWeight.Bold,
                        textDecoration = TextDecoration.Underline,
                    ),
                ) { append(text.substring(range.first, range.last + 1)) }
                cursor = range.last + 1
            }
            append(text.substring(cursor))
        }
    }
    Text(
        annotated,
        style = MaterialTheme.typography.bodyLarge,
        fontFamily = fontFamily,
        maxLines = maxLines,
        modifier = modifier,
    )
}

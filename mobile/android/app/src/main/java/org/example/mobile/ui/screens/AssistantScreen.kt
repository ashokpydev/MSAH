package org.example.mobile.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.example.mobile.R
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import org.example.mobile.ui.components.InsetDivider
import org.example.mobile.ui.components.InsetGroup
import org.example.mobile.ui.components.InsetRow
import org.example.mobile.ui.components.VividHero
import org.example.mobile.ui.components.entrance
import org.example.mobile.core.domain.assistant.AssistantTopic
import org.example.mobile.core.domain.assistant.ChatTurn
import org.example.mobile.core.domain.risk.Assessment
import org.example.mobile.ui.components.AccentGradients
import org.example.mobile.ui.components.Eyebrow
import org.example.mobile.ui.components.IconWell
import org.example.mobile.ui.components.InfoRow
import org.example.mobile.ui.components.PageHero
import org.example.mobile.ui.components.RiskHeader
import org.example.mobile.ui.components.RowKind
import org.example.mobile.ui.components.accentTint
import org.example.mobile.ui.text.answer
import org.example.mobile.ui.text.label
import org.example.mobile.ui.theme.SecurityShapes
import org.example.mobile.ui.theme.SecuritySpacing

private val suggestions = listOf(
    R.string.assistant_suggest_otp,
    R.string.assistant_suggest_upi,
    R.string.assistant_suggest_lost,
    R.string.assistant_suggest_qr,
)

/**
 * SRS 5.10 assistant. Answers are reviewed, deterministic and on-device; pasted content is
 * scored by the same rules as manual checks. No language model is involved in decisions.
 */
@Composable
fun AssistantScreen(
    chat: List<ChatTurn>,
    onSend: (String) -> Unit,
    onClear: () -> Unit,
    onOpenDetails: (Assessment) -> Unit,
) {
    var draft by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()
    LaunchedEffect(chat.size) { if (chat.isNotEmpty()) listState.animateScrollToItem(chat.lastIndex) }
    val suggestionTexts = suggestions.map { stringResource(it) }

    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(SecuritySpacing.md),
            verticalArrangement = Arrangement.spacedBy(SecuritySpacing.sm),
        ) {
            item {
                VividHero(listOf(Color(0xFF4C1D95), Color(0xFF6D28D9), Color(0xFF4338CA)), Modifier.entrance(0)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.sm), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(48.dp).clip(RoundedCornerShape(15.dp)).background(Color.White.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Outlined.Forum, contentDescription = null, tint = Color.White)
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                stringResource(R.string.assistant_hero_title),
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.semantics { heading() },
                            )
                            Text(
                                stringResource(R.string.assistant_hero_body),
                                color = Color.White.copy(alpha = 0.92f),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
            if (chat.isEmpty()) {
                item {
                    InsetGroup(header = stringResource(R.string.assistant_try_asking), modifier = Modifier.entrance(1)) {
                        suggestionTexts.forEachIndexed { index, text ->
                            if (index > 0) InsetDivider()
                            InsetRow(
                                title = text,
                                icon = Icons.Outlined.ChatBubbleOutline,
                                colors = AccentGradients.violet,
                                onClick = { onSend(text) },
                            )
                        }
                    }
                }
            }
            itemsIndexed(chat) { _, turn ->
                Box(Modifier.entrance()) {
                    if (turn.fromUser) UserBubble(turn.text) else ReplyBubble(turn, onOpenDetails)
                }
            }
        }
        Surface(color = MaterialTheme.colorScheme.background) {
            Column {
                HorizontalDivider(thickness = 0.7.dp, color = MaterialTheme.colorScheme.outline)
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = SecuritySpacing.sm, vertical = SecuritySpacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.xs),
                ) {
                    if (chat.isNotEmpty()) {
                        IconButton(onClick = onClear) {
                            Icon(
                                Icons.Outlined.DeleteSweep,
                                stringResource(R.string.chat_new),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    TextField(
                        value = draft,
                        onValueChange = { draft = it.take(2000) },
                        placeholder = { Text(stringResource(R.string.assistant_placeholder)) },
                        maxLines = 4,
                        shape = RoundedCornerShape(24.dp),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(24.dp))
                            .testTag("assistant_input"),
                    )
                    val canSend = draft.isNotBlank()
                    val sendScale by animateFloatAsState(
                        if (canSend) 1f else 0.85f,
                        spring(dampingRatio = 0.5f, stiffness = 500f),
                        label = "send-scale",
                    )
                    IconButton(
                        onClick = {
                            onSend(draft)
                            draft = ""
                        },
                        enabled = canSend,
                        modifier = Modifier.graphicsLayer {
                            scaleX = sendScale
                            scaleY = sendScale
                        },
                    ) {
                        Box(
                            Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    if (canSend) {
                                        Brush.linearGradient(listOf(Color(0xFF1D4ED8), Color(0xFF4338CA)))
                                    } else {
                                        Brush.linearGradient(
                                            listOf(MaterialTheme.colorScheme.outline, MaterialTheme.colorScheme.outline),
                                        )
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Outlined.ArrowUpward,
                                stringResource(R.string.chat_send),
                                tint = Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** The user's message: a blue gradient bubble on the right, iMessage style. */
@Composable
private fun UserBubble(text: String) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        Box(
            Modifier
                .widthIn(max = 320.dp)
                .clip(RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF1D4ED8), Color(0xFF4338CA))))
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Text(text, color = Color.White, maxLines = 10)
        }
    }
}

@Composable
private fun ReplyBubble(turn: ChatTurn, onOpenDetails: (Assessment) -> Unit) {
    val reply = turn.reply ?: return
    Surface(
        shape = RoundedCornerShape(20.dp, 20.dp, 20.dp, 6.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(0.92f),
    ) {
        Column(
            Modifier.padding(SecuritySpacing.sm),
            verticalArrangement = Arrangement.spacedBy(SecuritySpacing.xs),
        ) {
            val assessment = reply.assessment
            if (reply.topic != AssistantTopic.ASSESSMENT) {
                Text(stringResource(reply.topic.answer()), style = MaterialTheme.typography.bodyMedium)
            }
            if (assessment != null) {
                RiskHeader(assessment, compact = true)
                assessment.findings.filter { it.points > 0 }.take(3).forEach {
                    InfoRow(stringResource(it.label()), RowKind.FINDING)
                }
                if (reply.topic == AssistantTopic.ASSESSMENT) {
                    assessment.advice.take(2).forEach { InfoRow(stringResource(it.label()), RowKind.ADVICE) }
                }
                TextButton(onClick = { onOpenDetails(assessment) }) {
                    Text(stringResource(R.string.action_view_details))
                }
            }
            NoteText(stringResource(R.string.assistant_reply_note))
        }
    }
}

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
                PageHero(
                    icon = Icons.Outlined.Forum,
                    title = stringResource(R.string.assistant_hero_title),
                    body = stringResource(R.string.assistant_hero_body),
                    colors = AccentGradients.violet,
                )
            }
            if (chat.isEmpty()) {
                item { Eyebrow(stringResource(R.string.assistant_try_asking), Modifier.padding(top = SecuritySpacing.xs)) }
                items(suggestionTexts) { text -> SuggestionRow(text) { onSend(text) } }
            }
            itemsIndexed(chat) { _, turn ->
                if (turn.fromUser) UserBubble(turn.text) else ReplyBubble(turn, onOpenDetails)
            }
        }
        Surface(tonalElevation = 2.dp) {
            Row(
                Modifier.fillMaxWidth().padding(SecuritySpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.xs),
            ) {
                if (chat.isNotEmpty()) {
                    IconButton(onClick = onClear) {
                        Icon(Icons.Outlined.DeleteSweep, stringResource(R.string.chat_new))
                    }
                }
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(2000) },
                    placeholder = { Text(stringResource(R.string.assistant_placeholder)) },
                    maxLines = 4,
                    modifier = Modifier.weight(1f).testTag("assistant_input"),
                )
                FilledIconButton(
                    onClick = {
                        onSend(draft)
                        draft = ""
                    },
                    enabled = draft.isNotBlank(),
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Send, stringResource(R.string.chat_send))
                }
            }
        }
    }
}

@Composable
private fun UserBubble(text: String) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        Surface(
            shape = RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.widthIn(max = 320.dp),
        ) {
            Text(
                text,
                Modifier.padding(SecuritySpacing.sm),
                color = MaterialTheme.colorScheme.onPrimary,
                maxLines = 10,
            )
        }
    }
}

@Composable
private fun ReplyBubble(turn: ChatTurn, onOpenDetails: (Assessment) -> Unit) {
    val reply = turn.reply ?: return
    Surface(
        shape = RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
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

/** Tappable starter question shown while the chat is empty. */
@Composable
private fun SuggestionRow(text: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(SecurityShapes.card),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
    ) {
        Row(
            Modifier.padding(horizontal = SecuritySpacing.md, vertical = SecuritySpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SecuritySpacing.sm),
        ) {
            IconWell(Icons.Outlined.ChatBubbleOutline, accentTint(AccentGradients.violet), size = 36.dp)
            Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Icon(
                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                null,
                Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

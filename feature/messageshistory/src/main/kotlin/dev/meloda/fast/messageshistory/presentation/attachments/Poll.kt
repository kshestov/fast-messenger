package dev.meloda.fast.messageshistory.presentation.attachments

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.meloda.fast.model.api.domain.VkPollDomain
import dev.meloda.fast.ui.R
import kotlin.math.roundToInt

/** What the polls of a chat need besides the messages they came in. */
@Immutable
data class PollsState(
    /** Polls loaded apart from the messages, after a vote or by a link, by [pollKey]. */
    val updated: Map<String, VkPollDomain> = emptyMap(),
    /** Polls whose vote is being sent, by [pollKey]. */
    val voting: Set<String> = emptySet(),
    /** False while messages are selected or edited: a tap belongs to the message then. */
    val isVotingEnabled: Boolean = false,
    /** Votes for the answers, or takes the vote back when there are none. */
    val onVote: (poll: VkPollDomain, answerIds: Set<Long>) -> Unit = { _, _ -> },
    /** Asks to load a poll that came as a link. */
    val onRequest: (VkPollDomain) -> Unit = {}
)

val LocalPolls = compositionLocalOf { PollsState() }

val VkPollDomain.pollKey: String get() = "${ownerId}_$id"

/** The poll behind a link to it, or null while it is not loaded or when it is another link. */
@Composable
internal fun pollByLink(url: String): VkPollDomain? {
    val link = remember(url) { VkPollDomain.fromLink(url) } ?: return null
    val polls = LocalPolls.current
    LaunchedEffect(link) { polls.onRequest(link) }
    return polls.updated[link.pollKey]
}

/**
 * The results are shown only after a vote, as VK does, or when there is no way to vote.
 * A tap on an answer always does something: votes, changes the vote or tells why it can't.
 */
@Composable
fun Poll(
    item: VkPollDomain,
    modifier: Modifier = Modifier,
    onLongClick: () -> Unit = {}
) {
    val polls = LocalPolls.current
    val poll = polls.updated[item.pollKey] ?: item
    val hasVoted = poll.votedIds.isNotEmpty()
    val isChoosing = !hasVoted && !poll.isClosed
    val isSending = item.pollKey in polls.voting

    var selectedIds by remember(poll) { mutableStateOf(emptySet<Long>()) }

    val context = LocalContext.current
    fun showToast(textResId: Int) {
        Toast.makeText(context, textResId, Toast.LENGTH_SHORT).show()
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = poll.question,
            fontSize = 17.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.Medium
        )
        Text(
            text = stringResource(
                when {
                    poll.isClosed -> R.string.poll_closed
                    poll.isAnonymous -> R.string.poll_anonymous
                    else -> R.string.poll_public
                }
            ),
            fontSize = 13.sp,
            lineHeight = 16.sp,
            color = LocalContentColor.current.copy(alpha = 0.7f)
        )

        poll.answers.forEach { answer ->
            PollAnswer(
                answer = answer,
                isChecked = answer.id in poll.votedIds || answer.id in selectedIds,
                showResult = !isChoosing || !poll.canVote,
                onClick = if (polls.isVotingEnabled) {
                    {
                        when {
                            isSending -> Unit
                            poll.isClosed -> showToast(R.string.poll_closed)
                            hasVoted && !poll.canUnvote -> showToast(R.string.poll_vote_final)
                            hasVoted && poll.isMultiple -> showToast(R.string.poll_unvote_first)
                            answer.id in poll.votedIds -> Unit
                            // Even if VK said that the vote is closed for the user: its answer
                            // to the vote tells the reason
                            !poll.isMultiple -> polls.onVote(poll, setOf(answer.id))
                            answer.id in selectedIds -> selectedIds -= answer.id
                            else -> selectedIds += answer.id
                        }
                    }
                } else null,
                onLongClick = onLongClick
            )
        }

        if (isSending) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = pluralStringResource(R.plurals.poll_votes, poll.votes, poll.votes),
                fontSize = 13.sp,
                color = LocalContentColor.current.copy(alpha = 0.7f)
            )

            if (isChoosing && poll.isMultiple) {
                TextButton(
                    onClick = { polls.onVote(poll, selectedIds) },
                    enabled = polls.isVotingEnabled && !isSending && selectedIds.isNotEmpty()
                ) {
                    Text(text = stringResource(R.string.poll_vote))
                }
            } else if (hasVoted && poll.canUnvote && !poll.isClosed) {
                TextButton(
                    onClick = { polls.onVote(poll, emptySet()) },
                    enabled = polls.isVotingEnabled && !isSending
                ) {
                    Text(text = stringResource(R.string.poll_unvote))
                }
            }
        }
    }
}

@Composable
private fun PollAnswer(
    answer: VkPollDomain.Answer,
    isChecked: Boolean,
    showResult: Boolean,
    onClick: (() -> Unit)?,
    onLongClick: () -> Unit
) {
    val fillColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
    val fraction = if (showResult) (answer.percent / 100).toFloat().coerceIn(0f, 1f) else 0f

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
            .drawBehind {
                drawRect(fillColor, size = Size(size.width * fraction, size.height))
            }
            .then(
                if (onClick != null) {
                    Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
                } else Modifier
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = answer.text,
            modifier = Modifier.weight(1f),
            fontSize = 15.sp,
            lineHeight = 18.sp
        )
        if (isChecked) {
            Box(modifier = Modifier.size(18.dp)) {
                Icon(
                    painter = painterResource(R.drawable.ic_check_round_24),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
        if (showResult) {
            Text(
                text = "${answer.percent.roundToInt()}%",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

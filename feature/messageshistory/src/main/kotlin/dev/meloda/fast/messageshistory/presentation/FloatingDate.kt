package dev.meloda.fast.messageshistory.presentation

import java.util.TimeZone
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import android.content.res.Resources
import android.text.format.DateFormat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.meloda.fast.common.ImmutableList
import dev.meloda.fast.ui.model.vk.MessageUiItem
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar

private const val VISIBLE_AFTER_SCROLL_MILLIS = 1500L
private const val MILLIS_IN_DAY = 24 * 60 * 60 * 1000L

/** The day a message was sent, as a number of days that grows by one every midnight here. */
private fun MessageUiItem.localDay(): Long {
    val millis = sentAtSeconds * 1000L
    return Math.floorDiv(millis + TimeZone.getDefault().getOffset(millis), MILLIS_IN_DAY)
}

/**
 * Ids of the messages that open a day, they have the date above them. The oldest loaded
 * message has it only when it [isHistoryComplete], as others of its day may come later.
 */
internal fun ImmutableList<MessageUiItem>.firstOfDayIds(isHistoryComplete: Boolean): Set<Long> =
    buildSet {
        values.forEachIndexed { index, message ->
            if (message.sentAtSeconds <= 0) return@forEachIndexed
            val older = values.getOrNull(index + 1)
            val isFirst =
                if (older == null) isHistoryComplete else older.localDay() != message.localDay()
            if (isFirst) add(message.id)
        }
    }

/** The date between the messages of different days, and the same over the chat. */
@Composable
internal fun DateChip(sentAtSeconds: Int, modifier: Modifier = Modifier) {
    val resources = LocalContext.current.resources
    Text(
        text = remember(sentAtSeconds, resources) {
            formatDay(resources, sentAtSeconds * 1000L, System.currentTimeMillis())
        },
        modifier = modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceColorAtElevation(8.dp))
            .padding(horizontal = 10.dp, vertical = 3.dp),
        color = MaterialTheme.colorScheme.onSurface,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Medium
    )
}

/** The day of the topmost message on the screen, shown while the chat is scrolled. */
@Composable
internal fun FloatingDate(
    uiMessages: ImmutableList<MessageUiItem>,
    listState: LazyListState,
    firstOfDayIds: Set<Long>,
    /** Height of what covers the top of the list. */
    topCoverPx: Int,
    modifier: Modifier = Modifier
) {
    val currentMessages by rememberUpdatedState(uiMessages)
    val currentTopCoverPx by rememberUpdatedState(topCoverPx)
    val currentFirstOfDayIds by rememberUpdatedState(firstOfDayIds)

    val sentAtSeconds by remember(listState) {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            // With reverseLayout offsets count from the bottom; item 0 is the spacer there
            val visibleFrom = layoutInfo.viewportSize.height - currentTopCoverPx
            val topItem = layoutInfo.visibleItemsInfo
                .lastOrNull { it.index in 1..currentMessages.size && it.offset < visibleFrom }
            val message = topItem?.let { currentMessages.getOrNull(it.index - 1) }

            when {
                message == null -> 0
                // Its own date is in sight
                message.id in currentFirstOfDayIds &&
                        topItem.offset + topItem.size <= visibleFrom -> 0

                else -> message.sentAtSeconds
            }
        }
    }

    var isVisible by remember { mutableStateOf(false) }
    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) {
            isVisible = true
        } else {
            delay(VISIBLE_AFTER_SCROLL_MILLIS)
            isVisible = false
        }
    }

    AnimatedVisibility(
        visible = isVisible && sentAtSeconds > 0,
        modifier = modifier,
        enter = fadeIn(),
        exit = fadeOut()
    ) {
        // It keeps the last date while it fades out
        var shownSeconds by remember { mutableIntStateOf(sentAtSeconds) }
        if (sentAtSeconds > 0) shownSeconds = sentAtSeconds
        DateChip(sentAtSeconds = shownSeconds)
    }
}

/** The day and the month, and also the year if it is not this one. */
internal fun formatDay(resources: Resources, timeMillis: Long, nowMillis: Long): String {
    val day = Calendar.getInstance().apply { timeInMillis = timeMillis }
    val now = Calendar.getInstance().apply { timeInMillis = nowMillis }

    val locale = resources.configuration.locales[0]
    val skeleton = if (day[Calendar.YEAR] == now[Calendar.YEAR]) "dMMMM" else "dMMMMyyyy"
    return SimpleDateFormat(DateFormat.getBestDateTimePattern(locale, skeleton), locale)
        .format(day.time)
}

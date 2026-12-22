package dev.meloda.fast.settings.presentation.item

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp

/** 16 for the title of a settings item, the same as a name in the chat and friends lists. */
@Composable
internal fun itemTitleStyle(): TextStyle =
    MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp, lineHeight = 22.sp)

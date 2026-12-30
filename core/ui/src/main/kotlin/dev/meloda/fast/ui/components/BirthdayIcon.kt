package dev.meloda.fast.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.meloda.fast.ui.R

/** Stands next to the name of someone who has a birthday today. */
@Composable
fun BirthdayIcon(modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.ic_birthday_cake),
        contentDescription = stringResource(R.string.birthday_today),
        modifier = modifier.size(20.dp)
    )
}

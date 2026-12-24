package dev.meloda.fast.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.meloda.fast.ui.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Every link that leaves the app goes through here: the user confirms it in
 * [ExternalLinkDialogHost] before a browser or another app opens.
 */
object ExternalLinks {

    @Immutable
    data class Request(
        val url: String,
        /** Opened instead when no app handles [url], such as a web map for a geo: link. */
        val fallbackUrl: String? = null
    )

    private val pending = MutableStateFlow<Request?>(null)
    val pendingFlow: StateFlow<Request?> get() = pending.asStateFlow()

    fun open(url: String, fallbackUrl: String? = null) {
        pending.value = Request(url, fallbackUrl)
    }

    internal fun dismiss() {
        pending.value = null
    }

    internal fun launch(context: Context, request: Request) {
        try {
            context.startActivity(view(request.url))
        } catch (_: ActivityNotFoundException) {
            val fallback = request.fallbackUrl ?: return
            try {
                context.startActivity(view(fallback))
            } catch (_: ActivityNotFoundException) {
                // Nothing on the phone can open it
            }
        }
    }

    private fun view(url: String) = Intent(Intent.ACTION_VIEW, url.toUri())
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}

/** Asks whether to follow the link [ExternalLinks.open] was called with. Place once at the root. */
@Composable
fun ExternalLinkDialogHost() {
    val context = LocalContext.current
    val request by ExternalLinks.pendingFlow.collectAsStateWithLifecycle()
    val current = request ?: return

    MaterialDialog(
        onDismissRequest = ExternalLinks::dismiss,
        title = stringResource(R.string.external_link_title),
        text = current.url,
        confirmText = stringResource(R.string.external_link_open),
        confirmAction = {
            ExternalLinks.dismiss()
            ExternalLinks.launch(context, current)
        },
        cancelText = stringResource(R.string.cancel),
        cancelAction = ExternalLinks::dismiss
    )
}

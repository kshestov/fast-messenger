package dev.meloda.fast.model.api.data

import android.net.Uri

/**
 * The same file on VK's failover host. The main host checks that the request comes from
 * the IP that called the API, which breaks on mobile networks; the failover host does not.
 */
internal fun failoverUrl(url: String?, failoverHost: String?): String? =
    if (url != null && failoverHost != null) {
        Uri.parse(url).buildUpon().authority(failoverHost).build().toString()
    } else {
        null
    }

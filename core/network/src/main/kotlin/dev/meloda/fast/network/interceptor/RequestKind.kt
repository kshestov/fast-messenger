package dev.meloda.fast.network.interceptor

import dev.meloda.fast.common.AppConstants
import okhttp3.Request

/** A call to the VK API methods, the only place the access token belongs. */
fun Request.isVkApiRequest(): Boolean = url.toString().startsWith(AppConstants.URL_API)

/** A file upload to a VK upload server (the URL comes from *.getMessagesUploadServer). */
fun Request.isVkUploadRequest(): Boolean =
    url.host.startsWith("pu.") || url.encodedPath.endsWith("/upload.php")

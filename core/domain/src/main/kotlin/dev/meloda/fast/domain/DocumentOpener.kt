package dev.meloda.fast.domain

import android.content.Context
import android.content.Intent
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.core.content.FileProvider
import dev.meloda.fast.common.CacheBudget
import dev.meloda.fast.model.api.domain.VkFileDomain
import dev.meloda.fast.ui.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

/** Downloads documents from messages and opens them in other apps. */
class DocumentOpener(private val context: Context) {

    /** Owner and id: an id alone is unique only within its owner. */
    private val downloadingFiles = ConcurrentHashMap.newKeySet<Pair<Long, Long>>()

    /** A second tap while the document is being downloaded does nothing. */
    suspend fun open(file: VkFileDomain) = withContext(Dispatchers.Main) {
        val key = file.ownerId to file.id
        if (!downloadingFiles.add(key)) return@withContext

        try {
            val target = targetFor(file)
            if (withContext(Dispatchers.IO) { isDownloaded(target, file) }) {
                // Opened again: the cache limit removes the oldest documents first.
                target.setLastModified(System.currentTimeMillis())
            } else {
                showToast(R.string.file_downloading)
                withContext(Dispatchers.IO) { download(file, target) }
            }
            show(target, file)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            showToast(R.string.file_download_failed)
        } finally {
            downloadingFiles.remove(key)
        }
    }

    private fun targetFor(file: VkFileDomain): File {
        val safeTitle = file.title.replace(Regex("[\\\\/:*?\"<>|]"), "_").take(100)
        val name = if (safeTitle.endsWith(".${file.ext}", ignoreCase = true)) safeTitle
        else "$safeTitle.${file.ext}"

        return File(File(context.cacheDir, "documents"), "${file.ownerId}_${file.id}_$name")
    }

    private fun isDownloaded(target: File, file: VkFileDomain): Boolean =
        target.length() > 0 && (file.size <= 0 || target.length() == file.size.toLong())

    /** VK document URLs redirect to the storage server and need no token. */
    private fun download(file: VkFileDomain, target: File) {
        target.parentFile?.mkdirs()

        val partial = File(target.parentFile, "${target.name}.part")
        val connection = URL(file.url).openConnection() as HttpURLConnection
        try {
            connection.instanceFollowRedirects = true
            connection.connectTimeout = 20_000
            connection.readTimeout = 30_000
            if (connection.responseCode !in 200..299) error("HTTP ${connection.responseCode}")
            connection.inputStream.use { input ->
                FileOutputStream(partial).use { output -> input.copyTo(output) }
            }
        } finally {
            connection.disconnect()
        }

        if (!partial.renameTo(target)) error("Cannot save ${target.name}")
        CacheBudget.trim(context)
    }

    private fun show(local: File, file: VkFileDomain) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", local)
        val mimeType = MimeTypeMap.getSingleton()
            .getMimeTypeFromExtension(file.ext.lowercase())
            ?: "application/octet-stream"

        val view = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, mimeType)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        val chooser = Intent.createChooser(view, file.title)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        try {
            context.startActivity(chooser)
        } catch (_: Exception) {
            showToast(R.string.file_no_app_to_open)
        }
    }

    private fun showToast(textResId: Int) {
        Toast.makeText(context, textResId, Toast.LENGTH_SHORT).show()
    }
}

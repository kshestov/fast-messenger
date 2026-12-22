package dev.meloda.fast.common

import android.content.Context
import java.io.File

/**
 * One size limit for everything the app keeps as cache: pictures, downloaded
 * documents, files being uploaded and the message database together.
 *
 * Pictures get whatever the rest leaves, and Coil drops its oldest ones
 * itself. When the total is still over the limit, the oldest documents and
 * upload copies go first.
 */
object CacheBudget {

    const val TOTAL_BYTES = 5L * 1024 * 1024 * 1024

    /** Pictures always keep at least this much, even when documents fill the rest. */
    private const val MIN_IMAGE_BYTES = 256L * 1024 * 1024

    private const val CACHE_DATABASE = "cache"

    fun imageCacheDir(context: Context): File = File(context.cacheDir, "image_cache")

    /** The picture cache size left after documents, uploads and the database. */
    fun imageCacheLimit(context: Context): Long =
        (TOTAL_BYTES - databaseBytes(context) - looseFiles(context).sumOf(File::length))
            .coerceAtLeast(MIN_IMAGE_BYTES)

    /** Deletes the oldest documents and upload copies until the total fits. */
    @Synchronized
    fun trim(context: Context) {
        val files = looseFiles(context).sortedBy(File::lastModified)

        var total = databaseBytes(context) +
                directoryBytes(imageCacheDir(context)) +
                files.sumOf(File::length)

        for (file in files) {
            if (total <= TOTAL_BYTES) break
            val length = file.length()
            if (file.delete()) total -= length
        }
    }

    private fun looseFiles(context: Context): List<File> =
        listOf("documents", "uploads").flatMap { name ->
            File(context.cacheDir, name).walkTopDown().filter(File::isFile).toList()
        }

    private fun databaseBytes(context: Context): Long {
        val database = context.getDatabasePath(CACHE_DATABASE)
        return database.parentFile
            ?.listFiles { file ->
                file.name == CACHE_DATABASE || file.name.startsWith("$CACHE_DATABASE-")
            }
            ?.sumOf(File::length)
            ?: 0L
    }

    private fun directoryBytes(directory: File): Long =
        directory.walkTopDown().filter(File::isFile).sumOf(File::length)
}

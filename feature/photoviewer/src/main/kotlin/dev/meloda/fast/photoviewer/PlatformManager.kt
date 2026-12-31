package dev.meloda.fast.photoviewer

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContentValues
import android.content.Intent
import android.graphics.BitmapFactory
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.core.content.FileProvider
import dev.meloda.fast.logger.FastLogger
import dev.meloda.fast.ui.R
import java.io.File

interface PlatformManager {
    fun shareFile(filePath: String): Boolean
    fun copyFile(filePath: String, label: String = ""): Boolean
    fun copyString(string: String, label: String = ""): Boolean
    fun saveImageToGallery(bytes: ByteArray, name: String): Boolean
    fun showToast(@StringRes resId: Int)
}

class PlatformManagerImpl(
    private val context: Context,
    private val logger: FastLogger,
    private val clipboardManager: ClipboardManager
) : PlatformManager {

    /** Folder in Pictures for images saved from the app. */
    private val galleryFolder get() = context.getString(R.string.app_name)

    override fun shareFile(filePath: String): Boolean {
        return try {
            val imageFile = File(filePath)
            val applicationContext = context.applicationContext

            val uri = FileProvider.getUriForFile(
                applicationContext,
                "${applicationContext.packageName}.provider",
                imageFile
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newRawUri(null, uri)
            }

            val chooserIntent = Intent.createChooser(intent, "Share via...")
            chooserIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            chooserIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

            applicationContext.startActivity(chooserIntent)
            true
        } catch (e: Exception) {
            logger.error(PlatformManager::class, "Error share file: $filePath", e)
            false
        }
    }

    override fun copyFile(filePath: String, label: String): Boolean {
        return try {
            val file = File(filePath)
            val applicationContext = context.applicationContext

            val uri = FileProvider.getUriForFile(
                applicationContext,
                "${applicationContext.packageName}.provider",
                file
            )

            val clip = ClipData.newUri(applicationContext.contentResolver, label, uri)
            clipboardManager.setPrimaryClip(clip)
            true
        } catch (e: Exception) {
            logger.error(PlatformManager::class, "Error copy file: $filePath", e)
            false
        }
    }

    override fun saveImageToGallery(bytes: ByteArray, name: String): Boolean {
        val mimeType = BitmapFactory.Options()
            .apply { inJustDecodeBounds = true }
            .also { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, it) }
            .outMimeType ?: "image/jpeg"
        val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType) ?: "jpg"
        val fileName = "$name.$extension"

        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, mimeType)
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_PICTURES}/$galleryFolder"
                    )
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val uri = resolver.insert(
                    MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),
                    values
                ) ?: return false

                try {
                    resolver.openOutputStream(uri)?.use { it.write(bytes) }
                        ?: error("No output stream for $uri")
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                } catch (e: Exception) {
                    resolver.delete(uri, null, null)
                    throw e
                }
            } else {
                // Before Android 10 the app writes the file itself, with the storage permission
                @Suppress("DEPRECATION")
                val dir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                    galleryFolder
                )
                check(dir.exists() || dir.mkdirs()) { "Could not create $dir" }
                val file = File(dir, fileName)
                file.writeBytes(bytes)
                MediaScannerConnection.scanFile(
                    context, arrayOf(file.absolutePath), arrayOf(mimeType), null
                )
            }
            true
        } catch (e: Exception) {
            logger.error(PlatformManager::class, "Error saving image: $fileName", e)
            false
        }
    }

    override fun showToast(@StringRes resId: Int) {
        Toast.makeText(context.applicationContext, resId, Toast.LENGTH_SHORT).show()
    }

    override fun copyString(string: String, label: String): Boolean {
        return try {
            clipboardManager.setPrimaryClip(ClipData.newPlainText(label, string))
            true
        } catch (e: Exception) {
            logger.error(PlatformManager::class, "Error copy string: $string", e)
            false
        }
    }
}

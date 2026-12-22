package io.github.gustavlindberg99.files.utils

import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Log
import com.github.gustavlindberg99.androidsuspendutils.useWithContext
import io.github.gustavlindberg99.files.file.FileOrFolder
import kotlinx.coroutines.Dispatchers
import org.apache.commons.io.FileUtils
import java.io.File

/**
 * Gets a [FileOrFolder] object from a URI from when another app tries to open a file with this app.
 *
 * @param context   The context to use.
 * @param uri       The URI provided by the other app.
 *
 * @return The [FileOrFolder] object, or null if opening the file failed. The returned value will point to the actual file that was opened if possible, but if that's not possible (e.g. for downloaded files), it will point to a temporary file.
 */
public suspend fun uriToFile(context: Context, uri: Uri): FileOrFolder? {
    // If the absolute path is available, use the real file
    val absolutePath = getAbsolutePathFromUri(context, uri)
    if (absolutePath != null) {
        return FileOrFolder.fromPath(absolutePath)
    }

    // Otherwise create a temporary file
    val fileName = getFileNameFromUri(context, uri) ?: "openedFile"
    return try {
        context.contentResolver.openInputStream(uri).useWithContext(Dispatchers.IO) { inputStream ->
            val tempFile = File.createTempFile(
                fileName,
                "." + fileName.split(".").last(),
                context.cacheDir
            )
            FileUtils.copyInputStreamToFile(inputStream, tempFile)
            return@useWithContext FileOrFolder.fromPath(tempFile.absolutePath)
        }
    }
    catch (e: Exception) {
        Log.w("uriToFile", e.message, e)
        null
    }
}

/**
 * Gets the path of a file from a URI provided by another app.
 *
 * @param context   The context to use.
 * @param uri       The URI provided by the other app.
 *
 * @return The absolute path of the file, or null if it's not available (e.g. for downloads).
 */
private fun getAbsolutePathFromUri(context: Context, uri: Uri): String? {
    if (uri.scheme == "file") {
        return uri.path
    }
    if (uri.scheme == "content") {
        val projection = arrayOf(MediaStore.MediaColumns.DATA)
        try {
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val columnIndex = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
                    if (columnIndex != -1) {
                        val path = cursor.getString(columnIndex)
                        if (!path.isNullOrEmpty() && File(path).exists()) {
                            return path
                        }
                    }
                }
            }
        }
        catch (e: Exception) {
            Log.w("getRealPathFromUri", e.message, e)
            return null
        }
    }
    return null
}

/**
 * Gets the name of a file from a URI provided by another app.
 *
 * @param context   The context to use.
 * @param uri       The URI provided by the other app.
 *
 * @return The name of the file, or null if it's not available.
 */
public fun getFileNameFromUri(context: Context, uri: Uri?): String? {
    if (uri?.scheme == "content") {
        val projection = arrayOf(OpenableColumns.DISPLAY_NAME)
        try {
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val columnIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (columnIndex != -1) {
                        return cursor.getString(columnIndex)
                    }
                }
            }
        }
        catch (e: Exception) {
            Log.w("getFileNameFromUri", e.message, e)
            return null
        }
    }
    return uri?.path?.split("/")?.lastOrNull()
}
package io.github.gustavlindberg99.files.activity

import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import com.github.gustavlindberg99.androidsuspendutils.launch
import com.github.gustavlindberg99.androidsuspendutils.withContext
import io.github.gustavlindberg99.files.R
import io.github.gustavlindberg99.files.preferences.FileType
import io.github.gustavlindberg99.files.utils.getFileNameFromUri
import kotlinx.coroutines.NonCancellable
import org.apache.commons.validator.routines.UrlValidator
import java.io.File
import java.io.IOException
import java.io.InputStream

/**
 * An activity that allows saving a given file. Can be opened with another app's "open with" or "share" functionality.
 */
class SaveAsActivity : BrowseActivity() {
    private lateinit var _inputStream: InputStream
    private var _uri: Uri? = null
    private var _fileType: FileType? = null

    protected override val finishButtonText = R.string.save

    protected override val fileTypeInputItems by lazy {
        val fileType = this._fileType
        if (fileType == null) listOf()
        else listOf(fileType.description to listOf(fileType))
    }

    protected override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Suppress deprecation warnings because getParcelableExtra is deprecated but the new way isn't available until API level 33
        val uri: Uri? = this.intent.data
            ?: @Suppress("DEPRECATION") this.intent.getParcelableExtra(Intent.EXTRA_STREAM)
        val text: String? = this.intent.getStringExtra("android.intent.extra.TEXT")
        val title: String? = this.intent.getStringExtra("android.intent.extra.TITLE")
        val inputStream =
            if (uri == null) null
            else try {
                this.contentResolver.openInputStream(uri)
            }
            catch (e: Exception) {
                // A common bug in apps is that they request to open a file without giving the receiving app permissions to do so
                Log.e(this.javaClass.name, e.message, e)
                Toast.makeText(this, R.string.saveAsOpenFailed, Toast.LENGTH_LONG).show()
                return
            }

        if (uri != null && inputStream != null) {
            // If the URI was provided, it's a URI to the file that should be saved.
            this._uri = uri
            this._inputStream = inputStream
            val fileName: String = getFileNameFromUri(this, uri)
                ?: title
                ?: this.getString(R.string.file)
            val extension =
                if (fileName.contains(".")) fileName.split(".").last()
                else MimeTypeMap.getSingleton()
                    .getExtensionFromMimeType(this.contentResolver.getType(uri)) ?: ""
            this._fileType = if (extension == "") null else FileType(extension)
            val baseName = fileName.removeSuffix(".$extension")
            this.setFileNameInputText(baseName)
        }
        else if (text != null && UrlValidator.getInstance().isValid(text)) {
            // If the text was provided and corresponds to a valid URL, we're saving an internet shortcut that was obtained by sharing a web page.
            this._uri = null
            this._inputStream = "[InternetShortcut]\nURL=$text".byteInputStream()
            this._fileType = FileType("url")
            this.setFileNameInputText(this.getString(R.string.createNew) + " " + this.getString(R.string.internetShortcut))
        }
        else {
            Toast.makeText(this, R.string.saveAsFileMissing, Toast.LENGTH_SHORT).show()
            this.finish()
        }
    }

    protected override fun finishButtonListener(fileBaseName: String) {
        val selectedType: FileType? = this.selectedFileTypes()?.first()
        val fileName =
            if (selectedType == null || fileBaseName.endsWith("." + selectedType.extension)) fileBaseName
            else fileBaseName + "." + selectedType.extension
        val destinationFile = File(this.currentFolder().absolutePath() + "/" + fileName)
        if (fileName.isEmpty() || fileName.contains("/")) {
            Toast.makeText(
                this,
                if (fileName.isEmpty()) R.string.emptyNotAllowed
                else R.string.slashNotAllowed,
                Toast.LENGTH_LONG
            ).show()
        }
        else if (destinationFile.isFile) {
            AlertDialog.Builder(this)
                .setTitle(R.string.saveAs)
                .setMessage(R.string.overwriteConfirmation)
                .setPositiveButton(R.string.yes, { _, _ -> this.saveFile(fileName) })
                .setNegativeButton(R.string.no, { _, _ -> })
                .show()
        }
        else if (destinationFile.isDirectory) {
            Toast.makeText(
                this,
                this.getString(R.string.entryBothFileAndDirectory, fileName),
                Toast.LENGTH_LONG
            ).show()
        }
        else {
            this.saveFile(fileName)
        }
    }

    /**
     * Saves the file opened by this activity to the given file. If the file already exists, overwrites it without asking for confirmation.
     *
     * @param fileName  The name of the file to save, including the extension but excluding the complete path (which folder it should be saved in is deduced from which folder is currently open).
     */
    private fun saveFile(fileName: String) = this.lifecycleScope.launch {
        try {
            withContext(NonCancellable) {
                this.currentFolder().writeInputStreamToFile(this._inputStream, fileName)
            }
        }
        catch (e: IOException) {
            Log.w(this.javaClass.name, e.message, e)
            Toast.makeText(this, R.string.failedToSave, Toast.LENGTH_LONG).show()
        }
        this.finish()
    }
}
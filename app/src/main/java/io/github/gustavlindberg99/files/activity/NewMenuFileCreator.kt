package io.github.gustavlindberg99.files.activity

import android.widget.Toast
import io.github.gustavlindberg99.files.R
import io.github.gustavlindberg99.files.file.FileOrFolder
import io.github.gustavlindberg99.files.file.GeneralFile
import io.github.gustavlindberg99.files.file.UrlFile
import io.github.gustavlindberg99.files.utils.writeIniFile
import io.github.gustavlindberg99.files.preferences.FileType
import java.io.File
import java.io.IOException

/**
 * Class that allows creating files from the New menu.
 *
 * @param _activity The activity to refresh when the files are created.
 */
class NewMenuFileCreator(private val _activity: FileExplorerActivity) {
    /**
     * Creates a file of the given type and prompts the user for the file name (done in copyFile). If the file type is a shortcut, first prompts the user for a target.
     *
     * @param fileType  The file type to create. If null, creates a directory.
     */
    public suspend fun createFile(fileType: FileType?) {
        if (fileType == null) {
            this.copyOrCreateEmpty(null, null)
        }
        else if (fileType.extension == "url") {
            val url =
                this._activity.showInputDialog(App.context.getString(R.string.enterUrl), "", true)
            if (url != null) {
                this.createUrlFile(url)
            }
        }
        else {
            val fileToCopy = FileOrFolder.fromPath(
                App.context.getExternalFilesDir(null)
                    ?.resolve("newmenu/${fileType.extension}.${fileType.extension}")
                    ?.absolutePath
                    ?: "/"    // If the path couldn't be found, use something that guaranteed to not be a file
            ) as? GeneralFile
            this.copyOrCreateEmpty(fileType, fileToCopy)
        }
    }

    /**
     * Allows to create a URL file from the New menu after the user has been prompted for a target URL. Prepares the URL file then calls createFileFromNewMenu.
     */
    private suspend fun createUrlFile(url: String) {
        val urlIniContent = mapOf("InternetShortcut" to mapOf("URL" to url))
        try {
            val tempFile = File.createTempFile(
                "newInternetShortcut",
                ".url",
                App.cacheDir
            )
            writeIniFile(tempFile.absolutePath, urlIniContent)
            val fileToCopy = FileOrFolder.fromPath(tempFile.absolutePath) as? UrlFile
                ?: throw IOException()
            this.copyOrCreateEmpty(FileType("url"), fileToCopy)
        }
        catch (e: IOException) {
            Toast.makeText(
                this._activity,
                String.format(
                    this._activity.getString(R.string.couldNotCreate),
                    "",
                    e.message ?: this._activity.getString(R.string.unknownError)
                ),
                Toast.LENGTH_LONG
            ).show()
        }
    }

    /**
     * Prompts the user for which name they want to use, and if they submit, creates the file or directory (if they cancel, doesn't create anything).
     *
     * @param fileType      The file type to create. If null, creates a directory.
     * @param fileToCopy    If the newly created file should have contents by default, the file that contains that contents, otherwise null.
     */
    private suspend fun copyOrCreateEmpty(fileType: FileType?, fileToCopy: GeneralFile?) {
        val newTypeText =
            this._activity.getString(R.string.createNew) + " " +
                (fileType?.description ?: this._activity.getString(R.string.folder))
        val name = this._activity.showInputDialog(newTypeText, newTypeText, false)
        if (name != null) {
            // Create the file or directory
            val extension = if (fileType != null) ".${fileType.extension}" else ""
            val absolutePath =
                this._activity.currentFolder().absolutePath() + "/" + name + extension
            try {
                if (name.contains("/")) {
                    throw IOException(this._activity.getString(R.string.slashNotAllowed))
                }
                if (FileOrFolder.fromPath(absolutePath) != null) {
                    throw IOException(this._activity.getString(R.string.fileAlreadyExists))
                }
                if (fileType == null) {
                    this._activity.currentFolder().createEmptyDirectory(name)
                }
                else {
                    if (fileToCopy != null) {
                        fileToCopy.copyTo(absolutePath)
                    }
                    else {
                        this._activity.currentFolder().createEmptyFile(name)
                    }
                }

                // Show the newly created file in the activity
                this._activity.refresh()
            }
            catch (e: IOException) {
                Toast.makeText(
                    this._activity,
                    String.format(
                        this._activity.getString(R.string.couldNotCreate),
                        name,
                        e.message ?: this._activity.getString(R.string.unknownError)
                    ),
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }
}
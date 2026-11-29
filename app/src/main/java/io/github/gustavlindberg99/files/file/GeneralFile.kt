package io.github.gustavlindberg99.files.file

import android.app.Activity
import android.content.ComponentName
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.widget.Toast
import io.github.gustavlindberg99.files.preferences.FileType
import io.github.gustavlindberg99.files.activity.OpenWithTrigger
import io.github.gustavlindberg99.files.preferences.Preferences
import io.github.gustavlindberg99.files.R
import io.github.gustavlindberg99.files.activity.FileExplorerActivity
import io.github.gustavlindberg99.files.filesystem.ArchiveFileSystem
import io.github.gustavlindberg99.files.filesystem.FileSystem
import io.github.gustavlindberg99.files.filesystem.LocalFileSystem
import io.github.gustavlindberg99.files.preferences.openFileIntent
import java.io.File
import java.io.IOException
import java.io.InputStream

/**
 * Represents any file (but not directories).
 *
 * @param _fileSystem   The file system that this file is in.
 * @param _relativePath The path of this file relative to the root of the file system.
 */
open class GeneralFile(
    private val _fileSystem: FileSystem,
    private val _relativePath: String
) : FileWithFileSystem(_fileSystem, _relativePath) {
    public override fun baseName(): String {
        if (Preferences.showFileExtensions || this.fileType().alwaysShowExt) {
            return this.name()
        }
        else {
            return File(this.absolutePath()).nameWithoutExtension.ifEmpty { this.name() }
        }
    }

    public override fun extension(): String {
        return File(this.absolutePath()).extension.lowercase()
    }

    public override fun typeName(): String {
        return this.fileType().description
    }

    public override fun hidden(): Boolean {
        return (this.name().startsWith(".") || this.name() == "desktop.ini")
            && this._fileSystem.supportsHiddenFiles()
    }

    public override fun icon(): Drawable {
        return this.fileType().drawable()
    }

    public override fun open(activity: FileExplorerActivity) {
        val file = try {
            this.fileObject()
        }
        catch (e: IOException) {
            Toast.makeText(
                activity,
                String.format(
                    activity.getString(R.string.couldNotOpen),
                    e.message ?: activity.getString(R.string.unknownError)
                ),
                Toast.LENGTH_LONG
            ).show()
            return
        }
        val intent = openFileIntent(file, editable = this._fileSystem is LocalFileSystem)
        activity.startActivity(intent)
    }

    public override suspend fun copyTo(absoluteDestinationPath: String) {
        val destinationFileSystem = FileSystem.fromPath(absoluteDestinationPath)
        val relativeDestinationPath = destinationFileSystem.getRelativePath(absoluteDestinationPath)
        this.inputStream().use { destinationFileSystem.writeToFile(it to relativeDestinationPath) }
    }

    /**
     * Shows a dialog to allow the user to select which app to open this file with.
     *
     * @param activity  The activity to use to launch the intent.
     */
    public fun showOpenWithDialog(activity: Activity) {
        val file = try {
            this.fileObject()
        }
        catch (e: IOException) {
            Toast.makeText(
                activity,
                String.format(
                    activity.getString(R.string.couldNotOpen),
                    e.message ?: activity.getString(R.string.unknownError)
                ),
                Toast.LENGTH_LONG
            ).show()
            return
        }
        val componentName = ComponentName(activity, OpenWithTrigger::class.java)
        activity.packageManager.setComponentEnabledSetting(
            componentName,
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP
        )
        val intent = openFileIntent(file, editable = this._fileSystem is LocalFileSystem)
        activity.startActivity(intent)
        activity.packageManager.setComponentEnabledSetting(
            componentName,
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP
        )
    }

    /**
     * Gets the file's size.
     *
     * @return The file's size in bytes.
     */
    public fun size(): Long {
        return this._fileSystem.fileSize(this._relativePath)
    }

    /**
     * Gets the compressed size of this file if it's in an archive.
     *
     * @return The compressed size of this file, or null if it's not in an archive or if this information is unavailable.
     */
    public fun compressedSize(): Long? {
        if (this._fileSystem is ArchiveFileSystem<*>) {
            return this._fileSystem.compressedFileSize(this._relativePath)
        }
        else {
            return null
        }
    }

    /**
     * Gets the information about this file's type.
     *
     * @return The information about this file's type.
     */
    public fun fileType(): FileType {
        return FileType(this.extension())
    }

    /**
     * Gets the [java.io.File] object corresponding to the given file.
     *
     * @return The File object.
     *
     * @throws java.io.IOException if opening the file failed.
     */
    public fun fileObject(): File {
        return this._fileSystem.fileObjectFromPath(this._relativePath)
    }

    /**
     * Creates an input stream with the contents of this file.
     *
     * @return An input stream with the contents of this file.
     *
     * @throws IOException if an I/O error occurs when reading or writing.
     */
    public fun inputStream(): InputStream {
        return this._fileSystem.inputStreamFromPath(this._relativePath)
    }

    /**
     * Overwrites this file with the given input stream.
     *
     * @param inputStream   The input stream to write to this file.
     *
     * @throws IOException if an I/O error occurs when writing.
     */
    public suspend fun overwriteWith(inputStream: InputStream) {
        this._fileSystem.writeToFile(inputStream to this._relativePath)
    }
}
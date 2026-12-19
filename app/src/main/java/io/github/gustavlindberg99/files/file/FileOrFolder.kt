package io.github.gustavlindberg99.files.file

import android.graphics.drawable.Drawable
import io.github.gustavlindberg99.files.activity.FileExplorerActivity
import io.github.gustavlindberg99.files.filesystem.FileSystem
import java.io.IOException
import java.nio.file.attribute.FileTime

/**
 * Represents any file or folder.
 */
interface FileOrFolder {
    public abstract override fun equals(other: Any?): Boolean
    public abstract override fun hashCode(): Int
    public abstract override fun toString(): String

    /**
     * Gets the absolute path of the file or folder.
     *
     * @return The absolute path of the file or folder.
     */
    public fun absolutePath(): String

    /**
     * Gets the name of this file or folder as should be displayed if extensions should be shown.
     *
     * @return The name of this file or folder.
     */
    public fun name(): String

    /**
     * Gets the name of this file or folder taking into account the "hide file extensions" setting.
     *
     * @return The name without the extension for files, the complete name (but not the path) for folders.
     */
    public fun baseName(): String

    /**
     * Gets the extension of this file.
     *
     * @return The extension if it's a file, or an empty string if it's a folder.
     */
    public fun extension(): String

    /**
     * The file type as a human-readable string.
     *
     * @return The file type as a human-readable string.
     */
    public fun typeName(): String

    /**
     * Checks whether the file or folder is hidden.
     *
     * @return True if it's hidden, false if it isn't.
     */
    public fun hidden(): Boolean

    /**
     * Gets the icon of the current file or folder.
     *
     * @return The icon of the current file or folder.
     */
    public fun icon(): Drawable

    /**
     * Opens this file or folder, either in this app or in another app depending on the file type.
     *
     * @param activity  The activity to open it in if it should be opened in this app, or to launch the intent if it should be opened in another app.
     */
    public fun open(activity: FileExplorerActivity)

    /**
     * Gets the parent folder of this file or folder.
     *
     * @return The parent folder, or null if the current folder is the root folder or if read permissions for the parent folder are missing.
     */
    public fun parentFolder(): Folder?

    /**
     * Gets the last modified date of this file.
     *
     * @return The last modified date of this file, or null if it's unavailable.
     */
    public fun lastModified(): FileTime?

    /**
     * If the file is trashed, gets the absolute path of its original location.
     *
     * @return The absolute path of the original location, or null if the file isn't trashed.
     */
    public fun originalLocation(): String?

    /**
     * If the file is trashed, gets its deletion date.
     *
     * @return The deletion date of the file, or null if the file isn't trashed.
     */
    public fun deletionDate(): FileTime?

    /**
     * Gets the drive that this directory is on.
     *
     * @return The drive, or null if the drive wasn't found.
     */
    public fun drive(): Drive?

    /**
     * Deletes this file or folder by moving it to the trash if possible, and otherwise deleting it permanently.
     *
     * @throws IOException if deleting failed.
     */
    public suspend fun delete()

    /**
     * Deletes this file or folder permanently.
     *
     * @throws IOException if deleting failed.
     */
    public suspend fun deletePermanently()

    /**
     * Moves this file or folder to the given absolute path.
     *
     * @param absoluteDestinationPath   The absolute path of the destination.
     *
     * @throws IOException if moving failed.
     */
    public suspend fun move(absoluteDestinationPath: String)

    /**
     * Renames this file so that it has the given name. Special case of [move], exists for convenience to calculate the new absolute path based on the new name.
     *
     * @param newName   The new name that the file should have. Must not contain any slashes (use [move] to move files across directories).
     *
     * @throws IOException if renaming failed.
     */
    public suspend fun rename(newName: String)

    /**
     * Copies this file or folder to the given absolute path.
     *
     * @param absoluteDestinationPath   The absolute path of the copy.
     *
     * @throws IOException if copying failed.
     */
    public suspend fun copyTo(absoluteDestinationPath: String)

    companion object {
        /**
         * Gets the FileOrFolder object at the given path.
         *
         * @param absolutePath  The path of the file or folder. Should not contain trailing slashes, otherwise there might be a bug where adding a file to an archive adds the archive to itself instead.
         *
         * @return The file or folder at the given path, or null if the path doesn't exist.
         *
         * @throws IllegalArgumentException if the path is not an absolute path or is not valid.
         */
        public fun fromPath(absolutePath: String): FileOrFolder? {
            if (absolutePath == "/") {
                return ThisPhoneFolder
            }
            val fileSystem = FileSystem.fromPath(absolutePath)
            val relativePath = fileSystem.getRelativePath(absolutePath)
            return fileSystem.fileFromPath(relativePath)
        }
    }
}
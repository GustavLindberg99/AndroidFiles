package io.github.gustavlindberg99.files.file

import android.os.Parcelable
import io.github.gustavlindberg99.files.activity.FileExplorerActivity
import java.io.InputStream

/**
 * Represents any folder, both directories and special folders.
 */
interface Folder : FileOrFolder, Parcelable {
    public override fun open(activity: FileExplorerActivity) {
        activity.openFolder(this)
    }

    /**
     * The files and folders contained by this folder.
     *
     * @return The files and folders contained by this folder.
     */
    public suspend fun files(): Collection<FileOrFolder>

    /**
     * Creates an empty directory in this folder.
     *
     * @param relativePath  The path of the directory to create relative to this directory.
     *
     * @throws java.io.IOException if creating the directory failed.
     */
    public suspend fun createEmptyDirectory(relativePath: String)

    /**
     * Writes the given input stream to a file in this folder.
     *
     * @param relativePath  The path of the file to write to relative to this directory.
     *
     * @throws java.io.IOException if writing to the file failed.
     */
    public suspend fun writeInputStreamToFile(inputStream: InputStream, relativePath: String)

    /**
     * Creates an empty file in this folder.
     *
     * @param relativePath  The path of the file to create relative to this directory.
     *
     * @throws java.io.IOException if creating the file failed.
     */
    public suspend fun createEmptyFile(relativePath: String) {
        byteArrayOf().inputStream().use { this.writeInputStreamToFile(it, relativePath) }
    }
}
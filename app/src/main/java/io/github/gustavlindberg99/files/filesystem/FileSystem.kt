package io.github.gustavlindberg99.files.filesystem

import android.os.Parcelable
import io.github.gustavlindberg99.files.activity.App
import io.github.gustavlindberg99.files.file.Archive
import io.github.gustavlindberg99.files.file.Directory
import io.github.gustavlindberg99.files.file.FileOrFolder
import io.github.gustavlindberg99.files.file.Folder
import io.github.gustavlindberg99.files.file.GeneralFile
import io.github.gustavlindberg99.files.file.IcoFile
import io.github.gustavlindberg99.files.file.LnkFile
import io.github.gustavlindberg99.files.file.Trash
import io.github.gustavlindberg99.files.file.UrlFile
import java.io.File
import java.io.InputStream
import java.nio.file.attribute.FileTime

/**
 * A file system.
 */
abstract class FileSystem : Parcelable {
    public abstract override fun equals(other: Any?): Boolean
    public abstract override fun hashCode(): Int
    public abstract override fun toString(): String

    /**
     * Gets the absolute path of the file system's root.
     *
     * @return The absolute path of the file system's root, with a trailing slash.
     */
    public abstract fun root(): String

    /**
     * Checks if the file system supports hidden files.
     *
     * @return True if it does, false if it doesn't.
     */
    public abstract fun supportsHiddenFiles(): Boolean

    /**
     * Gets an input stream from a relative path.
     *
     * @param relativePath  The path of the file or folder relative to the file system's root, without a leading slash.
     *
     * @return The input stream.
     *
     * @throws java.io.IOException if opening the file failed.
     */
    public abstract suspend fun inputStreamFromPath(relativePath: String): InputStream

    /**
     * Gets the [java.io.File] object corresponding to the given file.
     *
     * @param relativePath  The path of the file or folder relative to the file system's root, without a leading slash.
     *
     * @return The File object.
     *
     * @throws java.io.IOException if opening the file failed.
     */
    public abstract suspend fun fileObjectFromPath(relativePath: String): File

    /**
     * Gets all files and folders in the given directory.
     *
     * @param directoryPath The path of the parent directory relative to the file system's root, without a leading slash.
     *
     * @return All the files or folders contained in the parent folder, or null if the given path does not correspond to a directory (if it's an archive this function returns null).
     */
    public abstract suspend fun filesInDirectory(directoryPath: String): Collection<FileOrFolder>

    /**
     * Gets the parent folder of the file at the given path.
     *
     * @param childPath The path of the child relative to the file system's root, without a leading slash.
     *
     * @return The parent folder.
     */
    public abstract fun parentFolder(childPath: String): Folder?

    /**
     * Checks if the given file exists.
     *
     * @param relativePath  The path of the file or folder relative to the file system's root, without a leading slash.
     *
     * @return True if the file exists, false if it doesn't.
     */
    public abstract suspend fun fileExists(relativePath: String): Boolean

    /**
     * Checks if the given file is a directory.
     *
     * @param relativePath  The path of the file or folder relative to the file system's root, without a leading slash.
     *
     * @return True if the file is a directory, false if it doesn't.
     */
    public abstract suspend fun fileIsDirectory(relativePath: String): Boolean

    /**
     * Gets the last modified date of the given file.
     *
     * @param relativePath  The path of the file or folder relative to the file system's root, without a leading slash.
     *
     * @return The last modified date of this file, or null if it's unavailable.
     */
    public abstract suspend fun fileLastModified(relativePath: String): FileTime?

    /**
     * Gets the size of the given file.
     *
     * @param relativePath  The path of the file or folder relative to the file system's root, without a leading slash.
     *
     * @return The file's size.
     *
     * @throws java.io.IOException if getting the size failed.
     */
    public abstract suspend fun fileSize(relativePath: String): Long

    /**
     * Overwrites the files at the given path with the contents of the given input streams. If the files or its parent directories don't exist, creates the files and all the necessary parent directories.
     *
     * @param files Pairs containing the input stream to write and the relative path to write to.
     *
     * @throws java.io.IOException if writing to the files failed.
     */
    public abstract suspend fun writeToFile(vararg files: Pair<InputStream, String>)

    /**
     * Creates empty directories and all necessary parent directories at the given paths.
     *
     * @param relativePaths The path of the directories to create, relative to the file system's root. If multiple arguments are specified, creates all of them.
     *
     * @throws java.io.IOException if creating the directories failed.
     */
    public abstract suspend fun createEmptyDirectory(vararg relativePaths: String)

    /**
     * Deletes the given files and directories.
     *
     * @param relativePaths The paths of the files and directories to delete, relative to the file system's root. If multiple arguments are specified, creates all of them.
     *
     * @throws java.io.IOException if deleting the files or directories failed.
     */
    public abstract suspend fun deleteFile(vararg relativePaths: String)

    /**
     * Gets the name of a file or folder from its relative path.
     *
     * @param relativePath  The path of the file or folder relative to the file system's root, without a leading slash.
     *
     * @return The name of the file or folder, including the extension.
     */
    public open fun nameFromPath(relativePath: String): String {
        return relativePath.split("/").last()
    }

    /**
     * Gets a file or folder from a relative path.
     *
     * @param relativePath  The path of the file or folder relative to the file system's root, without a leading slash.
     *
     * @return The file or folder, or null if it doesn't exist or if it would be on another file system.
     */
    public open suspend fun fileFromPath(relativePath: String): FileOrFolder? {
        return this.fileFromPath(
            relativePath,
            { this.fileExists(it) },
            { this.fileIsDirectory(it) },
            { this.fileSize(it) }
        )
    }

    /**
     * Gets a file or folder from a relative path.
     *
     * @param relativePath      The path of the file or folder relative to the file system's root, without a leading slash.
     * @param fileExists        A callback returning if the file exists. May be suspend.
     * @param fileIsDirectory   A callback returning if the file is a directory. May be suspend.
     * @param fileSize          A callback returning the file's size. May be suspend.
     *
     * @return The file or folder, or null if it doesn't exist or if it would be on another file system.
     */
    protected inline fun fileFromPath(
        relativePath: String,
        fileExists: (String) -> Boolean,
        fileIsDirectory: (String) -> Boolean,
        fileSize: (String) -> Long
    ): FileOrFolder? {
        if (!fileExists(relativePath)) {
            return null
        }
        else if (fileIsDirectory(relativePath)) {
            val trashFileSystem = this.trashFileSystem()
            if (trashFileSystem != null
                && relativePath == this.getRelativePath(trashFileSystem.root().removeSuffix("/"))
            ) {
                return Trash(trashFileSystem)
            }
            else {
                return Directory(this, relativePath)
            }
        }
        val size = fileSize(relativePath)
        when (relativePath.split(".").last().lowercase()) {
            "lnk" -> return LnkFile(this, relativePath, size)
            "ico" -> return IcoFile(this, relativePath, size)
            "url" -> return UrlFile(this, relativePath, size)
            "7z", "tar", "zip" -> return Archive(this, relativePath, size)
            else -> return GeneralFile(this, relativePath, size)
        }
    }

    /**
     * Gets this file system's trash file system.
     *
     * @return The trash file system, or null if this file system doesn't have any trash.
     */
    public open fun trashFileSystem(): TrashFileSystem? {
        return null
    }

    /**
     * Gets a path relative to this file system's root from an absolute path.
     *
     * @param absolutePath  The absolute path.
     *
     * @return The relative path.
     *
     * @throws IllegalArgumentException if the absolute path is not in this file system or is not valid.
     */
    public fun getRelativePath(absolutePath: String): String {
        val root = this.root()
        if (root == "$absolutePath/") {
            return ""
        }
        if (!absolutePath.startsWith(root)) {
            throw IllegalArgumentException("Path is not in correct file system ($absolutePath vs $root})")
        }
        if (absolutePath.endsWith("/")) {
            throw IllegalArgumentException("Path must not contain trailing slashes")
        }
        return absolutePath.removePrefix(root)
    }

    companion object {
        /**
         * Gets the file system that the file at the given path has.
         *
         * @param absolutePath  The absolute path of the file to get the file system of.
         *
         * @return The file system.
         */
        public suspend fun fromPath(absolutePath: String): FileSystem {
            val folders = absolutePath.split("/")
            val archiveExtensions = setOf(".7z", ".tar", ".zip")

            // Use dropLast(1) because if the file itself is an archive, we want the parent file system
            val lastArchiveIndex = folders.dropLast(1).indexOfLast { fileName ->
                archiveExtensions.any { fileName.endsWith(it) }
            }

            if (lastArchiveIndex == -1) {
                val rootFileSystem = App.rootFileSystem
                val trashFileSystem = rootFileSystem.trashFileSystem()
                if (trashFileSystem != null && "$absolutePath/".startsWith(trashFileSystem.root())) {
                    return trashFileSystem
                }
                else {
                    return rootFileSystem
                }
            }
            else {
                val archiveAbsolutePath = folders.subList(0, lastArchiveIndex + 1).joinToString("/")
                val parentFileSystem = FileSystem.fromPath(archiveAbsolutePath)
                val archiveRelativePath = parentFileSystem.getRelativePath(archiveAbsolutePath)
                if (parentFileSystem.fileIsDirectory(archiveRelativePath)
                    || !parentFileSystem.fileExists(archiveRelativePath)
                ) {
                    // If it's a directory that just happens to be named like an archive, return the parent file system
                    return parentFileSystem
                }
                else {
                    // If it's an actual archive, return the archive's file system
                    val size = parentFileSystem.fileSize(archiveRelativePath)
                    val archive = Archive(parentFileSystem, archiveRelativePath, size)
                    return archive.archiveFileSystem
                }
            }
        }
    }
}
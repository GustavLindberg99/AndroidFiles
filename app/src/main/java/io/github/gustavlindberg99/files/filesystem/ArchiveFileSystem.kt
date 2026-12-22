package io.github.gustavlindberg99.files.filesystem

import com.github.gustavlindberg99.androidsuspendutils.withContext
import io.github.gustavlindberg99.files.activity.App
import io.github.gustavlindberg99.files.file.Archive
import io.github.gustavlindberg99.files.file.Directory
import io.github.gustavlindberg99.files.file.FileOrFolder
import io.github.gustavlindberg99.files.file.Folder
import kotlinx.coroutines.Dispatchers
import org.apache.commons.io.FileExistsException
import org.apache.commons.io.FileUtils
import java.io.Closeable
import java.io.File
import java.io.IOException
import java.io.InputStream

/**
 * A file system for the files in an archive.
 *
 * @param _archive  The archive to use as a root for this file system.
 */
abstract class ArchiveFileSystem<ArchiveOutputStream : Closeable>(
    private val _archive: Archive
) : FileSystem() {
    public override fun equals(other: Any?): Boolean {
        return other is ArchiveFileSystem<*> && this._archive == other._archive
    }

    public override fun hashCode(): Int {
        return this._archive.hashCode()
    }

    public override fun toString(): String {
        val type = this::class.simpleName ?: ArchiveFileSystem::class.simpleName!!
        return "$type(${this._archive})"
    }

    public override fun root(): String {
        return this._archive.absolutePath() + "/"
    }

    public override fun supportsHiddenFiles(): Boolean {
        return false
    }

    public override suspend fun filesInDirectory(directoryPath: String): Collection<FileOrFolder> {
        val result = mutableSetOf<FileOrFolder>()
        for (path in this.entryPaths()) {
            if (directoryPath != "" && !path.startsWith("$directoryPath/")) {
                continue
            }
            val pathRelativeToDirectory = path.removePrefix("$directoryPath/")
            val fileName =
                // If the file is directly in this directory, just get its name
                if (!pathRelativeToDirectory.contains("/")) pathRelativeToDirectory
                // Otherwise get the containing directory's name since we're only interested in direct children
                else pathRelativeToDirectory.split("/").first()
            val filePath =
                if (directoryPath == "") fileName
                else "$directoryPath/$fileName"
            val file = this.fileFromPath(filePath)
            if (file != null) {
                result.add(file)
            }
        }
        return result
    }

    public override fun parentFolder(childPath: String): Folder {
        if (childPath.contains("/")) {
            val parentPath = childPath.split("/").dropLast(1).joinToString("/")
            return Directory(this, parentPath)
        }
        else {
            return this._archive
        }
    }

    public override suspend fun fileObjectFromPath(
        relativePath: String
    ): File = withContext(Dispatchers.IO) {
        val inputStream = this.inputStreamFromPath(relativePath)
        val tempFile = File.createTempFile(
            "zipEntry",
            "." + File(relativePath).extension,
            App.cacheDir
        )
        FileUtils.copyInputStreamToFile(inputStream, tempFile)
        return@withContext tempFile
    }

    public override suspend fun fileExists(relativePath: String): Boolean {
        return this.entryPaths().contains(relativePath) || this.entryPaths()
            .any { it.startsWith("$relativePath/") }
    }

    public override suspend fun writeToFile(
        vararg files: Pair<InputStream, String>
    ) = withContext(Dispatchers.IO) {
        // Validate that we're not overwriting directories with files or vice versa
        for ([_, relativePath] in files) {
            if (this.fileIsDirectory(relativePath)) {
                throw FileExistsException("Attempting to write to existing directory")
            }
            val pathComponents = relativePath.split("/")
            for (i in pathComponents.dropLast(1).indices) {
                val parentPath = pathComponents.subList(0, i + 1).joinToString("/")
                if (this.fileExists(parentPath) && !this.fileIsDirectory(parentPath)) {
                    throw FileExistsException("Attempting to create a directory at a path with an existing file")
                }
            }
        }

        // Create a temporary file so that we don't mess up the original if something goes wrong
        val tempArchive = File.createTempFile(
            "archiveEdit",
            "." + this._archive.extension(),
            App.cacheDir
        )

        // Write to the temporary file
        this.createOutputStream(tempArchive).use { outputStream ->
            // Keep the old files
            this.copyToOutputStream(
                outputStream,
                excludedPaths = files.map { it.second } // Exclude the file we're overwriting, it will be written below
            )

            // Create the new file
            for ([inputStream, relativePath] in files) {
                this.putEntryToOutputStream(outputStream, relativePath, inputStream)
            }
        }

        // Copy the temporary file to the actual archive
        tempArchive.inputStream().use { this._archive.overwriteWith(it) }
    }

    public override suspend fun createEmptyDirectory(
        vararg relativePaths: String
    ) = withContext(Dispatchers.IO) {
        if (relativePaths.all { this.fileIsDirectory(it) }) {
            // If the directory already exists, do nothing
            return@withContext
        }
        else if (relativePaths.any { this.fileExists(it) }) {
            throw FileExistsException("Attempting to create a directory at a path with an existing file")
        }

        // Create a temporary file so that we don't mess up the original if something goes wrong
        val tempArchive = File.createTempFile(
            "archiveEdit",
            "." + this._archive.extension(),
            App.cacheDir
        )

        // Write to the temporary file
        this.createOutputStream(tempArchive).use { outputStream ->
            // Keep the old files
            this.copyToOutputStream(
                outputStream,
                excludedPaths = relativePaths.toSet()
            )

            // Create the directory, null input stream means empty directory
            for (relativePath in relativePaths) {
                this.putEntryToOutputStream(outputStream, relativePath, null)
            }
        }

        // Copy the temporary file to the actual archive
        tempArchive.inputStream().use { this._archive.overwriteWith(it) }
    }

    public override suspend fun deleteFile(
        vararg relativePaths: String
    ) = withContext(Dispatchers.IO) {
        // Create a temporary file so that we don't mess up the original if something goes wrong
        val tempArchive = File.createTempFile(
            "archiveEdit",
            "." + this._archive.extension(),
            App.cacheDir
        )

        // Find the relative paths of the files that should be deleted
        val filesToDelete: Collection<String> = relativePaths.flatMap { relativePath ->
            val file = this.fileFromPath(relativePath)
            if (file is Directory) {
                file.recursiveFiles().map { this.getRelativePath(it.absolutePath()) } +
                    listOf(relativePath)
            }
            else {
                listOf(relativePath)
            }
        }

        // Write to the temporary file
        this.createOutputStream(tempArchive).use { outputStream ->
            // Keep the old files except for the ones to delete
            this.copyToOutputStream(
                outputStream,
                excludedPaths = filesToDelete
            )
        }

        // Copy the temporary file to the actual archive
        tempArchive.inputStream().use { this._archive.overwriteWith(it) }
    }

    /**
     * Parses a path returned by the archive library so that it matches the format expected by this class.
     *
     * @param entryPath A path of a file in the archive returned by a library.
     *
     * @return The path relative to the file system's root.
     */
    protected fun parseEntryPath(entryPath: String): String {
        return entryPath
            .replace(Regex("/+"), "/")
            .replace(Regex("/$"), "")
    }

    /**
     * Gets the compressed size of the given file.
     *
     * @param path  The path of the file or folder relative to the file system's root, without a leading slash.
     *
     * @return The file's compressed size, or null if it's unavailable.
     *
     * @throws java.io.FileNotFoundException if the file does not exist.
     */
    public abstract suspend fun compressedFileSize(path: String): Long?

    /**
     * Gets the paths of all the entries.
     *
     * @return The paths, in the format expected by this class (so [parseEntryPath] is run in this function).
     */
    protected abstract suspend fun entryPaths(): Set<String>

    /**
     * Creates an output stream for this archive's type. Does not write anything to it, and does not close it.
     *
     * @param file  The file to write to.
     *
     * @return The output stream.
     */
    protected abstract fun createOutputStream(file: File): ArchiveOutputStream

    /**
     * Copies this archive to the given output stream, except for the excluded paths.
     *
     * @param outputStream  The output stream to copy to.
     * @param excludedPaths The paths to exclude relative to the file system's root.
     *
     * @throws IOException if writing to the output stream failed.
     */
    protected abstract suspend fun copyToOutputStream(
        outputStream: ArchiveOutputStream,
        excludedPaths: Collection<String> = emptySet()
    )

    /**
     * Puts an entry to the given output stream.
     *
     * @param outputStream  The output stream to write to.
     * @param path          The path of the file to write, relative to the file system's root.
     * @param inputStream   The input stream containing the contents of the file. If null, writes an empty directory.
     *
     * @throws IOException if writing to the output stream failed.
     */
    protected abstract fun putEntryToOutputStream(
        outputStream: ArchiveOutputStream,
        path: String,
        inputStream: InputStream?
    )
}
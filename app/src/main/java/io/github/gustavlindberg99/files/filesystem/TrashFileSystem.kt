package io.github.gustavlindberg99.files.filesystem

import io.github.gustavlindberg99.files.file.FileOrFolder
import io.github.gustavlindberg99.files.file.FileWithFileSystem
import io.github.gustavlindberg99.files.file.Folder
import io.github.gustavlindberg99.files.file.Trash
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.nio.file.attribute.FileTime

/**
 * A trash file system. The names of files directly in the trash directory are the file's original path with slashes replaced by ESCAPE_CHARACTER, and literal instances of ESCAPE_CHARACTER duplicated.
 *
 * @param _parentFileSystem The file system that the trash is stored in.
 * @param _relativePath     The path of the trash folder relative to the parent file system's root.
 */
class TrashFileSystem(
    private val _parentFileSystem: FileSystemWithMove,
    private val _relativePath: String
) : FileSystem() {
    companion object {
        // Sequence that escapes slashes in trashed names
        private const val ESCAPE_CHARACTER = "-"
        private const val SLASH_ESCAPE = "-_"
        private const val LITERAL_ESCAPE = "--"
    }

    public override fun equals(other: Any?): Boolean {
        return other is TrashFileSystem && this._parentFileSystem == other._parentFileSystem && this._relativePath == other._relativePath
    }

    public override fun hashCode(): Int {
        return this._relativePath.hashCode()
    }

    public override fun toString(): String {
        return "TrashFileSystem(${this._relativePath})"
    }

    public override fun root(): String {
        return this._parentFileSystem.root() + this._relativePath + "/"
    }

    public override fun supportsHiddenFiles(): Boolean {
        return false
    }

    public override fun inputStreamFromPath(relativePath: String): InputStream {
        return this._parentFileSystem.inputStreamFromPath(this._relativePath + "/" + relativePath)
    }

    public override fun fileObjectFromPath(relativePath: String): File {
        return this._parentFileSystem.fileObjectFromPath(this._relativePath + "/" + relativePath)
    }

    public override fun filesInDirectory(directoryPath: String): Collection<FileOrFolder> {
        val relativePath =
            if (directoryPath == "") this._relativePath
            else this._relativePath + "/" + directoryPath
        return this._parentFileSystem
            .filesInDirectory(relativePath)
            .filter { it.name() != ".nomedia" }
            .mapNotNull { this.fileFromPath(this.getRelativePath(it.absolutePath())) }
    }

    public override fun parentFolder(childPath: String): Folder? {
        if (childPath == "") {
            return this._parentFileSystem.parentFolder(this._relativePath)
        }
        val pathInParentFileSystem = this._relativePath + "/" + childPath
        val folderInParentFileSystem = this._parentFileSystem.parentFolder(pathInParentFileSystem)
            ?: return null
        val absolutePath = folderInParentFileSystem.absolutePath()
        return this.fileFromPath(this.getRelativePath(absolutePath)) as? Folder
    }

    public override fun fileExists(relativePath: String): Boolean {
        return this._parentFileSystem.fileExists(this._relativePath + "/" + relativePath)
    }

    public override fun fileIsDirectory(relativePath: String): Boolean {
        return this._parentFileSystem.fileIsDirectory(this._relativePath + "/" + relativePath)
    }

    public override fun fileLastModified(relativePath: String): FileTime? {
        return this._parentFileSystem.fileLastModified(this._relativePath + "/" + relativePath)
    }

    public override fun fileSize(relativePath: String): Long {
        return this._parentFileSystem.fileSize(this._relativePath + "/" + relativePath)
    }

    public override suspend fun writeToFile(vararg files: Pair<InputStream, String>) {
        throw IOException("Cannot write to a file in the trash")
    }

    public override suspend fun createEmptyDirectory(vararg relativePaths: String) {
        throw IOException("Cannot create a directory in the trash")
    }

    public override suspend fun deleteFile(vararg relativePaths: String) {
        if (relativePaths.any { it.contains("/") }) {
            throw IOException("Cannot delete subfiles or subdirectories from a trashed directory")
        }
        this._parentFileSystem.deleteFile(
            *relativePaths.map { this._relativePath + "/" + it }.toTypedArray()
        )
    }

    public override fun nameFromPath(relativePath: String): String {
        return super.nameFromPath(this.originalLocationFromPath(relativePath) ?: relativePath)
    }

    public override fun fileFromPath(relativePath: String): FileOrFolder? {
        if (relativePath == "") {
            return this.trash()
        }
        return super.fileFromPath(relativePath)
    }

    /**
     * Gets the original location of a trashed file or folder.
     *
     * @param relativePath  The path of the file or folder in the trash, relative to the trash's root.
     *
     * @return The original location as an absolute path, or null if not applicable (i.e. the file is inside a trashed directory and not directly trashed itself).
     *
     * @throws FileNotFoundException if the file doesn't exist.
     */
    public fun originalLocationFromPath(relativePath: String): String? {
        println("Hello World: $relativePath")
        if (!this.isValidTrashedFile(relativePath)) {
            return null
        }
        return relativePath
            .trimStart { it.isDigit() }
            .replace(SLASH_ESCAPE, "/")
            .replace(LITERAL_ESCAPE, ESCAPE_CHARACTER)
    }

    /**
     * Gets the deletion date of a trashed file or folder.
     *
     * @param relativePath  The path of the file or folder in the trash, relative to the trash's root.
     *
     * @return The deletion date, or null if not applicable (i.e. the file is inside a trashed directory and not directly trashed itself).
     *
     * @throws FileNotFoundException if the file doesn't exist.
     */
    public fun deletionDateFromPath(relativePath: String): FileTime? {
        if (!this.isValidTrashedFile(relativePath)) {
            return null
        }
        val timestamp = relativePath.takeWhile { it.isDigit() }.toLongOrNull() ?: return null
        return FileTime.fromMillis(timestamp)
    }

    /**
     * Moves the given file or folder to the trash.
     *
     * @param file  The file or folder to move to the trash.
     */
    public fun moveToTrash(file: FileWithFileSystem) {
        if (file.fileSystem != this._parentFileSystem) {
            throw IOException("Cannot move a file to a different file system's trash")
        }
        val currentTimestamp = System.currentTimeMillis()
        val trashedName = currentTimestamp.toString() + file.absolutePath()
            .replace(ESCAPE_CHARACTER, LITERAL_ESCAPE)
            .replace("/", SLASH_ESCAPE)
        val originalRelativePath = this._parentFileSystem.getRelativePath(file.absolutePath())
        this._parentFileSystem.moveFile(
            originalRelativePath,
            "${this._relativePath}/$trashedName"
        )
    }

    /**
     * Gets the trash folder.
     *
     * @return The trash folder.
     */
    public fun trash(): Trash {
        return Trash(this, "")
    }

    /**
     * Checks if the given file is a valid trashed file.
     *
     * @param relativePath  The path of the file or folder in the trash, relative to the trash's root.
     *
     * @return True if it's a valid trashed file (its name encodes the deletion date and the original location), false otherwise.
     *
     * @throws FileNotFoundException if the file doesn't exist.
     */
    private fun isValidTrashedFile(relativePath: String): Boolean {
        if (!this.fileExists(relativePath)) {
            throw FileNotFoundException("File $relativePath does not exist")
        }
        return !relativePath.contains("/")
            && Regex("^[0-9]+$SLASH_ESCAPE").containsMatchIn(relativePath)
    }
}
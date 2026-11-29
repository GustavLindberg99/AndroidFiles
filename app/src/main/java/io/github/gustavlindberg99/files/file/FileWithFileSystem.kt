package io.github.gustavlindberg99.files.file

import io.github.gustavlindberg99.files.filesystem.FileSystem
import io.github.gustavlindberg99.files.filesystem.FileSystemWithMove
import java.io.IOException
import java.nio.file.attribute.FileTime

/**
 * Represents any file or folder with a file system (i.e. not the This Phone folder).
 *
 * @param _fileSystem   The file system that this file is in.
 * @param _relativePath The path of this file relative to the root of the file system.
 */
abstract class FileWithFileSystem(
    private val _fileSystem: FileSystem,
    private val _relativePath: String
): FileOrFolder {
    public override fun equals(other: Any?): Boolean {
        return other is FileWithFileSystem && this.absolutePath() == other.absolutePath()
    }

    public override fun hashCode(): Int {
        return this.absolutePath().hashCode()
    }

    public override fun toString(): String {
        val type = this::class.simpleName ?: FileOrFolder::class.simpleName!!
        return "$type(${this.absolutePath()})"
    }

    public override fun absolutePath(): String {
        return this._fileSystem.root() + this._relativePath
    }

    public override fun name(): String {
        return this.absolutePath().split("/").last()
    }

    public override fun parentFolder(): Folder? {
        return this._fileSystem.parentFolder(this._relativePath)
    }

    public override fun lastModified(): FileTime? {
        return this._fileSystem.fileLastModified(this._relativePath)
    }

    public override fun drive(): Drive? {
        val parentFolder = this.parentFolder()
        return parentFolder?.drive()
    }

    /**
     * Deletes this file or folder.
     *
     * @throws IOException if deleting failed.
     */
    public override suspend fun delete() {
        this._fileSystem.deleteFile(this._relativePath)
    }

    /**
     * Moves this file or folder to the given absolute path.
     *
     * @param absoluteDestinationPath   The absolute path of the destination.
     *
     * @throws IOException if moving failed.
     */
    public override suspend fun move(absoluteDestinationPath: String) {
        if (absoluteDestinationPath.startsWith(this.absolutePath() + "/")) {
            throw IOException("Cannot move a directory into itself")
        }

        val sameFileSystem = this._fileSystem == FileSystem.fromPath(absoluteDestinationPath)
        if (this._fileSystem is FileSystemWithMove && sameFileSystem) {
            // If we're moving within the same file system and that file system supports moves, use the file system's move function for performance reasons
            val relativeDestinationPath = this._fileSystem.getRelativePath(absoluteDestinationPath)
            this._fileSystem.moveFile(this._relativePath, relativeDestinationPath)
        }
        else {
            // Otherwise, fall back to copying and deleting
            this.copyTo(absoluteDestinationPath)
            this.delete()
        }
    }

    /**
     * Renames this file so that it has the given name. Special case of [move], exists for convenience to calculate the new absolute path based on the new name.
     *
     * @param newName   The new name that the file should have. Must not contain any slashes (use [move] to move files across directories).
     *
     * @throws IOException if renaming failed.
     */
    public override suspend fun rename(newName: String) {
        if (newName.contains("/")) {
            throw IllegalArgumentException("File names can't contain slashes")
        }
        val parentAbsolutePath = this.absolutePath().split("/").dropLast(1).joinToString("/")
        val newAbsolutePath = parentAbsolutePath + "/" + this.name()
        this.move(newAbsolutePath)
    }
}
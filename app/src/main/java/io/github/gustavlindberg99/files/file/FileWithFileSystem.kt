package io.github.gustavlindberg99.files.file

import io.github.gustavlindberg99.files.filesystem.FileSystem
import io.github.gustavlindberg99.files.filesystem.FileSystemWithMove
import io.github.gustavlindberg99.files.filesystem.TrashFileSystem
import java.io.IOException
import java.nio.file.attribute.FileTime

/**
 * Represents any file or folder with a file system (i.e. not the This Phone folder).
 *
 * @param fileSystem    The file system that this file is in.
 * @param _relativePath The path of this file relative to the root of the file system.
 */
abstract class FileWithFileSystem(
    public val fileSystem: FileSystem,
    private val _relativePath: String
) : FileOrFolder {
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
        if (this._relativePath == "") {
            return this.fileSystem.root().removeSuffix("/")
        }
        else {
            return this.fileSystem.root() + this._relativePath
        }
    }

    public override fun name(): String {
        return this.fileSystem.nameFromPath(this._relativePath)
    }

    public override fun parentFolder(): Folder? {
        return this.fileSystem.parentFolder(this._relativePath)
    }

    public override fun lastModified(): FileTime? {
        return this.fileSystem.fileLastModified(this._relativePath)
    }

    public override fun originalLocation(): String? {
        if (this.fileSystem is TrashFileSystem) {
            return this.fileSystem.originalLocationFromPath(this._relativePath)
        }
        else {
            return null
        }
    }

    public override fun deletionDate(): FileTime? {
        if (this.fileSystem is TrashFileSystem) {
            return this.fileSystem.deletionDateFromPath(this._relativePath)
        }
        else {
            return null
        }
    }

    public override fun drive(): Drive? {
        val parentFolder = this.parentFolder()
        return parentFolder?.drive()
    }

    public override suspend fun delete() {
        val trashFileSystem = this.fileSystem.trashFileSystem()
        if (trashFileSystem != null) {
            trashFileSystem.moveToTrash(this)
        }
        else {
            this.deletePermanently()
        }
    }

    public override suspend fun deletePermanently() {
        this.fileSystem.deleteFile(this._relativePath)
    }

    public override suspend fun move(absoluteDestinationPath: String) {
        if (absoluteDestinationPath.startsWith(this.absolutePath() + "/")) {
            throw IOException("Cannot move a directory into itself")
        }

        val destinationFileSystem = FileSystem.fromPath(absoluteDestinationPath)
        if (destinationFileSystem is TrashFileSystem) {
            // If the destination file system is a trash, move the file to the trash
            destinationFileSystem.moveToTrash(this)
        }
        else if (this.fileSystem is FileSystemWithMove && this.fileSystem == destinationFileSystem) {
            // If we're moving within the same file system and that file system supports moves, use the file system's move function for performance reasons
            val relativeDestinationPath = this.fileSystem.getRelativePath(absoluteDestinationPath)
            this.fileSystem.moveFile(this._relativePath, relativeDestinationPath)
        }
        else {
            // Otherwise, fall back to copying and deleting
            this.copyTo(absoluteDestinationPath)
            this.deletePermanently()
        }
    }

    public override suspend fun rename(newName: String) {
        if (newName.contains("/")) {
            throw IllegalArgumentException("File names can't contain slashes")
        }
        val parentAbsolutePath = this.absolutePath().split("/").dropLast(1).joinToString("/")
        val newAbsolutePath = "$parentAbsolutePath/$newName"
        this.move(newAbsolutePath)
    }
}
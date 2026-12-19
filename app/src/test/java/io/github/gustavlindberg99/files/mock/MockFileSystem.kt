package io.github.gustavlindberg99.files.mock

import io.github.gustavlindberg99.files.file.Directory
import io.github.gustavlindberg99.files.file.FileOrFolder
import io.github.gustavlindberg99.files.file.Folder
import io.github.gustavlindberg99.files.filesystem.FileSystemWithMove
import io.github.gustavlindberg99.files.filesystem.TrashFileSystem
import org.apache.commons.io.FileExistsException
import java.io.File
import java.io.FileNotFoundException
import java.io.InputStream
import java.nio.file.attribute.FileTime
import java.util.concurrent.TimeUnit

class MockFileSystem : FileSystemWithMove() {
    companion object {
        public const val TRASH_NAME = "trash"
    }

    public val mockedLastModified: FileTime = FileTime.from(10, TimeUnit.MILLISECONDS)

    private val _files = mutableMapOf<String, File?>(
        "archive.7z" to null,
        "archive.tar" to null,
        "archive.zip" to null,
        "example.com.url" to null,
        "misleading.zip/-file in folder.txt" to null
    )

    private val _emptyDirectories = mutableSetOf<String>(TRASH_NAME)

    public override fun equals(other: Any?): Boolean {
        return this === other
    }

    public override fun hashCode(): Int {
        return this::class.simpleName.hashCode()
    }

    public override fun toString(): String {
        return this::class.simpleName!!
    }

    public override fun root(): String {
        return "/"
    }

    override fun supportsHiddenFiles(): Boolean {
        return true
    }

    public override fun inputStreamFromPath(relativePath: String): InputStream {
        return this._files[relativePath]?.inputStream()
            ?: this.javaClass.classLoader!!.getResourceAsStream(relativePath.split("/").last())
    }

    public override fun fileObjectFromPath(relativePath: String): File {
        return this._files[relativePath] ?: File(
            this.javaClass.classLoader!!
                .getResource(relativePath.split("/").last())
                .toURI()
        )
    }

    public override fun filesInDirectory(directoryPath: String): Collection<FileOrFolder> {
        return this._files.keys
            .filter { directoryPath == "" || it.startsWith("$directoryPath/") }
            .map { it.removePrefix("$directoryPath/").split("/").first() }
            .mapNotNull { this.fileFromPath(if (directoryPath == "") it else "$directoryPath/$it") }
    }

    public override fun parentFolder(childPath: String): Folder? {
        if (!childPath.contains("/")) {
            return null
        }
        val parentPath = childPath.split("/").dropLast(1).joinToString("/")
        return Directory(this, parentPath)
    }

    public override fun fileExists(relativePath: String): Boolean {
        return this._files.keys.any { it == relativePath || it.startsWith("$relativePath/") }
            || this._emptyDirectories.contains(relativePath)
    }

    public override fun fileIsDirectory(relativePath: String): Boolean {
        return this.fileExists(relativePath) && !this._files.contains(relativePath)
    }

    public override fun fileLastModified(relativePath: String): FileTime {
        return this.mockedLastModified
    }

    public override fun fileSize(relativePath: String): Long {
        return this.fileObjectFromPath(relativePath).length()
    }

    public override suspend fun writeToFile(vararg files: Pair<InputStream, String>) {
        for ([inputStream, relativePath] in files) {
            if (relativePath in this._emptyDirectories) {
                throw FileExistsException("Attempting to write to existing directory")
            }
            val file = File.createTempFile(relativePath, relativePath.split(".").last())
            file.outputStream().use { inputStream.copyTo(it) }
            this._files[relativePath] = file
        }
    }

    public override suspend fun createEmptyDirectory(vararg relativePaths: String) {
        if (relativePaths.any { this._files.contains(it) }) {
            throw FileExistsException("Attempting to create a directory at a path with an existing file")
        }
        this._emptyDirectories.addAll(relativePaths)
    }

    public override suspend fun deleteFile(vararg relativePaths: String) {
        for (relativePath in relativePaths) {
            this._files.keys.removeAll { it == relativePath || it.startsWith("$relativePath/") }
            this._emptyDirectories.removeAll { it == relativePath || it.startsWith("$relativePath/") }
            if (relativePath.contains("/")) {
                val parentDirectory = relativePath.split("/").dropLast(1).joinToString("/")
                if (!this._files.keys.any { it.startsWith("$parentDirectory/") }
                    && !this._emptyDirectories.any { it.startsWith("$parentDirectory/") }
                ) {
                    this._emptyDirectories.add(parentDirectory)
                }
            }
        }
    }

    public override fun trashFileSystem(): TrashFileSystem {
        return TrashFileSystem(this, TRASH_NAME)
    }

    public override fun moveFile(originalRelativePath: String, destinationRelativePath: String) {
        if (originalRelativePath == destinationRelativePath) {
            return
        }
        val filesInDirectory = this._files.filter { it.key.startsWith("$originalRelativePath/") }
        if (filesInDirectory.isNotEmpty()) {
            if (this._files.contains(destinationRelativePath)) {
                throw FileExistsException("Attempting to create a directory at a path with an existing file")
            }
            for ((key, value) in filesInDirectory) {
                val newKey =
                    destinationRelativePath + "/" + key.removePrefix("$originalRelativePath/")
                this._files[newKey] = value
                this._files.remove(key)
            }
        }
        else if (originalRelativePath in this._files) {
            if (destinationRelativePath in this._emptyDirectories) {
                throw FileExistsException("Attempting to write to existing directory")
            }
            this._files[destinationRelativePath] = this._files[originalRelativePath]
            this._files.remove(originalRelativePath)
        }
        else if (originalRelativePath in this._emptyDirectories) {
            if (this._files.contains(destinationRelativePath)) {
                throw FileExistsException("Attempting to create a directory at a path with an existing file")
            }
            this._emptyDirectories.add(destinationRelativePath)
            this._emptyDirectories.remove(originalRelativePath)
        }
        else {
            throw FileNotFoundException("File $originalRelativePath does not exist")
        }
    }
}
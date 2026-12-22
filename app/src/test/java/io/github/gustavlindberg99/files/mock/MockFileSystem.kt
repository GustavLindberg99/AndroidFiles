package io.github.gustavlindberg99.files.mock

import android.os.Parcel
import android.os.Parcelable
import io.github.gustavlindberg99.files.activity.App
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

        @JvmField
        val CREATOR = object : Parcelable.Creator<MockFileSystem> {
            override fun createFromParcel(source: Parcel?): MockFileSystem {
                return App.rootFileSystem as MockFileSystem
            }

            override fun newArray(size: Int): Array<out MockFileSystem?> {
                return arrayOfNulls(size)
            }
        }
    }

    public val mockedLastModified: FileTime = FileTime.from(10, TimeUnit.MILLISECONDS)

    private val _files = mutableMapOf<String, File>(
        "archive.7z" to File(this.javaClass.classLoader!!.getResource("archive.7z").toURI()),
        "archive.tar" to File(this.javaClass.classLoader!!.getResource("archive.tar").toURI()),
        "archive.zip" to File(this.javaClass.classLoader!!.getResource("archive.zip").toURI()),
        "example.com.url" to File(
            this.javaClass.classLoader!!.getResource("example.com.url").toURI()
        ),
        "misleading.zip/-file in folder.txt" to File(
            this.javaClass.classLoader!!.getResource("-file in folder.txt").toURI()
        ),
        "shortcut.lnk" to File(this.javaClass.classLoader!!.getResource("shortcut.lnk").toURI())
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

    public override suspend fun inputStreamFromPath(relativePath: String): InputStream {
        return this._files[relativePath]?.inputStream()
            ?: throw FileNotFoundException("Mocked file $relativePath not found")
    }

    public override suspend fun fileObjectFromPath(relativePath: String): File {
        return this._files[relativePath]
            ?: throw FileNotFoundException("Mocked file $relativePath not found")
    }

    public override suspend fun filesInDirectory(directoryPath: String): Collection<FileOrFolder> {
        return this.fileNamesInDirectory(directoryPath)
            .mapNotNull { this.fileFromPath(if (directoryPath == "") it else "$directoryPath/$it") }
    }

    public override fun parentFolder(childPath: String): Folder? {
        if (!childPath.contains("/")) {
            return null
        }
        val parentPath = childPath.split("/").dropLast(1).joinToString("/")
        return Directory(this, parentPath)
    }

    public override suspend fun fileExists(relativePath: String): Boolean {
        return this._files.keys.any { it == relativePath || it.startsWith("$relativePath/") }
            || this._emptyDirectories.contains(relativePath)
    }

    public override suspend fun fileIsDirectory(relativePath: String): Boolean {
        return this.fileExists(relativePath) && !this._files.contains(relativePath)
    }

    public override suspend fun fileLastModified(relativePath: String): FileTime {
        return this.mockedLastModified
    }

    public override suspend fun fileSize(relativePath: String): Long {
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
        return TrashFileSystem(this, TRASH_NAME, this.fileNamesInDirectory(TRASH_NAME))
    }

    public override suspend fun moveFile(
        originalRelativePath: String,
        destinationRelativePath: String
    ) {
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
            this._files[destinationRelativePath] = this._files[originalRelativePath]!!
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

    public override fun describeContents(): Int {
        return 0
    }

    public override fun writeToParcel(dest: Parcel, flags: Int) {
        // Do nothing, the framework keeps track of the type automatically
    }

    /**
     * Gets the names of the files in the given directory.
     *
     * @param directoryPath The relative path to the directory.
     *
     * @return The names of the files.
     */
    private fun fileNamesInDirectory(directoryPath: String): Collection<String> {
        return this._files.keys
            .filter { directoryPath == "" || it.startsWith("$directoryPath/") }
            .map { it.removePrefix("$directoryPath/").split("/").first() }
    }
}
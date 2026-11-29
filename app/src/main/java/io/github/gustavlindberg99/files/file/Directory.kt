package io.github.gustavlindberg99.files.file

import android.graphics.drawable.Drawable
import androidx.appcompat.content.res.AppCompatResources
import com.github.gustavlindberg99.androidsuspendutils.withContext
import io.github.gustavlindberg99.files.activity.App
import io.github.gustavlindberg99.files.R
import io.github.gustavlindberg99.files.filesystem.FileSystem
import io.github.gustavlindberg99.files.filesystem.LocalFileSystem
import kotlinx.coroutines.Dispatchers
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.file.Paths
import kotlin.io.path.absolutePathString

/**
 * Represents any directory (i.e. not special folders).
 *
 * @param _fileSystem   The file system that this directory is in.
 * @param _relativePath The path of this directory relative to the root of the file system.
 */
open class Directory(
    private val _fileSystem: FileSystem,
    private val _relativePath: String
) : FileWithFileSystem(_fileSystem, _relativePath), Folder {
    public override fun baseName(): String {
        return this.name()
    }

    public override fun extension(): String {
        return ""
    }

    public override fun typeName(): String {
        return App.context.getString(R.string.folder)
    }

    public override fun hidden(): Boolean {
        return this.name().startsWith(".") && this._fileSystem.supportsHiddenFiles()
    }

    public override fun files(): Set<FileOrFolder> {
        return this._fileSystem.filesInDirectory(this._relativePath)
    }

    public override suspend fun createEmptyDirectory(relativePath: String) {
        this._fileSystem.createEmptyDirectory(this._relativePath + "/" + relativePath)
    }

    public override suspend fun writeInputStreamToFile(
        inputStream: InputStream,
        relativePath: String
    ) {
        this._fileSystem.writeToFile(inputStream to this._relativePath + "/" + relativePath)
    }

    public override fun icon(): Drawable {
        return AppCompatResources.getDrawable(App.context, R.drawable.folder)!!
    }

    public override suspend fun copyTo(absoluteDestinationPath: String) {
        val destinationFileSystem = FileSystem.fromPath(absoluteDestinationPath)
        val relativeDestinationPath = destinationFileSystem.getRelativePath(absoluteDestinationPath)
        if (this.files().isEmpty()) {
            destinationFileSystem.createEmptyDirectory(relativeDestinationPath)
            return
        }

        val files = mutableListOf<Pair<InputStream, String>>()
        val emptyDirectories = mutableListOf<String>()
        try {
            for (file in this.recursiveFiles()) {
                val relativePath = file.absolutePath().removePrefix(this.absolutePath() + "/")
                val destinationPath = "$relativeDestinationPath/$relativePath"
                if (file is GeneralFile) {
                    files.add(file.inputStream() to destinationPath)
                }
                else if (file is Directory && file.files().isEmpty()) {
                    emptyDirectories.add(destinationPath)
                }
            }
            destinationFileSystem.createEmptyDirectory(*emptyDirectories.toTypedArray())
            destinationFileSystem.writeToFile(*files.toTypedArray())
        }
        finally {
            for ((inputStream, _) in files) {
                inputStream.close()
            }
        }
    }

    /**
     * All the files and folders contained in this directory and its subdirectories. Archives are considered files for this purpose, so this function does not list files inside archives.
     *
     * @return The files and folders contained by this directory and its subdirectories.
     */
    public suspend fun recursiveFiles(): Set<FileOrFolder> = withContext(Dispatchers.IO) {
        val result = mutableSetOf<FileOrFolder>()
        val files = try {
            this.files()
        }
        catch (_: IOException) {
            setOf()
        }
        for (file in files) {
            result.add(file)
            if (file is Directory) {
                result.addAll(file.recursiveFiles())
            }
        }
        return@withContext result
    }

    /**
     * Gets the total size of all the files in this directory, as well as the number of files and the number of directories it contains (either directly or indirectly, for example a directory containing a subdirectory which itself contains a subdirectory will have a directory count of 2). Can be very slow, so should be wrapped in a thread when used.
     *
     * @return Triple<The total size of all the files in this directory, The number of files contained in this directory or its subdirectories, the number of directories contained in this directory or its subdirectories>.
     */
    public fun contentsStatistics(): Triple<Long, Int, Int> {
        var size: Long = 0
        var files: Int = 0
        var folders: Int = 0
        for (file in this.files()) {
            if (file is GeneralFile) {
                size += file.size()
                files++
            }
            else if (file is Directory) {
                val (newSize, newFiles, newFolders) = file.contentsStatistics()
                size += newSize
                files += newFiles
                folders += newFolders + 1
            }
        }
        return Triple(size, files, folders)
    }

    /**
     * Checks if this directory is a media directory, i.e. there is no .nomedia file in this directory or any of its parent directories and it's not in an archive.
     *
     * @return True if it's a media directory, false if it isn't.
     */
    public fun isMediaDirectory(): Boolean {
        if (!this.canBeMediaDirectory()) {
            return false
        }
        val file = File(this.absolutePath() + "/.nomedia")
        return !file.exists() || !file.isFile
    }

    /**
     * Checks if this directory can be a media directory (regardless of whether it currently is), i.e. that it's on a local file system and that the parent directory is a media directory.
     *
     * @return True if it can be a media directory, false otherwise.
     */
    public fun canBeMediaDirectory(): Boolean {
        if (this._fileSystem !is LocalFileSystem) {
            return false
        }
        val parentFolder = this.parentFolder()
        return parentFolder !is Directory || parentFolder.isMediaDirectory()
    }

    /**
     * Gets the absolute path from a path relative to this directory.
     *
     * @param relativePath  A relative path relative to this directory.
     *
     * @return The corresponding absolute path.
     */
    public fun resolveRelativePath(relativePath: String): String {
        return Paths.get(this.absolutePath()).resolve(relativePath).absolutePathString()
    }
}
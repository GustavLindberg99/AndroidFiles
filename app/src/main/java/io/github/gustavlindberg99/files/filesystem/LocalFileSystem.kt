package io.github.gustavlindberg99.files.filesystem

import android.os.Environment
import android.util.Log
import com.github.gustavlindberg99.androidsuspendutils.withContext
import io.github.gustavlindberg99.files.activity.App
import io.github.gustavlindberg99.files.file.DesktopIniFile
import io.github.gustavlindberg99.files.file.Directory
import io.github.gustavlindberg99.files.file.DirectoryWithCustomIcon
import io.github.gustavlindberg99.files.file.Drive
import io.github.gustavlindberg99.files.file.FileOrFolder
import io.github.gustavlindberg99.files.file.Folder
import io.github.gustavlindberg99.files.file.GeneralFile
import io.github.gustavlindberg99.files.preferences.Preferences
import kotlinx.coroutines.Dispatchers
import org.apache.commons.io.FileUtils
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.Paths
import java.nio.file.attribute.FileTime
import kotlin.io.path.createParentDirectories
import kotlin.io.path.moveTo

object LocalFileSystem : FileSystemWithMove() {
    private const val TRASH_NAME = ".io.github.gustavlindberg99.trash"

    public override fun equals(other: Any?): Boolean {
        return other is LocalFileSystem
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
        return FileInputStream(this.fileObjectFromPath(relativePath))
    }

    public override fun fileObjectFromPath(relativePath: String): File {
        return File("/$relativePath")
    }

    public override fun filesInDirectory(directoryPath: String): Collection<FileOrFolder> {
        return this
            .fileObjectFromPath(directoryPath)
            .listFiles()
            ?.mapNotNull { this.fileFromPath(it.absolutePath.removePrefix("/")) }
            ?: throw IOException("Failed to open directory")
    }

    public override fun parentFolder(childPath: String): Folder? {
        val parentPath = childPath.split("/").dropLast(1).joinToString("/")
        return this.fileFromPath(parentPath) as? Folder
    }

    public override fun fileExists(relativePath: String): Boolean {
        return this.fileObjectFromPath(relativePath).exists()
    }

    public override fun fileIsDirectory(relativePath: String): Boolean {
        return this.fileObjectFromPath(relativePath).isDirectory
    }

    public override fun fileLastModified(relativePath: String): FileTime? {
        try {
            return Files.getLastModifiedTime(Paths.get("/$relativePath"))
        }
        catch (_: IOException) {
            return null
        }
    }

    public override fun fileSize(relativePath: String): Long {
        return this.fileObjectFromPath(relativePath).length()
    }

    public override suspend fun writeToFile(
        vararg files: Pair<InputStream, String>
    ) = withContext(Dispatchers.IO) {
        for ([inputStream, relativePath] in files) {
            val file = this.fileObjectFromPath(relativePath)
            Files.createDirectories(Paths.get(file.parent))
            FileUtils.copyInputStreamToFile(inputStream, file)
        }
    }

    public override suspend fun createEmptyDirectory(vararg relativePaths: String) {
        for (relativePath in relativePaths) {
            Files.createDirectories(Paths.get("/$relativePath"))
        }
    }

    public override suspend fun deleteFile(vararg relativePaths: String) {
        for (relativePath in relativePaths) {
            this.fileObjectFromPath(relativePath).deleteRecursively()
        }
    }

    public override fun fileFromPath(relativePath: String): FileOrFolder? {
        val result = super.fileFromPath(relativePath)
        if (result?.absolutePath() in this.sdCardPaths()) {
            return Drive(this, relativePath)
        }
        else if (result?.javaClass == Directory::class.java) {
            return DirectoryWithCustomIcon(this, relativePath)
        }
        else if (result is GeneralFile && result.name().lowercase() == "desktop.ini") {
            try {
                return DesktopIniFile(this, relativePath)
            }
            catch (_: IOException) {
                // If the desktop.ini file is invalid, default to a general file.
            }
        }
        return result
    }

    public override fun trashFileSystem(): TrashFileSystem? {
        if (!Preferences.useTrash) {
            return null
        }

        val absoluteTrashPath =
            Environment.getExternalStorageDirectory().absolutePath + "/" + this.TRASH_NAME
        val relativeTrashPath = this.getRelativePath(absoluteTrashPath)
        try {
            if (!this.fileIsDirectory(relativeTrashPath)) {
                this.fileObjectFromPath(relativeTrashPath).deleteRecursively()
                Files.createDirectories(Paths.get("/$relativeTrashPath"))
                File("/$relativeTrashPath/.nomedia").createNewFile()
            }
        }
        catch (e: IOException) {
            Log.e(this.javaClass.name, e.message, e)
        }
        return TrashFileSystem(this, relativeTrashPath)
    }

    public override fun moveFile(originalRelativePath: String, destinationRelativePath: String) {
        val original = Paths.get("/$originalRelativePath")
        val destination = Paths.get("/$destinationRelativePath")
        destination.createParentDirectories()
        original.moveTo(destination, overwrite = true)
    }

    /**
     * Gets the absolute paths of all SD cards (including the internal storage).
     *
     * @return The absolute paths of all the SD cards.
     */
    public fun sdCardPaths(): Set<String> {
        // This returns /sdcard/Android/data/(app name)/files on each SD card, so the path of the SD card itself is four levels up.
        return App.context.getExternalFilesDirs(null).mapNotNull {
            it?.parentFile?.parentFile?.parentFile?.parentFile?.absolutePath
        }.toSet()
    }
}
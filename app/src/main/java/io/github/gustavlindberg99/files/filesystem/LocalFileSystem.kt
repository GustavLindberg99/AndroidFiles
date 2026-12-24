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
import io.github.gustavlindberg99.files.file.ThisPhoneFolder
import io.github.gustavlindberg99.files.preferences.Preferences
import kotlinx.coroutines.Dispatchers
import kotlinx.parcelize.Parcelize
import org.apache.commons.io.FileUtils
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.Paths
import java.nio.file.attribute.FileTime
import kotlin.collections.contains
import kotlin.io.path.createParentDirectories
import kotlin.io.path.moveTo

private const val TRASH_NAME = ".io.github.gustavlindberg99.trash"

@Parcelize
object LocalFileSystem : FileSystemWithMove() {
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

    public override suspend fun inputStreamFromPath(relativePath: String): InputStream {
        return this.inputStreamFromPathSync(relativePath)
    }

    public fun inputStreamFromPathSync(relativePath: String): InputStream {
        return FileInputStream(this.fileObjectFromPathSync(relativePath))
    }

    public override suspend fun fileObjectFromPath(relativePath: String): File {
        return this.fileObjectFromPathSync(relativePath)
    }

    public fun fileObjectFromPathSync(relativePath: String): File {
        return File("/$relativePath")
    }

    public override suspend fun filesInDirectory(directoryPath: String): Collection<FileOrFolder> {
        return this.filesInDirectorySync(directoryPath)
            .mapNotNull { this.fileFromPathSync(it.absolutePath.removePrefix("/")) }
    }

    public fun filesInDirectorySync(directoryPath: String): Array<File> {
        try {
            return this
                .fileObjectFromPathSync(directoryPath)
                .listFiles()
                ?: throw IOException("Failed to open directory")
        }
        catch (_: IOException) {
            return emptyArray()
        }
    }

    public override fun parentFolder(childPath: String): Folder {
        if (!childPath.contains("/")) {
            return ThisPhoneFolder
        }
        val parentPath = childPath.split("/").dropLast(1).joinToString("/")
        if ("/$parentPath" in this.sdCardPaths()) {
            return Drive(this, parentPath)
        }
        else {
            return DirectoryWithCustomIcon(this, parentPath)
        }
    }

    public override suspend fun fileExists(relativePath: String): Boolean {
        return this.fileObjectFromPath(relativePath).exists()
    }

    public override suspend fun fileIsDirectory(relativePath: String): Boolean {
        return this.fileObjectFromPath(relativePath).isDirectory
    }

    public override suspend fun fileLastModified(relativePath: String): FileTime? {
        try {
            return Files.getLastModifiedTime(Paths.get("/$relativePath"))
        }
        catch (_: IOException) {
            return null
        }
    }

    public override suspend fun fileSize(relativePath: String): Long {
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

    public override suspend fun fileFromPath(relativePath: String): FileOrFolder? {
        return this.fileFromPathSync(relativePath)
    }

    public fun fileFromPathSync(relativePath: String): FileOrFolder? {
        if (relativePath == "") {
            return ThisPhoneFolder
        }
        val result = super.fileFromPath(
            relativePath,
            { this.fileObjectFromPathSync(relativePath).exists() },
            { this.fileObjectFromPathSync(relativePath).isDirectory },
            { this.fileObjectFromPathSync(relativePath).length() }
        )
        if (result?.absolutePath() in this.sdCardPaths()) {
            return Drive(this, relativePath)
        }
        else if (result?.javaClass == Directory::class.java) {
            return DirectoryWithCustomIcon(this, relativePath)
        }
        return desktopIniFileFromPath(relativePath) ?: result
    }

    public override fun trashFileSystem(): TrashFileSystem? {
        if (!Preferences.useTrash) {
            return null
        }

        val absoluteTrashPath =
            Environment.getExternalStorageDirectory().absolutePath + "/" + TRASH_NAME
        try {
            if (!File(absoluteTrashPath).isDirectory) {
                File(absoluteTrashPath).deleteRecursively()
                Files.createDirectories(Paths.get(absoluteTrashPath))
                File("$absoluteTrashPath/.nomedia").createNewFile()
            }
        }
        catch (e: IOException) {
            Log.e(this.javaClass.name, e.message, e)
        }
        val relativeTrashPath = this.getRelativePath(absoluteTrashPath)
        return TrashFileSystem(
            this,
            relativeTrashPath,
            this.filesInDirectorySync(relativeTrashPath).map { it.name }
        )
    }

    public override suspend fun moveFile(
        originalRelativePath: String,
        destinationRelativePath: String
    ) {
        val original = Paths.get("/$originalRelativePath")
        val destination = Paths.get("/$destinationRelativePath")
        withContext(Dispatchers.IO) {
            destination.createParentDirectories()
            original.moveTo(destination, overwrite = true)
        }
    }

    /**
     * Gets a desktop.ini file from the given path.
     * 
     * @param relativePath  The path of the file or folder relative to the file system's root, without a leading slash.
     *
     * @return The desktop.ini, or null if it doesn't exist or isn't a valid desktop.ini file (based both on the name and the contents).
     */
    public fun desktopIniFileFromPath(relativePath: String): DesktopIniFile? {
        val file = this.fileObjectFromPathSync(relativePath)
        if (!file.exists() || file.isDirectory || file.name.lowercase() != "desktop.ini") {
            return null
        }
        try {
            val size = this.fileObjectFromPathSync(relativePath).length()
            return DesktopIniFile(this, relativePath, size)
        }
        catch (e: IOException) {
            Log.w(this.javaClass.name, e.message, e)
            return null
        }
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
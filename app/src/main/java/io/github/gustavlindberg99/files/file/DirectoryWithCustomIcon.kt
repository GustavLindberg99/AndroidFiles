package io.github.gustavlindberg99.files.file

import android.graphics.drawable.Drawable
import io.github.gustavlindberg99.files.filesystem.FileSystem
import io.github.gustavlindberg99.files.filesystem.LocalFileSystem
import io.github.gustavlindberg99.files.preferences.Icon
import io.github.gustavlindberg99.files.utils.writeIniFile
import kotlinx.parcelize.Parcelize

/**
 * Represents a directory whose icon can be changed.
 *
 * @param fileSystem    The file system that this directory is in.
 * @param _relativePath The path of this directory relative to the root of the file system.
 */
@Parcelize
class DirectoryWithCustomIcon(
    public override val fileSystem: FileSystem,
    protected override val _relativePath: String
) : Directory(fileSystem, _relativePath), FileWithCustomIcon {
    public override fun icon(): Drawable {
        return this.desktopIniFile()?.parentDirIcon() ?: super.icon()
    }

    public override fun setIcon(icon: Icon) {
        val desktopIniFile = this.desktopIniFile()
        if (desktopIniFile != null) {
            desktopIniFile.setParentDirIconPath(icon)
        }
        else {
            val desktopIniContent =
                mapOf(".ShellClassInfo" to mapOf("IconResource" to icon.windowsPath))
            writeIniFile(this._relativePath + "/desktop.ini", desktopIniContent)
        }
    }

    /**
     * Gets this directory's desktop.ini file.
     *
     * @return The desktop.ini file, or null if it doesn't exist or is invalid.
     */
    private fun desktopIniFile(): DesktopIniFile? {
        if (this.fileSystem !is LocalFileSystem) {
            return null
        }
        return this.fileSystem.desktopIniFileFromPath(this._relativePath + "/desktop.ini")
    }
}
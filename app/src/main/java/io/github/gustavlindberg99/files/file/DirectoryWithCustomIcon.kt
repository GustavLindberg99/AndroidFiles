package io.github.gustavlindberg99.files.file

import android.graphics.drawable.Drawable
import io.github.gustavlindberg99.files.filesystem.FileSystem
import io.github.gustavlindberg99.files.preferences.Icon
import io.github.gustavlindberg99.files.utils.writeIniFile

/**
 * Represents a directory whose icon can be changed.
 *
 * @param _fileSystem   The file system that this directory is in.
 * @param _relativePath The path of this directory relative to the root of the file system.
 */
class DirectoryWithCustomIcon(
    private val _fileSystem: FileSystem,
    private val _relativePath: String
) : Directory(_fileSystem, _relativePath), FileWithCustomIcon {
    public override fun icon(): Drawable {
        val desktopIniFile =
            this._fileSystem.fileFromPath(this._relativePath + "/desktop.ini") as? DesktopIniFile
        return desktopIniFile?.parentDirIcon() ?: super.icon()
    }

    public override fun setIcon(icon: Icon) {
        val desktopIniPath = this._relativePath + "/desktop.ini"
        val desktopIniFile =
            this._fileSystem.fileFromPath(desktopIniPath) as? DesktopIniFile
        if (desktopIniFile != null) {
            desktopIniFile.setParentDirIconPath(icon)
        }
        else {
            val desktopIniContent =
                mapOf(".ShellClassInfo" to mapOf("IconResource" to icon.windowsPath))
            writeIniFile(desktopIniPath, desktopIniContent)
        }
    }
}
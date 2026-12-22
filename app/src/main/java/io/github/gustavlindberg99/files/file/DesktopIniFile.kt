package io.github.gustavlindberg99.files.file

import android.graphics.drawable.Drawable
import com.github.vincentrussell.ini.Ini
import io.github.gustavlindberg99.files.filesystem.LocalFileSystem
import io.github.gustavlindberg99.files.preferences.Icon
import io.github.gustavlindberg99.files.utils.writeIniFile
import java.io.IOException

/**
 * Represents a desktop.ini file.
 *
 * @param fileSystem    The file system that this directory is in.
 * @param _relativePath The path of this directory relative to the root of the file system.
 * @param size          The size of the file in bytes.
 *
 * @throws IOException if this file isn't a valid ini file (based only on the contents, not the file name).
 */
class DesktopIniFile(
    public override val fileSystem: LocalFileSystem,
    protected override val _relativePath: String,
    public override val size: Long
) : GeneralFile(fileSystem, _relativePath, size) {
    private val _ini = Ini()

    init {
        fileSystem.inputStreamFromPathSync(this._relativePath).use { this._ini.load(it) }
    }

    /**
     * Gets the icon of the directory that the desktop.ini file is in.
     *
     * @return The icon as a drawable, or null if there is no custom icon or if the custom icon could not be found.
     */
    public fun parentDirIcon(): Drawable? {
        val iconPath: Any? = this._ini.getValue(".ShellClassInfo", "IconResource")
        if (iconPath !is String) {
            return null
        }
        return Icon(iconPath, this.parentFolder()?.absolutePath()).drawable
    }

    /**
     * Sets the icon of the directory that the desktop.ini file is in.
     *
     * @param icon  The icon to set.
     *
     * @throws IOException if an I/O error occurs when reading or writing.
     */
    public fun setParentDirIconPath(icon: Icon) {
        val contents = this._ini.sections.toList()
            .associateBy({ it }, { this._ini.getSection(it).toMutableMap() }).toMutableMap()
        if (".ShellClassInfo" !in contents) {
            contents[".ShellClassInfo"] = mutableMapOf()
        }
        contents.getValue(".ShellClassInfo")["IconResource"] = icon.windowsPath
        writeIniFile(this.absolutePath(), contents)
    }
}
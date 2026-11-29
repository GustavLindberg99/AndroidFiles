package io.github.gustavlindberg99.files.file

import android.graphics.drawable.Drawable
import io.github.gustavlindberg99.files.filesystem.FileSystem
import io.github.gustavlindberg99.files.preferences.Icon

/**
 * Represents a .ico file.
 *
 * @param fileSystem    The file system that this directory is in.
 * @param relativePath  The path of this directory relative to the root of the file system.
 */
class IcoFile(fileSystem: FileSystem, relativePath: String) : GeneralFile(fileSystem, relativePath) {
    public override fun icon(): Drawable {
        return Icon(
            this.name(),
            this.parentFolder() as? Directory
        ).drawable ?: super.icon()
    }
}
package io.github.gustavlindberg99.files.file

import android.graphics.drawable.Drawable
import io.github.gustavlindberg99.files.filesystem.FileSystem
import io.github.gustavlindberg99.files.preferences.Icon

/**
 * Represents a .ico file.
 *
 * @param fileSystem    The file system that this directory is in.
 * @param _relativePath The path of this directory relative to the root of the file system.
 * @param size          The size of the file in bytes.
 */
class IcoFile(
    public override val fileSystem: FileSystem,
    protected override val _relativePath: String,
    public override val size: Long
) : GeneralFile(fileSystem, _relativePath, size) {
    public override fun icon(): Drawable {
        return Icon(
            this.name(),
            this.parentFolder()?.absolutePath()
        ).drawable ?: super.icon()
    }
}
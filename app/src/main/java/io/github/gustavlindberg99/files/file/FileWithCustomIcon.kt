package io.github.gustavlindberg99.files.file

import io.github.gustavlindberg99.files.preferences.Icon
import java.io.IOException

/**
 * Represents any file or folder that can have a custom icon.
 */
interface FileWithCustomIcon: FileOrFolder {
    /**
     * Sets the icon of this file or folder to the specified icon.
     *
     * @param icon  The Windows path of the icon to set.
     *
     * @throws IOException if an I/O error occurs when reading or writing.
     */
    public fun setIcon(icon: Icon)
}
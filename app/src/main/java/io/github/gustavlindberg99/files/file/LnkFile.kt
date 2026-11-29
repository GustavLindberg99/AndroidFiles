package io.github.gustavlindberg99.files.file

import android.graphics.drawable.Drawable
import android.graphics.drawable.LayerDrawable
import android.widget.Toast
import androidx.appcompat.content.res.AppCompatResources
import io.github.gustavlindberg99.files.activity.App
import io.github.gustavlindberg99.files.BuildConfig
import io.github.gustavlindberg99.files.R
import io.github.gustavlindberg99.files.activity.FileExplorerActivity
import io.github.gustavlindberg99.files.filesystem.FileSystem
import io.github.gustavlindberg99.files.preferences.Icon
import mslinks.ShellLink
import mslinks.ShellLinkException
import java.io.IOException

/**
 * Represents a .lnk shortcut.
 *
 * @param _fileSystem   The file system that this directory is in.
 * @param _relativePath The path of this directory relative to the root of the file system.
 */
class LnkFile(
    private val _fileSystem: FileSystem,
    private val _relativePath: String
) : GeneralFile(_fileSystem, _relativePath) {
    private val _lnk: ShellLink? by lazy {
        try {
            ShellLink(this._fileSystem.fileObjectFromPath(this._relativePath))
        }
        catch (_: IOException) {
            null
        }
        catch (_: ShellLinkException) {
            null
        }
    }

    public override fun icon(): Drawable {
        val lnk = this._lnk
        val customIcon: Drawable? =
            if (lnk == null) null
            else Icon(
                lnk.iconLocation + "," + lnk.header.iconIndex,
                this.parentFolder() as? Directory
            ).drawable
        val target = this.target()
        val mainIcon: Drawable =
            customIcon ?: if (target != null && target != this) target.icon()
            else AppCompatResources.getDrawable(App.context, R.drawable.file)!!
        val shortcutIcon = AppCompatResources.getDrawable(App.context, R.drawable.shortcut)
        return LayerDrawable(arrayOf(mainIcon, shortcutIcon))
    }

    public override fun open(activity: FileExplorerActivity) {
        if (this.fileType().openWith()?.packageName != BuildConfig.APPLICATION_ID) {
            return super.open(activity)
        }

        val target = this.target()
        val lnk = this._lnk
        if (lnk == null) {
            Toast.makeText(
                activity,
                R.string.failedToOpen,
                Toast.LENGTH_SHORT
            ).show()
        }
        else if (target == null) {
            Toast.makeText(
                activity,
                String.format(
                    activity.getString(R.string.targetDoesNotExist),
                    lnk.resolveTarget()
                ),
                Toast.LENGTH_SHORT
            ).show()
        }
        else {
            target.open(activity)
        }
    }

    /**
     * Gets the target of the LNK file as it says in the file, even if it's another LNK file.
     *
     * @return  The target as a FileOrFolder object, or null if the target doesn't exist.
     */
    private fun directTarget(): FileOrFolder? {
        val targetWindowsPath = this._lnk?.resolveTarget() ?: return null
        val targetAndroidPath = targetWindowsPath
            .replace('\\', '/')
            .replace(
                Regex("""^[A-Z]:"""),
                this.parentFolder()?.drive()?.absolutePath() ?: return null
            )
        return FileOrFolder.fromPath(targetAndroidPath)
    }

    /**
     * Gets the target of the LNK file after following all links.
     *
     * @return  The target as a FileOrFolder object, or null if the target doesn't exist or is a circular reference. Guaranteed not to be an instance of LnkFile.
     */
    public fun target(): FileOrFolder? {
        var target: FileOrFolder = this
        do {
            if (target !is LnkFile) {
                return target
            }
            target = target.directTarget() ?: return null
        } while (target != this)
        return null
    }
}
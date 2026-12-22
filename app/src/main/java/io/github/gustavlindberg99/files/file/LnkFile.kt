package io.github.gustavlindberg99.files.file

import android.graphics.drawable.Drawable
import android.graphics.drawable.LayerDrawable
import android.util.Log
import android.widget.Toast
import androidx.appcompat.content.res.AppCompatResources
import androidx.lifecycle.lifecycleScope
import com.github.gustavlindberg99.androidsuspendutils.launch
import io.github.gustavlindberg99.files.activity.App
import io.github.gustavlindberg99.files.BuildConfig
import io.github.gustavlindberg99.files.R
import io.github.gustavlindberg99.files.activity.FileExplorerActivity
import io.github.gustavlindberg99.files.filesystem.FileSystem
import io.github.gustavlindberg99.files.filesystem.LocalFileSystem
import io.github.gustavlindberg99.files.preferences.Icon
import mslinks.ShellLink
import mslinks.ShellLinkException
import java.io.File
import java.io.IOException

/**
 * Represents a .lnk shortcut.
 *
 * @param fileSystem    The file system that this directory is in.
 * @param _relativePath The path of this directory relative to the root of the file system.
 * @param size          The size of the file in bytes.
 */
class LnkFile(
    public override val fileSystem: FileSystem,
    protected override val _relativePath: String,
    public override val size: Long
) : GeneralFile(fileSystem, _relativePath, size) {
    private var _lnk: ShellLink? = null

    public override fun icon(): Drawable {
        val lnk = this.lnkSync()
        val customIcon: Drawable? =
            if (lnk == null) null
            else Icon(
                lnk.iconLocation + "," + lnk.header.iconIndex,
                this.parentFolder()?.absolutePath()
            ).drawable
        val targetAbsolutePath = this.directTarget { lnk }
        val target =
            if (targetAbsolutePath == null) null
            else LocalFileSystem.fileFromPathSync(targetAbsolutePath.removePrefix("/"))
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

        activity.lifecycleScope.launch {
            val target = this.target()
            val lnk = this.lnk()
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
                    activity.getString(R.string.targetDoesNotExist, lnk.resolveTarget()),
                    Toast.LENGTH_SHORT
                ).show()
            }
            else {
                target.open(activity)
            }
        }
    }

    /**
     * Gets the target of the LNK file after following all links.
     *
     * @return  The target as a FileOrFolder object, or null if the target doesn't exist or is a circular reference. Guaranteed not to be an instance of LnkFile.
     */
    public suspend fun target(): FileOrFolder? {
        var target: FileOrFolder = this
        do {
            if (target !is LnkFile) {
                return target
            }
            val targetAbsolutePath = target.directTarget { target.lnk() } ?: return null
            target = FileOrFolder.fromPath(targetAbsolutePath) ?: return null
        } while (target != this)
        return null
    }

    /**
     * Gets the target of the LNK file as it says in the file, even if it's another LNK file.
     *
     * @param lnk   A callback returning a [ShellLink] object, may be suspend.
     *
     * @return  The absolute path of the target as a FileOrFolder object, or null if the target doesn't exist.
     */
    private inline fun directTarget(lnk: () -> ShellLink?): String? {
        val targetWindowsPath = lnk()?.resolveTarget() ?: return null
        val targetAndroidPath = targetWindowsPath
            .replace('\\', '/')
            .replace(
                Regex("""^[A-Z]:"""),
                App.driveFromPath(this.absolutePath()) ?: return null
            )
        return targetAndroidPath
    }

    /**
     * Parses a [File] into a [ShellLink].
     *
     * @param file  The file to parse.
     *
     * @return The [ShellLink], or null if parsing the lnk file failed.
     */
    private fun parseShellLink(file: File): ShellLink? {
        try {
            return ShellLink(file)
        }
        catch (e: IOException) {
            Log.w(this.javaClass.name, e.message, e)
            return null
        }
        catch (e: ShellLinkException) {
            Log.w(this.javaClass.name, e.message, e)
            return null
        }
    }

    /**
     * Gets the [ShellLink] object for this LNK file.
     *
     * @return The [ShellLink] object, or null if parsing failed.
     */
    private suspend fun lnk(): ShellLink? {
        this._lnk = this._lnk
            ?: parseShellLink(this.fileSystem.fileObjectFromPath(this._relativePath))
        return this._lnk
    }

    /**
     * Gets the [ShellLink] object for this LNK file synchronously. Fails if parsing is only possible asynchronously, so should only be used where failure is acceptable even for valid LNK files, for example for the icon.
     *
     * @return The [ShellLink] object, or null if parsing failed or is not possible synchronously.
     */
    private fun lnkSync(): ShellLink? {
        if (this.fileSystem is LocalFileSystem) {
            this._lnk = this._lnk
                ?: parseShellLink(this.fileSystem.fileObjectFromPathSync(this._relativePath))
        }
        return this._lnk
    }
}
package io.github.gustavlindberg99.files.file

import android.content.Intent
import android.graphics.drawable.Drawable
import android.graphics.drawable.LayerDrawable
import androidx.appcompat.content.res.AppCompatResources
import com.github.vincentrussell.ini.Ini
import io.github.gustavlindberg99.files.activity.App
import io.github.gustavlindberg99.files.BuildConfig
import io.github.gustavlindberg99.files.R
import io.github.gustavlindberg99.files.activity.FileExplorerActivity
import io.github.gustavlindberg99.files.filesystem.FileSystem
import java.io.IOException
import androidx.core.net.toUri

/**
 * Represents an internet shortcut.
 *
 * @param _fileSystem   The file system that this directory is in.
 * @param _relativePath The path of this directory relative to the root of the file system.
 */
class UrlFile(
    private val _fileSystem: FileSystem,
    private val _relativePath: String
) : GeneralFile(_fileSystem, _relativePath) {
    public override fun icon(): Drawable {
        val mainIcon = super.icon()
        val shortcutIcon = AppCompatResources.getDrawable(App.context, R.drawable.shortcut)
        return LayerDrawable(arrayOf(mainIcon, shortcutIcon))
    }

    public override fun open(activity: FileExplorerActivity) {
        if (this.fileType().openWith()?.packageName != BuildConfig.APPLICATION_ID) {
            return super.open(activity)
        }

        val target = this.targetUrl().toUri()
        val browserIntent = Intent(Intent.ACTION_VIEW, target)
        activity.startActivity(browserIntent)
    }

    /**
     * Gets the target of this internet shortcut.
     *
     * @return The URL target of this internet shortcut as a string.
     *
     * @throws IOException if the URL file is invalid.
     */
    public fun targetUrl(): String {
        val ini = Ini()
        this._fileSystem.inputStreamFromPath(this._relativePath).use { ini.load(it) }
        val url: Any? = ini.getValue("InternetShortcut", "URL")
        if (url !is String) {
            throw IOException("URL is missing or has the wrong type")
        }
        return url
    }
}
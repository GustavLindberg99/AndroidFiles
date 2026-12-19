package io.github.gustavlindberg99.files.file

import android.graphics.drawable.Drawable
import androidx.appcompat.content.res.AppCompatResources
import io.github.gustavlindberg99.files.R
import io.github.gustavlindberg99.files.activity.App
import io.github.gustavlindberg99.files.filesystem.TrashFileSystem
import java.io.IOException

class Trash(
    fileSystem: TrashFileSystem,
    relativePath: String
) : Directory(fileSystem, relativePath) {
    public override fun name(): String {
        return App.context.getString(R.string.trash)
    }

    public override fun hidden(): Boolean {
        return false
    }

    public override fun icon(): Drawable {
        val isEmpty = try {
            this.files().isEmpty()
        }
        catch (_: IOException) {
            true
        }
        return AppCompatResources.getDrawable(
            App.context,
            if (isEmpty) R.drawable.emptytrash
            else R.drawable.trash
        )!!
    }

    public override suspend fun move(absoluteDestinationPath: String) {
        throw IOException("The trash can't be moved")
    }

    public override suspend fun copyTo(absoluteDestinationPath: String) {
        throw IOException("The trash can't be copied")
    }
}
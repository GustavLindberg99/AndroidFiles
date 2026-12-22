package io.github.gustavlindberg99.files.file

import android.graphics.drawable.Drawable
import androidx.appcompat.content.res.AppCompatResources
import io.github.gustavlindberg99.files.R
import io.github.gustavlindberg99.files.activity.App
import io.github.gustavlindberg99.files.filesystem.TrashFileSystem
import kotlinx.parcelize.Parcelize
import java.io.IOException

@Parcelize
class Trash(
    public override val fileSystem: TrashFileSystem
) : Directory(fileSystem, "") {
    public override fun name(): String {
        return App.context.getString(R.string.trash)
    }

    public override fun hidden(): Boolean {
        return false
    }

    public override fun icon(): Drawable {
        return AppCompatResources.getDrawable(
            App.context,
            if (this.fileSystem.isEmpty) R.drawable.emptytrash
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
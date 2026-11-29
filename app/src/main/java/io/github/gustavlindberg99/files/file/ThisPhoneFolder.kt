package io.github.gustavlindberg99.files.file

import android.graphics.drawable.Drawable
import android.os.Build
import androidx.appcompat.content.res.AppCompatResources
import io.github.gustavlindberg99.files.activity.App
import io.github.gustavlindberg99.files.R
import io.github.gustavlindberg99.files.filesystem.LocalFileSystem
import java.io.IOException
import java.io.InputStream
import java.nio.file.attribute.FileTime

/**
 * Represents the This Phone folder.
 */
object ThisPhoneFolder : Folder {
    public override fun equals(other: Any?): Boolean {
        return other is ThisPhoneFolder
    }

    public override fun hashCode(): Int {
        return this.absolutePath().hashCode()
    }

    override fun toString(): String {
        return this::class.simpleName!!
    }

    public override fun absolutePath(): String {
        return "/"
    }

    public override fun baseName(): String {
        return this.name()
    }

    public override fun extension(): String {
        return ""
    }

    public override fun name(): String {
        return App.context.getString(R.string.thisPhone)
    }

    public override fun typeName(): String {
        return Build.MODEL
    }

    public override fun hidden(): Boolean {
        return false
    }

    public override fun files(): Set<FileOrFolder> {
        return LocalFileSystem
            .sdCardPaths()
            .map { Drive(LocalFileSystem, it.removePrefix("/")) }
            .toSet()
    }

    public override suspend fun createEmptyDirectory(relativePath: String) {
        throw IOException("Cannot create a directory in the \"This phone\" folder")
    }

    public override suspend fun writeInputStreamToFile(inputStream: InputStream, relativePath: String) {
        throw IOException("Cannot create a file in the \"This phone\" folder")
    }

    public override fun icon(): Drawable {
        return AppCompatResources.getDrawable(App.context, R.drawable.phone)!!
    }

    public override fun parentFolder(): Folder? {
        return null
    }

    public override fun lastModified(): FileTime? {
        return null
    }

    public override fun drive(): Drive? {
        return null
    }

    public override suspend fun delete() {
        throw IOException(App.context.getString(R.string.cannotDeleteThisPhoneFolder))
    }

    public override suspend fun move(absoluteDestinationPath: String) {
        throw IOException(App.context.getString(R.string.cannotMoveThisPhoneFolder))
    }

    public override suspend fun rename(newName: String) {
        throw IOException(App.context.getString(R.string.cannotRenameThisPhoneFolder))
    }

    public override suspend fun copyTo(absoluteDestinationPath: String) {
        throw IOException(App.context.getString(R.string.cannotCopyThisPhoneFolder))
    }
}
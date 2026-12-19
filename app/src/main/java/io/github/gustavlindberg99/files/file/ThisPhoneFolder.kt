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

    public override fun files(): Collection<FileOrFolder> {
        return LocalFileSystem
            .sdCardPaths()
            .map { Drive(LocalFileSystem, it.removePrefix("/")) }
    }

    public override suspend fun createEmptyDirectory(relativePath: String) {
        throw IOException("Cannot create a directory in the \"This phone\" folder")
    }

    public override suspend fun writeInputStreamToFile(
        inputStream: InputStream,
        relativePath: String
    ) {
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

    public override fun originalLocation(): String? {
        return null
    }

    public override fun deletionDate(): FileTime? {
        return null
    }

    public override fun drive(): Drive? {
        return null
    }

    public override suspend fun delete() {
        this.deletePermanently()
    }

    public override suspend fun deletePermanently() {
        throw IOException("The \"This phone\" folder can't be deleted")
    }

    public override suspend fun move(absoluteDestinationPath: String) {
        throw IOException("The \"This phone\" folder can't be moved")
    }

    public override suspend fun rename(newName: String) {
        throw IOException("The \"This phone\" folder can't be renamed")
    }

    public override suspend fun copyTo(absoluteDestinationPath: String) {
        throw IOException("The \"This phone\" folder can't be copied")
    }
}
package io.github.gustavlindberg99.files.file

import android.graphics.drawable.Drawable
import android.os.Environment
import android.os.StatFs
import androidx.appcompat.content.res.AppCompatResources
import io.github.gustavlindberg99.files.activity.App
import io.github.gustavlindberg99.files.R
import io.github.gustavlindberg99.files.filesystem.FileSystem
import io.github.gustavlindberg99.files.filesystem.LocalFileSystem
import kotlinx.parcelize.Parcelize
import java.io.IOException

/**
 * Represents a drive (i.e. the internal storage or an external SD card).
 *
 * @param fileSystem    The file system that this directory is in.
 * @param _relativePath The path of this directory relative to the root of the file system.
 */
@Parcelize
class Drive(
    public override val fileSystem: FileSystem,
    protected override val _relativePath: String
) : Directory(fileSystem, _relativePath) {
    public override fun name(): String {
        if (this.isInternalStorage()) {
            return App.context.getString(R.string.internalStorage)
        }
        else {
            return super.name()
        }
    }

    public override fun typeName(): String {
        return App.context.getString(R.string.internalStorage)
    }

    public override fun hidden(): Boolean {
        return false
    }

    public override fun icon(): Drawable {
        return AppCompatResources.getDrawable(
            App.context,
            if (this.isInternalStorage()) R.drawable.systemdrive
            else R.drawable.drive
        )!!
    }

    public override fun parentFolder(): Folder {
        return ThisPhoneFolder
    }

    public override suspend fun delete() {
        this.deletePermanently()
    }

    public override suspend fun deletePermanently() {
        throw IOException("SD cards can't be deleted")
    }

    public override suspend fun move(absoluteDestinationPath: String) {
        throw IOException("SD cards can't be moved")
    }

    public override suspend fun copyTo(absoluteDestinationPath: String) {
        throw IOException("Drives can't be copied")
    }

    /**
     * Checks if this drive is the internal storage drive.
     *
     * @return True if it's the internal storage drive, false if it's an external SD card.
     */
    private fun isInternalStorage(): Boolean {
        return this.absolutePath() == Environment.getExternalStorageDirectory().absolutePath
    }

    /**
     * Gets the free disk space on the drive.
     *
     * @return The free disk space in bytes.
     */
    public fun freeDiskSpace(): Long {
        val stat = StatFs(this.absolutePath())
        return stat.availableBytes
    }

    /**
     * Gets the total disk space on the drive (free and occupied).
     *
     * @return The total disk space in bytes.
     */
    public fun totalDiskSpace(): Long {
        val stat = StatFs(this.absolutePath())
        return stat.totalBytes
    }

    companion object {
        /**
         * Gets the internal storage folder.
         *
         * @return The internal storage folder.
         */
        public fun internalStorageFolder(): Drive {
            return Drive(
                LocalFileSystem,
                Environment.getExternalStorageDirectory().absolutePath.removePrefix("/")
            )
        }
    }
}
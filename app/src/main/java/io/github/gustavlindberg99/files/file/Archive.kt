package io.github.gustavlindberg99.files.file

import io.github.gustavlindberg99.files.BuildConfig
import io.github.gustavlindberg99.files.activity.FileExplorerActivity
import io.github.gustavlindberg99.files.filesystem.ArchiveFileSystem
import io.github.gustavlindberg99.files.filesystem.FileSystem
import io.github.gustavlindberg99.files.filesystem.SevenZFileSystem
import io.github.gustavlindberg99.files.filesystem.TarFileSystem
import io.github.gustavlindberg99.files.filesystem.ZipFileSystem
import kotlinx.parcelize.IgnoredOnParcel
import kotlinx.parcelize.Parcelize
import java.io.InputStream

/**
 * Abstract class representing any archive.
 *
 * @param fileSystem    The file system that this archive itself is in.
 * @param _relativePath The path of this archive relative to the root of the parent file system.
 * @param size          The size of the file in bytes.
 */
@Parcelize
class Archive(
    public override val fileSystem: FileSystem,
    protected override val _relativePath: String,
    public override val size: Long
) : GeneralFile(fileSystem, _relativePath, size), Folder {
    @IgnoredOnParcel    // Will be recalculated if an Archive object is created from a parcel
    public val archiveFileSystem: ArchiveFileSystem<*> by lazy {
        when (this.extension()) {
            "7z" -> SevenZFileSystem(this)
            "tar" -> TarFileSystem(this)
            "zip" -> ZipFileSystem(this)
            else -> throw IllegalStateException("Unknown archive file extension")
        }
    }

    public override fun open(activity: FileExplorerActivity) {
        if (this.fileType().openWith()?.packageName == BuildConfig.APPLICATION_ID) {
            super<Folder>.open(activity)
        }
        else {
            super<GeneralFile>.open(activity)
        }
    }

    public override suspend fun files(): Collection<FileOrFolder> {
        return this.archiveFileSystem.filesInDirectory("")
    }

    public override suspend fun createEmptyDirectory(relativePath: String) {
        this.archiveFileSystem.createEmptyDirectory(relativePath)
    }

    public override suspend fun writeInputStreamToFile(
        inputStream: InputStream,
        relativePath: String
    ) {
        this.archiveFileSystem.writeToFile(inputStream to relativePath)
    }
}
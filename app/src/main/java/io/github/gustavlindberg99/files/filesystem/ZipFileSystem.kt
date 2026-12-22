package io.github.gustavlindberg99.files.filesystem

import io.github.gustavlindberg99.files.file.Archive
import io.github.gustavlindberg99.files.utils.WithCloseable
import io.github.gustavlindberg99.files.utils.inputStreamWithCloseable
import io.github.gustavlindberg99.files.utils.tryUse
import kotlinx.parcelize.Parcelize
import org.apache.commons.compress.archivers.zip.ZipArchiveEntry
import org.apache.commons.compress.archivers.zip.ZipFile
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.nio.file.attribute.FileTime
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * A file system for the files in a ZIP archive.
 *
 * @param _archive  The archive to use as a root for this file system.
 *
 * @throws IOException if parsing the ZIP file failed.
 */
@Parcelize
class ZipFileSystem(private val _archive: Archive) : ArchiveFileSystem<ZipOutputStream>(_archive) {
    public override suspend fun inputStreamFromPath(relativePath: String): InputStream {
        this.entryFromPath(relativePath).tryUse { [entry, zipFile] ->
            if (entry == null) {
                throw FileNotFoundException("File not found in archive: $relativePath")
            }
            return inputStreamWithCloseable(zipFile.getInputStream(entry), zipFile)
        }
    }

    public override suspend fun fileIsDirectory(relativePath: String): Boolean {
        this.zipFile().use { zipFile ->
            val entry = zipFile.entries.toList().find { parseEntryPath(it.name) == relativePath }
            if (entry == null) {
                return this.entryPaths().any { it.startsWith("$relativePath/") }
            }
            else {
                return entry.isDirectory
            }
        }
    }

    public override suspend fun fileLastModified(relativePath: String): FileTime? {
        return this.entryFromPath(relativePath).use { it.value?.lastModifiedTime }
    }

    public override suspend fun fileSize(relativePath: String): Long {
        return this.entryFromPath(relativePath).use { it.value?.size }
            ?: throw FileNotFoundException("File not found")
    }

    public override suspend fun compressedFileSize(path: String): Long {
        return this.entryFromPath(path).use { it.value?.compressedSize }
            ?: throw FileNotFoundException("File not found")
    }

    public override suspend fun entryPaths(): Set<String> {
        return this.zipFile().use { zipFile ->
            zipFile.entries.toList().map { parseEntryPath(it.name) }.toSet()
        }
    }

    protected override fun createOutputStream(file: File): ZipOutputStream {
        return ZipOutputStream(FileOutputStream(file))
    }

    protected override suspend fun copyToOutputStream(
        outputStream: ZipOutputStream,
        excludedPaths: Collection<String>
    ) {
        this.zipFile().use { zipFile ->
            for (entry in zipFile.entries) {
                val relativePath = parseEntryPath(entry.name)
                if (relativePath in excludedPaths) {
                    continue
                }
                val inputStream =
                    if (entry.isDirectory) null else zipFile.getInputStream(entry)
                // The use extension is defined on InputStream?, so if input stream is null it will still run and pass null to putEntryToOutputStream
                inputStream.use {
                    this.putEntryToOutputStream(outputStream, relativePath, inputStream)
                }
            }
        }
    }

    protected override fun putEntryToOutputStream(
        outputStream: ZipOutputStream,
        path: String,
        inputStream: InputStream?
    ) {
        if (inputStream == null) {
            outputStream.putNextEntry(ZipEntry("$path/"))
        }
        else {
            outputStream.putNextEntry(ZipEntry(path))
            inputStream.copyTo(outputStream)
        }
        outputStream.closeEntry()
    }

    /**
     * Gets the entry from the given path.
     *
     * @param path  The path of the entry relative to the file system's root.
     *
     * @return A [WithCloseable] with the entry and the corresponding [ZipFile]. Must be closed by the caller.
     */
    private suspend fun entryFromPath(path: String): WithCloseable<ZipArchiveEntry?, ZipFile> {
        val zipFile = this.zipFile()
        val entry = this.zipFile().tryUse { zipFile ->
            zipFile.entries.toList().find { parseEntryPath(it.name) == path }
        }
        return WithCloseable(entry, zipFile)
    }

    /**
     * Reads this zip file and returns a ZipFile object.
     *
     * @return The ZipFile object. Must be closed by the caller.
     */
    private suspend fun zipFile() = ZipFile.Builder().setFile(this._archive.fileObject()).get()
}
package io.github.gustavlindberg99.files.filesystem

import io.github.gustavlindberg99.files.file.Archive
import io.github.gustavlindberg99.files.utils.WithCloseable
import io.github.gustavlindberg99.files.utils.inputStreamWithCloseable
import io.github.gustavlindberg99.files.utils.tryUse
import kotlinx.parcelize.Parcelize
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.apache.commons.compress.archivers.tar.TarFile
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.nio.file.attribute.FileTime

/**
 * A file system for the files in a TAR archive.
 *
 * @param _archive  The archive to use as a root for this file system.
 *
 * @throws IOException if parsing the TAR file failed.
 */
@Parcelize
class TarFileSystem(
    private val _archive: Archive
) : ArchiveFileSystem<TarArchiveOutputStream>(_archive) {
    public override suspend fun inputStreamFromPath(relativePath: String): InputStream {
        this.entryFromPath(relativePath).tryUse { [entry, tarFile] ->
            if (entry == null) {
                throw FileNotFoundException("File not found in archive: $relativePath")
            }
            return inputStreamWithCloseable(tarFile.getInputStream(entry), tarFile)
        }
    }

    public override suspend fun fileIsDirectory(relativePath: String): Boolean {
        this.tarFile().use { tarFile ->
            val entry = tarFile.entries.toList().find { parseEntryPath(it.name) == relativePath }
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
        return this.entryFromPath(relativePath).use { it.value?.realSize }
            ?: throw FileNotFoundException("File not found")
    }

    public override suspend fun compressedFileSize(path: String): Long {
        return this.entryFromPath(path).use { it.value?.size }
            ?: throw FileNotFoundException("File not found")
    }

    public override suspend fun entryPaths(): Set<String> {
        return this.tarFile().use { tarFile ->
            tarFile.entries.toList().map { parseEntryPath(it.name) }.toSet()
        }
    }

    protected override fun createOutputStream(file: File): TarArchiveOutputStream {
        return TarArchiveOutputStream(FileOutputStream(file))
    }

    protected override suspend fun copyToOutputStream(
        outputStream: TarArchiveOutputStream,
        excludedPaths: Collection<String>
    ) {
        this.tarFile().use { tarFile ->
            for (entry in tarFile.entries) {
                val relativePath = parseEntryPath(entry.name)
                if (relativePath in excludedPaths) {
                    continue
                }
                val inputStream =
                    if (entry.isDirectory) null else tarFile.getInputStream(entry)
                // The use extension is defined on InputStream?, so if input stream is null it will still run and pass null to putEntryToOutputStream
                inputStream.use {
                    this.putEntryToOutputStream(outputStream, relativePath, inputStream)
                }
            }
        }
    }

    protected override fun putEntryToOutputStream(
        outputStream: TarArchiveOutputStream,
        path: String,
        inputStream: InputStream?
    ) {
        if (inputStream == null) {
            outputStream.putArchiveEntry(TarArchiveEntry("$path/"))
        }
        else {
            val bytes = inputStream.readBytes()
            val entry = TarArchiveEntry(path)
            entry.size = bytes.size.toLong()
            outputStream.putArchiveEntry(entry)
            outputStream.write(bytes)
        }
        outputStream.closeArchiveEntry()
    }

    /**
     * Gets the entry from the given path.
     *
     * @param path  The path of the entry relative to the file system's root.
     *
     * @return A [WithCloseable] with the entry and the corresponding [TarFile]. Must be closed by the caller.
     */
    private suspend fun entryFromPath(path: String): WithCloseable<TarArchiveEntry?, TarFile> {
        val tarFile = this.tarFile()
        val entry = tarFile.tryUse { tarFile ->
            tarFile.entries.toList().find { parseEntryPath(it.name) == path }
        }
        return WithCloseable(entry, tarFile)
    }

    /**
     * Reads this tar file and returns a TarFile object.
     *
     * @return The TarFile object. Must be closed by the caller.
     */
    private suspend fun tarFile() = TarFile(this._archive.fileObject())
}
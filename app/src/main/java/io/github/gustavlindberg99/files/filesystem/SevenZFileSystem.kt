package io.github.gustavlindberg99.files.filesystem

import io.github.gustavlindberg99.files.file.Archive
import io.github.gustavlindberg99.files.utils.WithCloseable
import io.github.gustavlindberg99.files.utils.inputStreamWithCloseable
import io.github.gustavlindberg99.files.utils.tryUse
import kotlinx.parcelize.Parcelize
import org.apache.commons.compress.archivers.sevenz.SevenZArchiveEntry
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import org.apache.commons.compress.archivers.sevenz.SevenZOutputFile
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.nio.file.attribute.FileTime

/**
 * A file system for the files in a 7Z archive.
 *
 * @param _archive  The archive to use as a root for this file system.
 *
 * @throws IOException if parsing the 7Z file failed.
 */
@Parcelize
class SevenZFileSystem(
    private val _archive: Archive
) : ArchiveFileSystem<SevenZOutputFile>(_archive) {
    public override suspend fun inputStreamFromPath(relativePath: String): InputStream {
        this.entryFromPath(relativePath).tryUse { [entry, sevenZFile] ->
            if (entry == null) {
                throw FileNotFoundException("File not found in archive: $relativePath")
            }
            return inputStreamWithCloseable(sevenZFile.getInputStream(entry), sevenZFile)
        }
    }

    public override suspend fun fileIsDirectory(relativePath: String): Boolean {
        this.sevenZFile().use { sevenZFile ->
            val entry = sevenZFile.entries.toList().find { parseEntryPath(it.name) == relativePath }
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

    public override suspend fun compressedFileSize(path: String): Long? {
        // In 7Z files the compressed size is not well-defined since the 7Z format compresses multiple files together and not each file individually.
        return null
    }

    public override suspend fun entryPaths(): Set<String> {
        return this.sevenZFile().use { sevenZFile ->
            sevenZFile.entries.toList().map { parseEntryPath(it.name) }.toSet()
        }
    }

    protected override fun createOutputStream(file: File): SevenZOutputFile {
        return SevenZOutputFile(file)
    }

    protected override suspend fun copyToOutputStream(
        outputStream: SevenZOutputFile,
        excludedPaths: Collection<String>
    ) {
        this.sevenZFile().use { sevenZFile ->
            for (entry in sevenZFile.entries) {
                val relativePath = parseEntryPath(entry.name)
                if (relativePath in excludedPaths) {
                    continue
                }
                val inputStream =
                    if (entry.isDirectory) null else sevenZFile.getInputStream(entry)
                // The use extension is defined on InputStream?, so if input stream is null it will still run and pass null to putEntryToOutputStream
                inputStream.use {
                    this.putEntryToOutputStream(outputStream, relativePath, inputStream)
                }
            }
        }
    }

    protected override fun putEntryToOutputStream(
        outputStream: SevenZOutputFile,
        path: String,
        inputStream: InputStream?
    ) {
        val entry = SevenZArchiveEntry()
        if (inputStream == null) {
            entry.name = "$path/"
            entry.isDirectory = true
            entry.setHasStream(false)
            outputStream.putArchiveEntry(entry)
        }
        else {
            entry.name = path
            outputStream.putArchiveEntry(entry)
            outputStream.write(inputStream)
        }
        outputStream.closeArchiveEntry()
    }

    /**
     * Gets the entry from the given path.
     *
     * @param path  The path of the entry relative to the file system's root.
     *
     * @return A [WithCloseable] with the entry and the corresponding [SevenZFile]. Must be closed by the caller.
     */
    private suspend fun entryFromPath(path: String): WithCloseable<SevenZArchiveEntry?, SevenZFile> {
        val sevenZFile = this.sevenZFile()
        val entry = sevenZFile.tryUse {
            sevenZFile.entries.toList().find { parseEntryPath(it.name) == path }
        }
        return WithCloseable(entry, sevenZFile)
    }

    /**
     * Reads this 7z file and returns a SevenZFile object.
     *
     * @return The SevenZFile object. Must be closed by the caller.
     */
    private suspend fun sevenZFile() = SevenZFile.Builder().setFile(this._archive.fileObject()).get()
}
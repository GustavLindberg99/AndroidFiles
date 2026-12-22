package io.github.gustavlindberg99.files

import io.github.gustavlindberg99.files.file.Archive
import io.github.gustavlindberg99.files.file.Directory
import io.github.gustavlindberg99.files.file.FileOrFolder
import io.github.gustavlindberg99.files.file.GeneralFile
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import kotlin.test.assertIs

@RunWith(Parameterized::class)
class ArchiveTest(private val archiveName: String) : TestBase() {
    companion object {
        @Parameterized.Parameters
        @JvmStatic
        fun data(): Collection<Array<Any>> =
            listOf(arrayOf("archive.7z"), arrayOf("archive.tar"), arrayOf("archive.zip"))
    }

    @Test
    fun filesTest() = runTest {
        val archive = fileSystem.fileFromPath(archiveName) as Archive
        val expectedFiles = setOf(
            "/$archiveName/hello.txt",
            "/$archiveName/directory",
            "/$archiveName/empty directory",
            "/$archiveName/embedded.zip"
        )
        assertEquals(expectedFiles, archive.files().map { it.absolutePath() }.toSet())
    }

    @Test
    fun filesInDirectoryTest() = runTest {
        val archive = fileSystem.fileFromPath(archiveName) as Archive

        val directory = archive.files().find { it.name() == "directory" } as Directory
        assertEquals(
            setOf("/$archiveName/directory/blake.jpg", "/$archiveName/directory/embedded2.tar"),
            directory.files().map { it.absolutePath() }.toSet()
        )

        val emptyDirectory = archive.files().find { it.name() == "empty directory" } as Directory
        assertEquals(emptySet<FileOrFolder>(), emptyDirectory.files())
    }

    @Test
    fun fileSizeTest() = runTest {
        val archive = fileSystem.fileFromPath(archiveName) as Archive
        val directory = archive.files().find { it.name() == "directory" } as Directory
        val file = directory.files().find { it.name() == "blake.jpg" } as GeneralFile
        val expectedCompressedSize: Long? = when (archive.extension()) {
            "7z" -> null
            "tar" -> 2634231    // The tar format doesn't support compression.
            "zip" -> 2630687
            else -> throw IllegalStateException("Unknown archive file extension")
        }
        assertEquals(2634231, file.size)
        assertEquals(expectedCompressedSize, file.compressedSize())
    }

    @Test
    fun embeddedArchivesTest() = runTest {
        val archive = fileSystem.fileFromPath(archiveName) as Archive
        val embeddedArchive = archive.files().find { it.name() == "embedded.zip" } as Archive
        assertEquals(
            setOf("/$archiveName/embedded.zip/hello2.txt"),
            embeddedArchive.files().map { it.absolutePath() }.toSet()
        )
    }

    @Test
    fun parentFolderTest() = runTest {
        val archive = fileSystem.fileFromPath(archiveName) as Archive
        val embeddedArchive = archive.files().find { it.name() == "embedded.zip" } as Archive
        val embeddedFile = embeddedArchive.files().find { it.name() == "hello2.txt" } as GeneralFile
        val directory = archive.files().find { it.name() == "directory" } as Directory
        val file = directory.files().find { it.name() == "blake.jpg" } as GeneralFile

        assertEquals(archive, embeddedArchive.parentFolder())
        assertEquals(embeddedArchive, embeddedFile.parentFolder())
        assertEquals(archive, directory.parentFolder())
        assertEquals(directory, file.parentFolder())
    }

    @Test
    fun overwriteFileTest() = runTest {
        val archive = fileSystem.fileFromPath(archiveName) as Archive
        val file = archive.files().find { it.name() == "hello.txt" } as GeneralFile

        // Write to the text file
        val textToWrite = "Hello Overwrite File Test!"
        textToWrite.toByteArray(Charsets.UTF_8).inputStream().use { file.overwriteWith(it) }

        // Check that the contents has been updated
        val textRead = file.inputStream().use { it.readAllBytes() }.toString(Charsets.UTF_8)
        assertEquals(textToWrite, textRead)

        // Check that the other files are still there and have been left untouched
        val expectedFiles = setOf(
            "/$archiveName/hello.txt",
            "/$archiveName/directory",
            "/$archiveName/empty directory",
            "/$archiveName/embedded.zip"
        )
        assertEquals(expectedFiles, archive.files().map { it.absolutePath() }.toSet())
        val emptyDirectory = archive.files().find { it.name() == "empty directory" }
        assertIs<Directory>(emptyDirectory)
        val embeddedArchive = archive.files().find { it.name() == "embedded.zip" } as Archive
        assertEquals(
            setOf("/$archiveName/embedded.zip/hello2.txt"),
            embeddedArchive.files().map { it.absolutePath() }.toSet()
        )
    }

    @Test
    fun createEmptyDirectoryTest() = runTest {
        val archive = fileSystem.fileFromPath(archiveName) as Archive

        // Create the empty directory
        archive.createEmptyDirectory("test")

        // Check that the empty directory has been added
        val expectedFiles = setOf(
            "/$archiveName/hello.txt",
            "/$archiveName/directory",
            "/$archiveName/empty directory",
            "/$archiveName/embedded.zip",
            "/$archiveName/test"
        )
        assertEquals(expectedFiles, archive.files().map { it.absolutePath() }.toSet())
        val testDirectory = archive.files().find { it.name() == "test" }
        assertIs<Directory>(testDirectory)

        // Check that the other files have been left untouched
        val emptyDirectory = archive.files().find { it.name() == "empty directory" }
        assertIs<Directory>(emptyDirectory)
        val embeddedArchive = archive.files().find { it.name() == "embedded.zip" } as Archive
        assertEquals(
            setOf("/$archiveName/embedded.zip/hello2.txt"),
            embeddedArchive.files().map { it.absolutePath() }.toSet()
        )
    }

    @Test
    fun createEmptySubDirectoryTest() = runTest {
        val archive = fileSystem.fileFromPath(archiveName) as Archive
        val directory = archive.files().find { it.name() == "directory" } as Directory

        // Create the empty directory
        directory.createEmptyDirectory("test")

        // Check that the empty directory has been added
        val expectedSubDirectoryFiles = setOf(
            "/$archiveName/directory/blake.jpg",
            "/$archiveName/directory/embedded2.tar",
            "/$archiveName/directory/test"
        )
        assertEquals(expectedSubDirectoryFiles, directory.files().map { it.absolutePath() }.toSet())
        val testDirectory = directory.files().find { it.name() == "test" }
        assertIs<Directory>(testDirectory)

        // Check that the other files are still there and have been left untouched
        val expectedFiles = setOf(
            "/$archiveName/hello.txt",
            "/$archiveName/directory",
            "/$archiveName/empty directory",
            "/$archiveName/embedded.zip"
        )
        assertEquals(expectedFiles, archive.files().map { it.absolutePath() }.toSet())
        val emptyDirectory = archive.files().find { it.name() == "empty directory" }
        assertIs<Directory>(emptyDirectory)
        val embeddedArchive = archive.files().find { it.name() == "embedded.zip" } as Archive
        assertEquals(
            setOf("/$archiveName/embedded.zip/hello2.txt"),
            embeddedArchive.files().map { it.absolutePath() }.toSet()
        )
    }

    @Test
    fun createEmptyFileTest() = runTest {
        val archive = fileSystem.fileFromPath(archiveName) as Archive

        // Create the empty directory
        archive.createEmptyFile("test.txt")

        // Check that the empty directory has been added
        val expectedFiles = setOf(
            "/$archiveName/hello.txt",
            "/$archiveName/directory",
            "/$archiveName/empty directory",
            "/$archiveName/embedded.zip",
            "/$archiveName/test.txt"
        )
        assertEquals(expectedFiles, archive.files().map { it.absolutePath() }.toSet())
        val testFile = archive.files().find { it.name() == "test.txt" } as GeneralFile
        val contents = testFile.inputStream().use { it.readAllBytes() }.toString(Charsets.UTF_8)
        assertEquals("", contents)

        // Check that the other files have been left untouched
        val emptyDirectory = archive.files().find { it.name() == "empty directory" }
        assertIs<Directory>(emptyDirectory)
        val embeddedArchive = archive.files().find { it.name() == "embedded.zip" } as Archive
        assertEquals(
            setOf("/$archiveName/embedded.zip/hello2.txt"),
            embeddedArchive.files().map { it.absolutePath() }.toSet()
        )
    }

    @Test
    fun createEmptySubFileTest() = runTest {
        val archive = fileSystem.fileFromPath(archiveName) as Archive
        val directory = archive.files().find { it.name() == "directory" } as Directory

        // Create the empty directory
        directory.createEmptyFile("test.txt")

        // Check that the empty directory has been added
        val expectedSubDirectoryFiles = setOf(
            "/$archiveName/directory/blake.jpg",
            "/$archiveName/directory/embedded2.tar",
            "/$archiveName/directory/test.txt"
        )
        assertEquals(expectedSubDirectoryFiles, directory.files().map { it.absolutePath() }.toSet())
        val testFile = directory.files().find { it.name() == "test.txt" } as GeneralFile
        val contents = testFile.inputStream().use { it.readAllBytes() }.toString(Charsets.UTF_8)
        assertEquals("", contents)

        // Check that the other files are still there and have been left untouched
        val expectedFiles = setOf(
            "/$archiveName/hello.txt",
            "/$archiveName/directory",
            "/$archiveName/empty directory",
            "/$archiveName/embedded.zip"
        )
        assertEquals(expectedFiles, archive.files().map { it.absolutePath() }.toSet())
        val emptyDirectory = archive.files().find { it.name() == "empty directory" }
        assertIs<Directory>(emptyDirectory)
        val embeddedArchive = archive.files().find { it.name() == "embedded.zip" } as Archive
        assertEquals(
            setOf("/$archiveName/embedded.zip/hello2.txt"),
            embeddedArchive.files().map { it.absolutePath() }.toSet()
        )
    }
}
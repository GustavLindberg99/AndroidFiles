package io.github.gustavlindberg99.files

import io.github.gustavlindberg99.files.file.Archive
import io.github.gustavlindberg99.files.file.Directory
import io.github.gustavlindberg99.files.file.FileOrFolder
import io.github.gustavlindberg99.files.file.GeneralFile
import io.github.gustavlindberg99.files.file.Trash
import io.github.gustavlindberg99.files.file.UrlFile
import io.github.gustavlindberg99.files.mock.MockFileSystem
import junitparams.JUnitParamsRunner
import junitparams.Parameters
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertIs

@RunWith(JUnitParamsRunner::class)
class FileOrFolderTest : TestBase() {
    @Test
    fun localFileFromPathTest() = runTest {
        val urlFile = FileOrFolder.fromPath("/example.com.url")
        assertIs<UrlFile>(urlFile)
        val directory = FileOrFolder.fromPath("/misleading.zip") as Directory
        assertEquals(1, directory.files().size)
        val fileInDirectory = FileOrFolder.fromPath("/misleading.zip/-file in folder.txt")
        assertIs<GeneralFile>(fileInDirectory)
    }

    @Test
    fun trashFromPathTest() = runTest {
        val trash = FileOrFolder.fromPath("/${MockFileSystem.TRASH_NAME}")
        assertIs<Trash>(trash)
    }

    @Test
    @Parameters("archive.7z", "archive.tar", "archive.zip")
    fun fileInArchiveFromPathTest(archiveName: String) = runTest {
        val archive = FileOrFolder.fromPath("/$archiveName")
        assertIs<Archive>(archive)
        val directory = FileOrFolder.fromPath("/$archiveName/directory") as Directory
        assertEquals(2, directory.files().size)
        val blakeImage = FileOrFolder.fromPath("/$archiveName/directory/blake.jpg")
        assertIs<GeneralFile>(blakeImage)
        val embeddedArchiveInDirectory =
            FileOrFolder.fromPath("/$archiveName/directory/embedded2.tar") as Archive
        assertEquals(1, embeddedArchiveInDirectory.files().size)
        val fileInEmbeddedArchiveInDirectory =
            FileOrFolder.fromPath("/$archiveName/directory/embedded2.tar/hello3.txt")
        assertIs<GeneralFile>(fileInEmbeddedArchiveInDirectory)
        val emptyDirectory = FileOrFolder.fromPath("/$archiveName/empty directory") as Directory
        assertEquals(0, emptyDirectory.files().size)
        val textFile = FileOrFolder.fromPath("/$archiveName/hello.txt")
        assertIs<GeneralFile>(textFile)
        val embeddedArchive = FileOrFolder.fromPath("/$archiveName/embedded.zip") as Archive
        assertEquals(1, embeddedArchive.files().size)
        val fileInEmbeddedArchive = FileOrFolder.fromPath("/$archiveName/embedded.zip/hello2.txt")
        assertIs<GeneralFile>(fileInEmbeddedArchive)
    }
}
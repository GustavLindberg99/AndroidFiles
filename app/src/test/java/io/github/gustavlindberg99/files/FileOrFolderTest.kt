package io.github.gustavlindberg99.files

import io.github.gustavlindberg99.files.file.Archive
import io.github.gustavlindberg99.files.file.Directory
import io.github.gustavlindberg99.files.file.FileOrFolder
import io.github.gustavlindberg99.files.file.GeneralFile
import io.github.gustavlindberg99.files.file.UrlFile
import junitparams.JUnitParamsRunner
import junitparams.Parameters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(JUnitParamsRunner::class)
class FileOrFolderTest : TestBase() {
    @Test
    fun localFileFromPathTest() {
        val urlFile = FileOrFolder.fromPath("/example.com.url")
        assertTrue(urlFile is UrlFile)
        val directory = FileOrFolder.fromPath("/misleading.zip") as Directory
        assertEquals(1, directory.files().size)
        val fileInDirectory = FileOrFolder.fromPath("/misleading.zip/file in folder.txt")
        assertTrue(fileInDirectory is GeneralFile)
    }

    @Test
    @Parameters("archive.7z", "archive.tar", "archive.zip")
    fun fileInArchiveFromPathTest(archiveName: String) {
        val archive = FileOrFolder.fromPath("/$archiveName")
        assertTrue(archive is Archive)
        val directory = FileOrFolder.fromPath("/$archiveName/directory") as Directory
        assertEquals(2, directory.files().size)
        val blakeImage = FileOrFolder.fromPath("/$archiveName/directory/blake.jpg")
        assertTrue(blakeImage is GeneralFile)
        val embeddedArchiveInDirectory =
            FileOrFolder.fromPath("/$archiveName/directory/embedded2.tar") as Archive
        assertEquals(1, embeddedArchiveInDirectory.files().size)
        val fileInEmbeddedArchiveInDirectory =
            FileOrFolder.fromPath("/$archiveName/directory/embedded2.tar/hello3.txt")
        assertTrue(fileInEmbeddedArchiveInDirectory is GeneralFile)
        val emptyDirectory = FileOrFolder.fromPath("/$archiveName/empty directory") as Directory
        assertEquals(0, emptyDirectory.files().size)
        val textFile = FileOrFolder.fromPath("/$archiveName/hello.txt")
        assertTrue(textFile is GeneralFile)
        val embeddedArchive = FileOrFolder.fromPath("/$archiveName/embedded.zip") as Archive
        assertEquals(1, embeddedArchive.files().size)
        val fileInEmbeddedArchive = FileOrFolder.fromPath("/$archiveName/embedded.zip/hello2.txt")
        assertTrue(fileInEmbeddedArchive is GeneralFile)
    }
}
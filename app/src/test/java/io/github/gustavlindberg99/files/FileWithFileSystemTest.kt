package io.github.gustavlindberg99.files

import io.github.gustavlindberg99.files.file.Archive
import io.github.gustavlindberg99.files.file.FileOrFolder
import io.github.gustavlindberg99.files.file.FileWithFileSystem
import io.github.gustavlindberg99.files.file.GeneralFile
import io.github.gustavlindberg99.files.file.Trash
import io.github.gustavlindberg99.files.mock.MockFileSystem
import junitparams.JUnitParamsRunner
import junitparams.Parameters
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import java.nio.file.attribute.FileTime
import kotlin.test.assertIs
import kotlin.test.assertTrue

@RunWith(JUnitParamsRunner::class)
class FileWithFileSystemTest : TestBase() {
    @Test
    fun lastModifiedTest() = runTest {
        val file = fileSystem.fileFromPath("example.com.url") as GeneralFile
        assertEquals(fileSystem.mockedLastModified, file.lastModified())
    }

    @Test
    @Parameters(
        "/example.com.url",
        "/archive.zip",
        "/misleading.zip",
        "/misleading.zip/-file in folder.txt",
        "/archive.zip/hello.txt",
        "/archive.zip/directory",
        "/archive.zip/directory/blake.jpg",
        "/archive.zip/empty directory"
    )
    fun deletePermanentlyTest(absolutePath: String) = runTest {
        val file = FileOrFolder.fromPath(absolutePath) as FileWithFileSystem
        file.deletePermanently()
        assertNull(FileOrFolder.fromPath(absolutePath))
        assertTrue(fileSystem.trashFileSystem().filesInDirectory("").isEmpty())
    }

    @Test
    @Parameters(
        "/archive.zip/hello.txt",
        "/archive.zip/directory",
        "/archive.zip/directory/blake.jpg",
        "/archive.zip/empty directory"
    )
    fun noTrashTest(absolutePath: String) = runTest {
        val file = FileOrFolder.fromPath(absolutePath) as FileWithFileSystem
        file.delete()
        assertNull(FileOrFolder.fromPath(absolutePath))
        assertTrue(fileSystem.trashFileSystem().filesInDirectory("").isEmpty())
    }

    @Test
    @Parameters(
        "/example.com.url",
        "/archive.zip",
        "/misleading.zip",
        "/misleading.zip/-file in folder.txt"
    )
    fun trashTest(absolutePath: String) = runTest {
        val file = FileOrFolder.fromPath(absolutePath) as FileWithFileSystem
        val beforeDeletion = FileTime.fromMillis(System.currentTimeMillis())
        file.delete()
        val afterDeletion = FileTime.fromMillis(System.currentTimeMillis())

        assertNull(FileOrFolder.fromPath(absolutePath))
        val trashedFiles = fileSystem.trashFileSystem().filesInDirectory("")
        assertNull(FileOrFolder.fromPath(absolutePath))
        assertEquals(1, trashedFiles.size)
        assertEquals(file.javaClass, trashedFiles.first().javaClass)
        val relativePath =
            fileSystem.trashFileSystem().getRelativePath(trashedFiles.first().absolutePath())
        val originalLocation = fileSystem.trashFileSystem().originalLocationFromPath(relativePath)
        assertEquals(file.absolutePath(), originalLocation)
        val deletionDate = fileSystem.trashFileSystem().deletionDateFromPath(relativePath)!!
        assertTrue(
            beforeDeletion.toMillis() <= deletionDate.toMillis() && deletionDate.toMillis() <= afterDeletion.toMillis(),
            "$deletionDate is not between $beforeDeletion and $afterDeletion"
        )
    }

    @Test
    fun absolutePathTest() = runTest {
        val archive = fileSystem.fileFromPath("archive.zip") as Archive
        assertEquals("/archive.zip", archive.absolutePath())

        val fileInArchive = archive.files().find { it.name() == "hello.txt" }
        assertEquals("/archive.zip/hello.txt", fileInArchive?.absolutePath())

        val trash = fileSystem.trashFileSystem().trash()
        assertEquals("/${MockFileSystem.TRASH_NAME}", trash.absolutePath())

        val listedTrash = fileSystem.fileFromPath(MockFileSystem.TRASH_NAME) as Trash
        assertEquals("/${MockFileSystem.TRASH_NAME}", listedTrash.absolutePath())

        archive.delete()

        val trashedFile = trash.files().first()
        val expectedRegex =
            Regex("""/${Regex.escape(MockFileSystem.TRASH_NAME)}/[^/]+\.zip""")
        assertTrue(
            trashedFile.absolutePath().matches(expectedRegex),
            "${trashedFile.absolutePath()} does not match $expectedRegex"
        )
    }

    @Test
    fun renameTest() = runTest {
        val file = fileSystem.fileFromPath("misleading.zip/-file in folder.txt")!!
        file.rename("renamed.txt")
        assertNull(fileSystem.fileFromPath("misleading.zip/-file in folder.txt"))
        assertIs<GeneralFile>(fileSystem.fileFromPath("misleading.zip/renamed.txt"))
    }
}
package io.github.gustavlindberg99.files

import io.github.gustavlindberg99.files.file.FileOrFolder
import io.github.gustavlindberg99.files.file.FileWithFileSystem
import io.github.gustavlindberg99.files.file.GeneralFile
import junitparams.JUnitParamsRunner
import junitparams.Parameters
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(JUnitParamsRunner::class)
class FileWithFileSystemTest : TestBase() {
    @Test
    fun lastModifiedTest() {
        val file = fileSystem.fileFromPath("example.com.url") as GeneralFile
        assertEquals(fileSystem.mockedLastModified, file.lastModified())
    }

    @Test
    @Parameters(
        "/example.com.url",
        "/archive.zip",
        "/misleading.zip",
        "/misleading.zip/file in folder.txt",
        "/archive.zip/hello.txt",
        "/archive.zip/directory",
        "/archive.zip/directory/blake.jpg",
        "/archive.zip/empty directory"
    )
    fun deleteTest(absolutePath: String) = runTest {
        val file = FileOrFolder.fromPath(absolutePath) as FileWithFileSystem
        file.delete()
        assertNull(FileOrFolder.fromPath(absolutePath))
    }
}
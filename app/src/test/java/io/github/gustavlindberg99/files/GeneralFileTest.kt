package io.github.gustavlindberg99.files

import io.github.gustavlindberg99.files.file.Directory
import io.github.gustavlindberg99.files.file.FileOrFolder
import io.github.gustavlindberg99.files.file.GeneralFile
import junitparams.JUnitParamsRunner
import junitparams.Parameters
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

@RunWith(JUnitParamsRunner::class)
class GeneralFileTest : TestBase() {
    @Test
    fun extensionTest() = runTest {
        val file = fileSystem.fileFromPath("example.com.url") as GeneralFile
        assertEquals("url", file.extension())
    }

    @Test
    fun sizeTest() = runTest {
        val file = fileSystem.fileFromPath("example.com.url") as GeneralFile
        assertEquals(45, file.size)
        assertEquals(null, file.compressedSize())
    }

    fun parametersForCopyTest() = arrayOf(
        arrayOf("/example.com.url", "/copy.url"),
        arrayOf("/example.com.url", "/archive.zip/copy.url"),
        arrayOf("/example.com.url", "/archive.zip/hello.txt"),
        arrayOf("/example.com.url", "/misleading.tar/example.com.url"),
        arrayOf("/archive.zip/hello.txt", "/archive.zip/copy.txt"),
        arrayOf("/archive.zip/hello.txt", "/archive.zip/embedded.zip/copy.txt"),
        arrayOf("/archive.zip/hello.txt", "/archive.zip/empty directory/copy.txt"),
        arrayOf("/archive.zip/hello.txt", "/archive.zip/new directory/copy.txt"),
        arrayOf("/archive.zip/hello.txt", "/archive.tar/copy.txt"),
        arrayOf("/archive.zip/hello.txt", "/copy.txt")
    )

    @Test
    @Parameters
    fun copyTest(origin: String, destination: String) = runTest {
        val original = FileOrFolder.fromPath(origin) as GeneralFile
        original.copyTo(destination)
        val copy = FileOrFolder.fromPath(destination) as GeneralFile

        val originalContents =
            original.inputStream().use { it.readAllBytes() }.toString(Charsets.UTF_8)
        val copyContents = copy.inputStream().use { it.readAllBytes() }.toString(Charsets.UTF_8)

        assertEquals(originalContents, copyContents)
    }

    fun parametersForCopyFailTest() = arrayOf(
        arrayOf("/example.com.url", "/archive.zip/directory"),
        arrayOf("/example.com.url", "/archive.zip/empty directory"),
        arrayOf("/archive.zip/hello.txt", "/archive.zip/directory"),
        arrayOf("/archive.zip/hello.txt", "/archive.zip/empty directory")
    )

    @Test
    @Parameters
    fun copyFailTest(origin: String, destination: String) = runTest {
        val original = FileOrFolder.fromPath(origin) as GeneralFile
        assertFailsWith<IOException> {
            original.copyTo(destination)
        }
        assertIs<Directory>(FileOrFolder.fromPath(destination))
    }
}
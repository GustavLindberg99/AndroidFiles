package io.github.gustavlindberg99.files

import io.github.gustavlindberg99.files.file.Directory
import io.github.gustavlindberg99.files.file.FileOrFolder
import io.github.gustavlindberg99.files.file.GeneralFile
import junitparams.JUnitParamsRunner
import junitparams.Parameters
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException
import kotlin.test.assertFailsWith

@RunWith(JUnitParamsRunner::class)
class DirectoryTest : TestBase() {
    fun parametersForCopyTest() = arrayOf(
        arrayOf("/archive.zip/directory", "/archive.zip/copy"),
        arrayOf("/archive.zip/empty directory", "/archive.zip/copy"),
        arrayOf("/archive.zip/directory", "/archive.tar/copy"),
        arrayOf("/archive.zip/empty directory", "/archive.tar/copy"),
        arrayOf("/misleading.zip", "/archive.zip/copy"),
        arrayOf("/archive.zip/directory", "/copy"),
        arrayOf("/archive.zip/empty directory", "/copy")
    )

    @Test
    @Parameters
    fun copyTest(origin: String, destination: String) = runTest {
        val original = FileOrFolder.fromPath(origin) as Directory
        original.copyTo(destination)
        val copy = FileOrFolder.fromPath(destination) as Directory

        val originalContents = original.files().map { it.name() }
        val copyContents = copy.files().map { it.name() }

        assertEquals(originalContents, copyContents)
    }

    fun parametersForCopyOverwriteTest() = arrayOf(
        arrayOf("/misleading.zip", "/archive.zip/directory"),
        arrayOf("/misleading.zip", "/archive.zip/empty directory"),
        arrayOf("/archive.zip/empty directory", "/archive.zip/directory"),
        arrayOf("/archive.zip/directory", "/archive.zip/empty directory")
    )

    @Test
    @Parameters
    fun copyOverwriteTest(origin: String, destination: String) = runTest {
        val original = FileOrFolder.fromPath(origin) as Directory
        val copy = FileOrFolder.fromPath(destination) as Directory
        val initialContents = copy.files().map { it.name() }.toSet()
        original.copyTo(destination)

        val originalContents = original.files().map { it.name() }.toSet()
        val copyContents = copy.files().map { it.name() }.toSet()

        assertEquals(originalContents + initialContents, copyContents)
    }

    fun parametersForCopyFailTest() = arrayOf(
        arrayOf("/misleading.zip", "/archive.zip/hello.txt"),
        arrayOf("/archive.zip/directory", "/archive.zip/hello.txt"),
        arrayOf("/archive.zip/empty directory", "/archive.zip/hello.txt")
    )

    @Test
    @Parameters
    fun copyFailTest(origin: String, destination: String) = runTest {
        val original = FileOrFolder.fromPath(origin) as Directory
        assertFailsWith<IOException> {
            original.copyTo(destination)
        }
        assertTrue(FileOrFolder.fromPath(destination) is GeneralFile)
    }
}
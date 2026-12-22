package io.github.gustavlindberg99.files

import io.github.gustavlindberg99.files.file.UrlFile
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class UrlFileTest: TestBase() {
    @Test
    fun targetUrlTest() = runTest {
        val file = fileSystem.fileFromPath("example.com.url") as UrlFile
        assertEquals("http://example.com/", file.targetUrl())
    }
}
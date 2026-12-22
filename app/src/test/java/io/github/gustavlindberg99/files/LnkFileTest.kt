package io.github.gustavlindberg99.files

import io.github.gustavlindberg99.files.file.GeneralFile
import io.github.gustavlindberg99.files.file.LnkFile
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class LnkFileTest : TestBase() {
    @Test
    fun targetTest() = runTest {
        val lnkFile = fileSystem.fileFromPath("shortcut.lnk") as LnkFile
        val target = lnkFile.target() as GeneralFile
        assertEquals("/misleading.zip/-file in folder.txt", target.absolutePath())
    }
}
package io.github.gustavlindberg99.files

import io.github.gustavlindberg99.files.activity.App
import io.github.gustavlindberg99.files.mock.MockFileSystem
import org.junit.Before

abstract class TestBase {
    protected lateinit var fileSystem: MockFileSystem

    @Before
    fun initializeFileSystem() {
        fileSystem = MockFileSystem()
        App().initializeForUnitTests(fileSystem)
    }
}
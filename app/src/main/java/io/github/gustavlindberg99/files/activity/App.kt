package io.github.gustavlindberg99.files.activity

import android.app.Application
import android.content.Context
import android.os.Build
import android.os.Environment
import androidx.annotation.VisibleForTesting
import io.github.gustavlindberg99.files.filesystem.FileSystem
import io.github.gustavlindberg99.files.filesystem.LocalFileSystem
import java.io.File

/**
 * The application object for this app. Can be used to get the global context.
 */
class App : Application() {
    private lateinit var _rootFileSystem: FileSystem
    private lateinit var _sdCardPaths: Set<String>
    private var _cacheDir: File? = null

    public override fun onCreate() {
        App.instance = this
        this._rootFileSystem = LocalFileSystem
        this._sdCardPaths = LocalFileSystem.sdCardPaths()
        this._cacheDir = App.context.cacheDir
        super.onCreate()
    }

    @VisibleForTesting
    fun initializeForUnitTests(rootFileSystem: FileSystem) {
        App.instance = this
        this._rootFileSystem = rootFileSystem
        this._sdCardPaths = setOf("")
        // Null passed to createTempFile means to use the system's default temp folder.
        // This is appropriate for unit tests but not for the app where that would be Linux's /tmp but Android has its own temp folder that should be used instead.
        this._cacheDir = null
    }

    companion object {
        private lateinit var instance: App
        public val context: Context get() = instance.applicationContext
        public val cacheDir: File? get() = instance._cacheDir
        public val rootFileSystem: FileSystem get() = instance._rootFileSystem

        /**
         * Checks if the app has permissions to read from storage.
         *
         * @return True if it has permissions to read from storage, false if it doesn't.
         */
        public fun hasStoragePermissions(): Boolean {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                return Environment.isExternalStorageManager()
            }
            else {
                return Environment.getExternalStorageDirectory().listFiles() != null
            }
        }

        /**
         * Gets the absolute path of the drive that the given path is on.
         *
         * @param absolutePath  The absolute path of the file to get the drive of.
         *
         * @return The absolute path of the drive, or null if it's not available.
         */
        public fun driveFromPath(absolutePath: String): String? {
            if (absolutePath in instance._sdCardPaths) {
                return absolutePath
            }
            else if (!absolutePath.contains("/")) {
                return null
            }
            else {
                return driveFromPath(absolutePath.split("/").dropLast(1).joinToString("/"))
            }
        }
    }
}
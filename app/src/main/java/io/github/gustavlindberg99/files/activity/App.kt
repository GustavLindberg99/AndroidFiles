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
    private var _cacheDir: File? = null

    public override fun onCreate() {
        App.instance = this
        this._rootFileSystem = LocalFileSystem
        this._cacheDir = App.context.cacheDir
        super.onCreate()
    }

    @VisibleForTesting
    fun initializeForUnitTests(rootFileSystem: FileSystem) {
        App.instance = this
        this._rootFileSystem = rootFileSystem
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
    }
}
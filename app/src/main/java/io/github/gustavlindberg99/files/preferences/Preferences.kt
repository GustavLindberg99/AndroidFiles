package io.github.gustavlindberg99.files.preferences

import androidx.appcompat.app.AppCompatActivity
import io.github.gustavlindberg99.files.activity.App
import io.github.gustavlindberg99.files.file.FileOrFolder
import io.github.gustavlindberg99.files.file.Folder
import io.github.gustavlindberg99.files.file.ThisPhoneFolder
import androidx.core.content.edit
import io.github.gustavlindberg99.files.filesystem.LocalFileSystem

/**
 * A wrapper class for SharedPreferences allowing to access each preference directly.
 */
object Preferences {
    private const val PREFERENCES = "preferences"
    private const val SHOW_HIDDEN_FILES = "showHiddenFiles"
    private const val SHOW_FILE_EXTENSIONS = "showFileExtensions"
    private const val USE_TRASH = "useTrash"
    private const val PINNED_FOLDERS = "pinnedFolders"

    public var showHiddenFiles: Boolean
        get() = App.context
            .getSharedPreferences(PREFERENCES, AppCompatActivity.MODE_PRIVATE)
            .getBoolean(SHOW_HIDDEN_FILES, false)
        set(value) = App.context
            .getSharedPreferences(PREFERENCES, AppCompatActivity.MODE_PRIVATE)
            .edit {
                putBoolean(SHOW_HIDDEN_FILES, value)
            }

    public var showFileExtensions: Boolean
        get() = App.context
            .getSharedPreferences(PREFERENCES, AppCompatActivity.MODE_PRIVATE)
            .getBoolean(SHOW_FILE_EXTENSIONS, false)
        set(value) = App.context
            .getSharedPreferences(PREFERENCES, AppCompatActivity.MODE_PRIVATE)
            .edit {
                putBoolean(SHOW_FILE_EXTENSIONS, value)
            }

    public var useTrash: Boolean
        get() = App.context
            .getSharedPreferences(PREFERENCES, AppCompatActivity.MODE_PRIVATE)
            .getBoolean(USE_TRASH, true)
        set(value) = App.context
            .getSharedPreferences(PREFERENCES, AppCompatActivity.MODE_PRIVATE)
            .edit {
                putBoolean(USE_TRASH, value)
            }

    public var pinnedFolders: List<Folder>
        get() = App.context
            .getSharedPreferences(PREFERENCES, AppCompatActivity.MODE_PRIVATE)
            .getStringSet(PINNED_FOLDERS, null)
            ?.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER, { it }))
            ?.mapNotNull { FileOrFolder.fromPath(it) as? Folder }
            ?: listOfNotNull(ThisPhoneFolder, LocalFileSystem.trashFileSystem()?.trash())
        set(value) = App.context
            .getSharedPreferences(PREFERENCES, AppCompatActivity.MODE_PRIVATE)
            .edit {
                putStringSet(PINNED_FOLDERS, value.map { it.absolutePath() }.toSet())
            }
}
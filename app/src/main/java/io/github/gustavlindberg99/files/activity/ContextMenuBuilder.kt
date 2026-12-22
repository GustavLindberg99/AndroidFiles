package io.github.gustavlindberg99.files.activity

import androidx.appcompat.app.AlertDialog
import android.content.Intent
import android.util.Log
import android.view.ContextMenu
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.lifecycle.lifecycleScope
import com.github.gustavlindberg99.androidsuspendutils.launch
import com.github.gustavlindberg99.androidsuspendutils.setOnMenuItemClickListenerAsync
import com.github.gustavlindberg99.androidsuspendutils.showAsync
import io.github.gustavlindberg99.files.R
import io.github.gustavlindberg99.files.file.Directory
import io.github.gustavlindberg99.files.file.Drive
import io.github.gustavlindberg99.files.file.FileOrFolder
import io.github.gustavlindberg99.files.file.FileWithFileSystem
import io.github.gustavlindberg99.files.file.Folder
import io.github.gustavlindberg99.files.file.GeneralFile
import io.github.gustavlindberg99.files.file.LnkFile
import io.github.gustavlindberg99.files.file.ThisPhoneFolder
import io.github.gustavlindberg99.files.file.Trash
import io.github.gustavlindberg99.files.filesystem.TrashFileSystem
import io.github.gustavlindberg99.files.preferences.FileType
import io.github.gustavlindberg99.files.preferences.Preferences
import java.io.File
import java.io.IOException

/**
 * Class for creating any context menu in the file explorer activity.
 *
 * @param _activity         The activity to create the context menu in.
 * @param _menu             The context menu to add the items to.
 * @param _refreshLauncher  An ActivityResultLauncher that refreshes the file explorer activity when the secondary activity finishes.
 */
class ContextMenuBuilder(
    private val _activity: FileExplorerActivity,
    private val _menu: ContextMenu,
    private val _refreshLauncher: ActivityResultLauncher<Intent>,
    private val _newMenuFileCreator: NewMenuFileCreator
) {
    /**
     * Adds the appropriate items to the context menu depending on the current state of the activity.
     *
     * @param destination   The destination file or folder if the context menu is opened because the user dropped a file or folder onto another file or folder. Null otherwise.
     */
    public fun createContextMenus(destination: FileOrFolder?) {
        val selectedFiles = this._activity.selectedFiles()

        if (destination == null) {
            val currentFolder = this._activity.currentFolder()
            if (selectedFiles.isEmpty() && currentFolder is FileWithFileSystem && currentFolder.fileSystem !is TrashFileSystem) {
                this.addNewMenu()
            }
            if (selectedFiles.size == 1) {
                this.addOpenMenuItem()
                if (selectedFiles.all { it is GeneralFile }) {
                    this.addOpenWithMenuItem()
                }
            }
            if (selectedFiles.isEmpty()) {
                if (currentFolder.absolutePath() in Preferences.pinnedFolders) {
                    this.addUnpinMenuItem()
                }
                else {
                    this.addPinMenuItem()
                }
            }
            else if (selectedFiles.all { it is Folder }) {
                if (selectedFiles.all { it.absolutePath() in Preferences.pinnedFolders }) {
                    this.addUnpinMenuItem()
                }
                else if (selectedFiles.all { it.absolutePath() !in Preferences.pinnedFolders }) {
                    this.addPinMenuItem()
                }
            }
            if (!selectedFiles.isEmpty() && selectedFiles.all { it !is Drive && it !is ThisPhoneFolder }) {
                val title =
                    if (selectedFiles.all { it is Trash }) R.string.emptyTrash
                    else R.string.delete
                this.addDeleteMenuItem(title)
            }
            val inTrash =
                selectedFiles.any { it is FileWithFileSystem && it.fileSystem is TrashFileSystem }
            if (selectedFiles.size == 1 && selectedFiles.first() !is Drive && selectedFiles.first() !is Trash && !inTrash) {
                this.addRenameMenuItem()
            }
            if (selectedFiles.isNotEmpty() && selectedFiles.all { it.originalLocation() != null }) {
                this.addRestoreMenuItem()
            }
            if (!selectedFiles.isEmpty() && currentFolder !is ThisPhoneFolder && !inTrash) {
                this.addCompressMenu()
            }
            this.addPropertiesMenuItem()
        }
        else if (destination is Folder) {
            this.addMoveHereMenuItem(destination)
            if (destination !is Trash) {
                this.addCopyHereMenuItem(destination)
            }
            this._menu.add(R.string.cancel)
        }
        else if (destination is LnkFile) {
            this._activity.lifecycleScope.launch {
                val target = destination.target()
                if (target is Folder) {
                    this.addMoveHereMenuItem(target)
                    this.addCopyHereMenuItem(target)
                    this._menu.add(R.string.cancel)
                }
            }
        }
    }

    /**
     * Adds a submenu allowing to create new files and folders.
     */
    private fun addNewMenu() {
        val newMenu = this._menu.addSubMenu(R.string.createNew)

        newMenu.add(R.string.folder).setOnMenuItemClickListenerAsync(this._activity) {
            this._newMenuFileCreator.createFile(null)
        }
        for (fileType in FileType.getAll()) {
            if (fileType.showInNewMenu) {
                newMenu.add(fileType.description).setOnMenuItemClickListenerAsync(this._activity) {
                    this._newMenuFileCreator.createFile(fileType)
                }
            }
        }
    }

    /**
     * Adds a menu item allowing to open the selected file(s).
     */
    private fun addOpenMenuItem() {
        this._menu.add(R.string.open).setOnMenuItemClickListener {
            for (file in this._activity.selectedFiles()) {
                file.open(this._activity)
            }
            return@setOnMenuItemClickListener true
        }
    }

    /**
     * Adds a menu item allowing to open the selected file(s) with an app of their choice.
     */
    private fun addOpenWithMenuItem() {
        this._menu.add(R.string.openWith).setOnMenuItemClickListener {
            this._activity.selectedFiles().filterIsInstance<GeneralFile>().firstOrNull()
                ?.showOpenWithDialog(this._activity)
            return@setOnMenuItemClickListener true
        }
    }

    /**
     * Adds a menu item allowing to pin the selected folder(s) to the navigation drawer.
     */
    private fun addPinMenuItem() {
        this._menu.add(R.string.pin).setOnMenuItemClickListener {
            if (this._activity.selectedFiles().isEmpty()) {
                Preferences.pinnedFolders += listOf(this._activity.currentFolder().absolutePath())
            }
            else {
                Preferences.pinnedFolders += this._activity.selectedFiles()
                    .filterIsInstance<Folder>()
                    .map { it.absolutePath() }
            }
            this._activity.updatePinnedFolders()
            return@setOnMenuItemClickListener true
        }
    }

    /**
     * Adds a menu item allowing to unpin the selected folder(s) from the navigation drawer.
     */
    private fun addUnpinMenuItem() {
        this._menu.add(R.string.unpin).setOnMenuItemClickListener {
            if (this._activity.selectedFiles().isEmpty()) {
                Preferences.pinnedFolders -= listOf(this._activity.currentFolder().absolutePath())
            }
            else {
                Preferences.pinnedFolders -= this._activity.selectedFiles()
                    .filterIsInstance<Folder>()
                    .map { it.absolutePath() }
            }
            this._activity.updatePinnedFolders()
            return@setOnMenuItemClickListener true
        }
    }

    /**
     * Adds a menu item allowing to delete the selected file(s).
     *
     * @param title A string resource for the title of the menu item
     */
    private fun addDeleteMenuItem(title: Int) {
        this._menu.add(title).setOnMenuItemClickListenerAsync(this._activity) {
            val files = this._activity.selectedFiles()
            val userHasConfirmed = AlertDialog.Builder(this._activity)
                .setTitle(R.string.delete)
                .setMessage(
                    if (files.size == 1 && files.first() !is Trash) this._activity.getString(
                        R.string.deleteConfirmation,
                        files.first().baseName()
                    )
                    else this._activity.getString(R.string.multipleDeleteConfirmation)
                )
                .showAsync(R.string.yes, R.string.no)
            if (userHasConfirmed) {
                for (file in files) {
                    try {
                        file.delete()
                        this._activity.refresh()
                    }
                    catch (e: IOException) {
                        Log.w(this.javaClass.name, e.message, e)
                        Toast.makeText(
                            this._activity,
                            this._activity.getString(R.string.failedToDelete, file.name()),
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        }
    }

    /**
     * Adds a menu item allowing to rename the selected file.
     */
    private fun addRenameMenuItem() {
        this._menu.add(R.string.rename).setOnMenuItemClickListenerAsync(this._activity) {
            val file = this._activity.selectedFiles().first()
            val originalName = file.baseName()
            val extensionToAdd =
                if (originalName == file.name() || file.extension().isEmpty()) ""
                else "." + file.extension()
            val name = this._activity.showInputDialog(
                this._activity.getString(R.string.rename) + " " + originalName,
                originalName,
                false
            )
            if (name != null) {
                try {
                    file.rename(name + extensionToAdd)
                    this._activity.refresh()
                }
                catch (e: IOException) {
                    Log.w(this.javaClass.name, e.message, e)
                    Toast.makeText(
                        this._activity,
                        this._activity.getString(R.string.failedToRename, file.name(), name),
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    /**
     * Adds a menu item allowing to restore the selected file.
     */
    private fun addRestoreMenuItem() {
        this._menu.add(R.string.restore).setOnMenuItemClickListenerAsync(this._activity) {
            for (file in this._activity.selectedFiles()) {
                try {
                    val originalLocation = file.originalLocation()
                        ?: throw IOException("Cannot find original location")
                    file.move(originalLocation)
                    this._activity.refresh()
                }
                catch (e: IOException) {
                    Log.w(this.javaClass.name, e.message, e)
                    Toast.makeText(
                        this._activity,
                        this._activity.getString(
                            R.string.failedToMove,
                            file.baseName()
                        ),
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    /**
     * Adds a submenu allowing to compress the selected files and folders.
     */
    private fun addCompressMenu() {
        val compressMenu = this._menu.addSubMenu(R.string.compress)

        for (extension in listOf("zip", "tar", "7z")) {
            val menuItem = compressMenu.add(FileType(extension).description)
            menuItem.setOnMenuItemClickListenerAsync(this._activity) {
                val archiveBaseName =
                    this._activity.selectedFiles().firstOrNull()?.baseName()
                        ?: return@setOnMenuItemClickListenerAsync
                var archiveName = "$archiveBaseName.$extension"
                var duplicateCounter = 2
                while (File(archiveName).exists()) {
                    archiveName = "$archiveBaseName ($duplicateCounter).$extension"
                    duplicateCounter++
                }
                try {
                    // Create an empty archive
                    App.context.assets.open("newmenu/$extension.$extension")
                        .use { inputStream ->
                            this._activity.currentFolder()
                                .writeInputStreamToFile(inputStream, archiveName)
                        }
                    // Add the files to the archive
                    for (file in this._activity.selectedFiles()) {
                        val absoluteDestinationPath =
                            this._activity.currentFolder().absolutePath() +
                                "/" + archiveName + "/" + file.name()
                        file.copyTo(absoluteDestinationPath)
                    }
                }
                catch (e: IOException) {
                    Log.w(this.javaClass.name, e.message, e)
                    Toast.makeText(
                        this._activity,
                        R.string.failedToCompress,
                        Toast.LENGTH_LONG
                    )
                        .show()
                }
                this._activity.refresh()
            }
        }
    }

    /**
     * Adds a menu item allowing to view the properties of the selected file.
     */
    private fun addPropertiesMenuItem() {
        this._menu.add(R.string.properties).setOnMenuItemClickListener {
            val intent = Intent(this._activity, PropertiesActivity::class.java)
            val file =
                this._activity.selectedFiles().firstOrNull()
                    ?: this._activity.currentFolder()
            intent.putExtra(PropertiesActivity.FILE_PATH, file.absolutePath())
            this._refreshLauncher.launch(intent)
            return@setOnMenuItemClickListener true
        }
    }

    /**
     * Adds a menu item allowing to move the selected file(s) to the specified destination.
     *
     * @param destination   The folder to move the files to.
     */
    private fun addMoveHereMenuItem(destination: Folder) {
        this._menu.add(R.string.moveHere).setOnMenuItemClickListenerAsync(this._activity) {
            for (file in this._activity.selectedFiles()) {
                if (this.askForOverwriteConfirmation(file, destination, R.string.move)) {
                    try {
                        file.move(destination.absolutePath() + "/" + file.name())
                        this._activity.refresh()
                    }
                    catch (e: IOException) {
                        Log.w(this.javaClass.name, e.message, e)
                        Toast.makeText(
                            this._activity,
                            this._activity.getString(
                                R.string.failedToMove,
                                file.baseName()
                            ),
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        }
    }

    /**
     * Adds a menu item allowing to copy the selected file(s) to the specified destination.
     *
     * @param destination   The folder to copy the files to.
     */
    private fun addCopyHereMenuItem(destination: Folder) {
        this._menu.add(R.string.copyHere).setOnMenuItemClickListenerAsync(this._activity) {
            for (file in this._activity.selectedFiles()) {
                if (this.askForOverwriteConfirmation(file, destination, R.string.copy)) {
                    try {
                        file.copyTo(destination.absolutePath() + "/" + file.name())
                        this._activity.refresh()
                    }
                    catch (e: IOException) {
                        Log.w(this.javaClass.name, e.message, e)
                        Toast.makeText(
                            this._activity,
                            this._activity.getString(
                                R.string.failedToCopy,
                                file.baseName()
                            ),
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        }
    }

    /**
     * Checks if any files will be overwritten, and if so, asks for conformation to overwrite them. If not, calls the callback directly.
     *
     * @param file          The file or folder that will be copied.
     * @param destination   The folder that it will be copied to.
     * @param titleResource The resource ID of the string to use as title for the dialog.
     *
     * @return True if the user clicked yes, false if the user clicked no.
     */
    private suspend fun askForOverwriteConfirmation(
        file: FileOrFolder,
        destination: Folder,
        titleResource: Int
    ): Boolean {
        val path = destination.absolutePath() + "/" + file.name()
        if (file is GeneralFile && FileOrFolder.fromPath(path) is GeneralFile) {
            return AlertDialog.Builder(this._activity)
                .setTitle(titleResource)
                .setMessage(R.string.overwriteConfirmation)
                .showAsync(R.string.yes, R.string.no)
        }
        else if (file is Directory && FileOrFolder.fromPath(path) is Directory) {
            return AlertDialog.Builder(this._activity)
                .setTitle(titleResource)
                .setMessage(R.string.mergeConfirmation)
                .showAsync(R.string.yes, R.string.no)
        }
        else {
            // This will be called if the destination doesn't exist yet (in which case we don't need to ask for confirmation), or if trying to overwrite a file with a folder or vice-versa (in which case the copy/move function will fail anyway).
            return true
        }
    }
}
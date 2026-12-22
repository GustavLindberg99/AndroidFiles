package io.github.gustavlindberg99.files.activity

import androidx.appcompat.app.AlertDialog
import android.content.ClipData
import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.util.TypedValue
import android.view.ContextMenu
import android.view.DragEvent
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.GravityCompat
import androidx.core.view.allViews
import androidx.core.view.setPadding
import androidx.drawerlayout.widget.DrawerLayout
import androidx.lifecycle.lifecycleScope
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.github.gustavlindberg99.androidsuspendutils.concurrentForEach
import com.github.gustavlindberg99.androidsuspendutils.launch
import com.github.gustavlindberg99.androidsuspendutils.showAsync
import com.github.gustavlindberg99.androidsuspendutils.withContext
import com.github.gustavlindberg99.androidtimer.Timer
import io.github.gustavlindberg99.files.R
import io.github.gustavlindberg99.files.file.Drive
import io.github.gustavlindberg99.files.file.FileOrFolder
import io.github.gustavlindberg99.files.file.Folder
import io.github.gustavlindberg99.files.file.GeneralFile
import io.github.gustavlindberg99.files.file.LnkFile
import io.github.gustavlindberg99.files.file.ThisPhoneFolder
import io.github.gustavlindberg99.files.preferences.Preferences
import io.github.gustavlindberg99.files.preferences.StoragePermissionsRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import org.apache.commons.validator.routines.UrlValidator
import java.io.File
import java.io.IOException
import kotlin.time.Duration.Companion.milliseconds

private const val SAVED_HISTORY = "history"

/**
 * Abstract base class for any file explorer, both the main activity and file browse dialogs.
 */
abstract class FileExplorerActivity(private val _layoutResId: Int) : AppCompatActivity() {
    private val _history = mutableListOf<Folder>()

    private val _drawerLayout: DrawerLayout by lazy { this.findViewById(R.id.FileExplorerActivity_drawerLayout) }
    private val _navLayout: LinearLayout by lazy { this.findViewById(R.id.FileExplorerActivity_navLayout) }
    private val _addressBar: AddressBarView by lazy { this.findViewById(R.id.FileExplorerActivity_addressBar) }

    private val _swipeRefreshLayout: SwipeRefreshLayout by lazy { this.findViewById(R.id.FileExplorerActivity_swipeRefreshLayout) }
    private val _fileList: LinearLayout by lazy { this.findViewById(R.id.FileExplorerActivity_fileList) }
    private val _scrollView: ScrollView by lazy { this.findViewById(R.id.FileExplorerActivity_scrollView) }
    private val _loadingText: TextView by lazy { this.findViewById(R.id.FileExplorerActivity_loadingText) }
    private val _emptyFolderText: TextView by lazy { this.findViewById(R.id.FileExplorerActivity_emptyFolderText) }
    private val _errorText: TextView by lazy { this.findViewById(R.id.FileExplorerActivity_errorText) }

    private val _hiddenFileViews = mutableListOf<FileView>()
    private var _longClickedView: FileView? = null
    private var _job: Job? = null

    private lateinit var _storagePermissionsRequest: StoragePermissionsRequest
    private lateinit var _refreshLauncher: ActivityResultLauncher<Intent>
    private lateinit var _newMenuFileCreator: NewMenuFileCreator

    private val _timer: Timer by lazy { Timer() }

    protected override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        this.setContentView(this._layoutResId)

        this._refreshLauncher =
            this.registerForActivityResult(ActivityResultContracts.StartActivityForResult(), {
                this.refresh()
            })

        this._newMenuFileCreator = NewMenuFileCreator(this)

        val savedHistory =
            @Suppress("DEPRECATION")    // The new way of doing isn't available until API version 33
            savedInstanceState?.getParcelableArrayList<Folder>(SAVED_HISTORY)
        if (savedHistory != null) {
            this._history.clear()
            this._history.addAll(savedHistory)
        }

        this._addressBar.setOnSelectedFolderChangedListener { folder: Folder? ->
            if (folder == null) {
                Toast.makeText(this, R.string.folderNotFound, Toast.LENGTH_LONG).show()
            }
            else {
                folder.open(this)
                this._addressBar.editing = false
            }
        }

        this._addressBar.setOnParentFolderButtonClickListener {
            this.currentFolder().parentFolder()?.open(this)
        }

        this.onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            public override fun handleOnBackPressed() {
                this@FileExplorerActivity.onBackButtonPressed()
            }
        })

        this._addressBar.setOnNavButtonClickListener {
            if (this._drawerLayout.isDrawerOpen(GravityCompat.START)) {
                this._drawerLayout.closeDrawer(GravityCompat.START)
            }
            else {
                this._drawerLayout.openDrawer(GravityCompat.START)
            }
        }

        this._addressBar.setOnSettingsButtonClickListener {
            val intent = Intent(this, SettingsActivity::class.java)
            this._refreshLauncher.launch(intent)
        }

        this._swipeRefreshLayout.setOnRefreshListener {
            this.refresh()
            this._swipeRefreshLayout.isRefreshing = false
        }

        this._storagePermissionsRequest = StoragePermissionsRequest(this)
        this._storagePermissionsRequest.setOnPermissionsGrantedListener {
            this.openFolder(Drive.internalStorageFolder())
        }
    }

    public override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putParcelableArrayList(SAVED_HISTORY, ArrayList(this._history))
    }

    protected override fun onResume() {
        super.onResume()

        this.updatePinnedFolders()

        // If no folder is open yet, try opening the external storage folder
        if (this._history.isEmpty()) {
            this._storagePermissionsRequest.requestPermissions()
        }
        // Otherwise refresh the current folder (otherwise it will just show "Loading...")
        else {
            this.refresh()
        }
    }

    public override fun onCreateContextMenu(
        menu: ContextMenu,
        view: View,
        menuInfo: ContextMenu.ContextMenuInfo?
    ) {
        super.onCreateContextMenu(menu, view, menuInfo)

        val destination: FileOrFolder? =
            if (view is FileView && !view.fileSelected)
                view.file
            else if (this._addressBar.viewIsParentFolderButton(view))
                this.currentFolder().parentFolder()
            else null

        ContextMenuBuilder(
            this,
            menu,
            this._refreshLauncher,
            this._newMenuFileCreator
        ).createContextMenus(destination)
    }

    public override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        this._storagePermissionsRequest.handleRequestPermissionsResult(requestCode)
    }

    /**
     * Function that should be called when the back button is pressed.
     */
    private fun onBackButtonPressed() {
        if (this._drawerLayout.isDrawerOpen(GravityCompat.START)) {
            this._drawerLayout.closeDrawer(GravityCompat.START)
        }
        else if (this._addressBar.editing) {
            this._addressBar.editing = false
        }
        else if (!this.selectedFiles().isEmpty()) {
            for (view in this.fileViews()) {
                view.fileSelected = false
            }
        }
        else if (this._history.size > 1) {
            this._history.removeAt(this._history.lastIndex)
            this.refresh()
        }
        else {
            // Default implementation of handleOnBackPressed() in the simplest case (which is always the case here), see https://stackoverflow.com/a/34950074/4284627
            this.finishAfterTransition()
        }
    }

    /**
     * Updates the nav view so that it contains the current pinned folders.
     */
    public fun updatePinnedFolders() = this.lifecycleScope.launch {
        this._navLayout.removeAllViews()
        Preferences.pinnedFolders.concurrentForEach(this) { pinnedFolderPath ->
            val pinnedFolder = FileOrFolder.fromPath(pinnedFolderPath) as? Folder
                ?: return@concurrentForEach
            val view = TextView(this)
            view.text = pinnedFolder.name()
            view.setTextColor(this.getColor(R.color.textColor))
            view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
            view.setPadding(8)
            view.setCompoundDrawablesRelativeWithIntrinsicBounds(
                pinnedFolder.icon(),
                null,
                null,
                null
            )
            view.setOnClickListener {
                this.openFolder(pinnedFolder)
                this._drawerLayout.closeDrawers()
            }
            this._navLayout.addView(view)
        }
    }

    /**
     * Gets all the file views that are currently visible.
     *
     * @return All the views that are currently visible.
     */
    private fun fileViews(): List<FileView> {
        return this._fileList.allViews.filterIsInstance<FileView>().toList()
    }

    /**
     * Returns which files are selected.
     *
     * @return A collection containing all selected files.
     */
    public fun selectedFiles(): Collection<FileOrFolder> {
        return this.fileViews().filter { it.fileSelected }.map { it.file }
    }

    /**
     * Opens the specified folder.
     *
     * @param folder    The folder to open.
     */
    public fun openFolder(folder: Folder) {
        val file = File(folder.absolutePath())
        if (folder !is ThisPhoneFolder && file.isDirectory && file.listFiles() == null) {
            Toast.makeText(this, R.string.folderNotFound, Toast.LENGTH_LONG).show()
        }
        else {
            this._history.add(folder)
            this.refresh()
        }
    }

    /**
     * Gets the currently opened folder.
     *
     * @return The currently opened folder.
     */
    public fun currentFolder(): Folder {
        return this._history.last()
    }

    /**
     * Refreshes the current folder.
     */
    public fun refresh() {
        if (this._history.isEmpty()) {
            return
        }

        // Remove all views except the two first ones which are the empty folder and error views
        this._fileList.removeViews(2, this.fileViews().size)

        // Keep the old views because inflating new views is slow. When they will get used again, their file will be set to a new value.
        this._hiddenFileViews += this.fileViews()

        this._job?.cancel()
        this._job = this.lifecycleScope.launch {
            val unrefreshedFolder = this.currentFolder()
            val folder = FileOrFolder.fromPath(unrefreshedFolder.absolutePath()) as? Folder
                ?: unrefreshedFolder

            // Set the address bar path
            this._addressBar.setSelectedFolder(folder)

            // List the files and create the views on a separate thread because this might be slow
            val viewsToAdd = try {
                this.viewsInFolder(folder)
            }
            catch (_: IOException) {
                null
            }

            // Add the new views
            if (viewsToAdd == null) {
                this._errorText.visibility = View.VISIBLE
            }
            else {
                this._errorText.visibility = View.GONE
                for (view in viewsToAdd) {
                    this._fileList.addView(view)
                }
            }
            this._emptyFolderText.visibility =
                if (viewsToAdd != null && viewsToAdd.isEmpty()) View.VISIBLE else View.GONE

            // Hide the loading text
            this._loadingText.visibility = View.GONE
            this._swipeRefreshLayout.visibility = View.VISIBLE

            // Reset the job
            this._job = null
        }

        this.lifecycleScope.launch {
            // Wait for 50ms before showing the loading view so that it doesn't flash if the folder loads fast enough
            delay(50.milliseconds)

            // If it's not finished loading, show the loading view
            if (this._job != null) {
                this._loadingText.visibility = View.VISIBLE
                this._swipeRefreshLayout.visibility = View.GONE
            }
        }
    }

    /**
     * Checks if the specified file or folder should be shown. If the filename starts with a dot and the preference to show hidden files is off, the file won't be shown anyway.
     *
     * @param file  The file or folder to check if it should be shown.
     *
     * @return True if the file or folder should be shown, false otherwise.
     */
    protected abstract suspend fun fileShouldBeShown(file: FileOrFolder): Boolean

    /**
     * Gets the file views that should be displayed when opening a given folder.
     *
     * @param folder    The folder to get the files in.
     *
     * @return A list of the views that should be displayed when opening the given folder.
     */
    private suspend fun viewsInFolder(
        folder: Folder
    ): List<FileView> = withContext(Dispatchers.IO) {
        return@withContext folder.files()
            .filter { this.fileShouldBeShown(it) && (!it.hidden() || Preferences.showHiddenFiles) }
            .sortedBy { it.name().lowercase() }
            .sortedBy { it is GeneralFile }
            .map { this.createFileView(it) }
    }

    /**
     * Creates a file view for the specified file or folder.
     *
     * @param file  The file or folder to create the view for.
     *
     * @return The created view.
     */
    private fun createFileView(file: FileOrFolder): FileView {
        val view: FileView = this._hiddenFileViews.removeFirstOrNull() ?: FileView(this)
        view.file = file
        view.setOnClickListener {
            if (this.selectedFiles().isEmpty()) {
                this.onFileClick(view)
            }
            else {
                view.fileSelected = !view.fileSelected
            }
        }
        view.setOnLongClickListener { this.onFileLongClick(view) }
        view.setOnDragListener { _, event -> this.onFileDrag(view, event) }
        return view
    }

    /**
     * Function that should be called when a file view is clicked on and no files are currently selected (if files are currently selected, clicking on a file toggles its selected status).
     *
     * @param view  The view that has been clicked on.
     */
    protected abstract fun onFileClick(view: FileView)

    /**
     * Function that should be called when a file view is long clicked on.
     *
     * @param view  The view that has been clicked on.
     *
     * @return True for compatibility with setOnLongClickListener.
     */
    private fun onFileLongClick(view: FileView): Boolean {
        if (view.file in this.selectedFiles()) {
            val dragData =
                ClipData.newPlainText(
                    view.file.baseName(),
                    view.file.absolutePath()
                )
            val dragShadow = View.DragShadowBuilder(view)
            view.startDragAndDrop(dragData, dragShadow, null, 0)
            view.updateDragShadow(null)    // Initially hide the drag shadow, we don't want it to be shown immediately because it might be a long click to show the context menu
            this._longClickedView = view
        }
        else {
            view.fileSelected = true
        }
        return true
    }

    /**
     * Function that should be called when a drag event occurs on a file view.
     *
     * @param fileView  The view that the file has been dropped onto. So if file A is dropped into folder B, this will be the view for folder B. To get file A, use `this.selectedFiles()`.
     * @param event     The drag event.
     *
     * @return True for compatibility with setOnDragListener.
     */
    private fun onFileDrag(fileView: FileView, event: DragEvent): Boolean {
        when (event.action) {
            DragEvent.ACTION_DROP -> {
                this.showContextMenuIfNeeded(fileView, event.x, event.y)
                this._longClickedView = null
            }

            DragEvent.ACTION_DRAG_EXITED -> {
                if (this._longClickedView != null) {
                    // If the drag moves out of the original view, show the drag shadow because then we're sure that it's a drag and drop and not a simple long click
                    fileView.updateDragShadow(View.DragShadowBuilder(this._longClickedView))
                    this._longClickedView = null
                }
            }

            DragEvent.ACTION_DRAG_ENDED -> {
                this._timer.stop()
            }

            DragEvent.ACTION_DRAG_LOCATION -> {
                val fileViewLocation = IntArray(2)
                fileView.getLocationOnScreen(fileViewLocation)
                val eventY = fileViewLocation[1] + event.y
                this.updateScrollTimer(eventY)
            }
        }
        return true
    }

    /**
     * Shows a context menu on `fileView` unless a file is dragged onto itself or onto a non-folder.
     *
     * @param fileView  The view that the file has been dropped onto. So if file A is dropped into folder B, this will be the view for folder B. To get file A, use `this.selectedFiles()`.
     * @param x         The x-coordinate to show the context menu at relative to `fileView`.
     * @param y         The y-coordinate to show the context menu at relative to `fileView`.
     */
    private fun showContextMenuIfNeeded(
        fileView: FileView,
        x: Float,
        y: Float
    ) = this.lifecycleScope.launch {
        val file = fileView.file
        val showContextMenu =
            // If it's dropped onto itself, check if it's left the initial view. If it hasn't, it's a regular long click in which case show the context menu, otherwise do nothing.
            if (file in this.selectedFiles()) this._longClickedView == fileView
            // If it's dropped onto something else, it's a copy/move. Always show the context menu in this case, the main activity will handle showing the correct options.
            else file is Folder || (file is LnkFile && file.target() is Folder)
        if (showContextMenu) {
            fileView.showContextMenu(x, y)
        }
    }

    /**
     * Makes the scroll timer scroll up or down if `eventY` is close to the top or bottom of the screen, and stops the scroll timer if it isn't.
     *
     * @param y The y-coordinate of the event relative to the entire screen.
     */
    private fun updateScrollTimer(y: Float) {
        val scrollViewLocation = IntArray(2)
        this._scrollView.getLocationOnScreen(scrollViewLocation)

        val top = scrollViewLocation[1]
        val bottom = scrollViewLocation[1] + this._scrollView.height
        val scrollThreshold = 20
        val scrollSpeed = 300   // Pixels per second
        val scrollInterval = 50 // Milliseconds
        val scrollDistancePerCallback = scrollSpeed * scrollInterval / 1000

        if (this._timer.isRunning) {
            if (y > top + scrollThreshold && y < bottom - scrollThreshold) {
                this._timer.stop()
            }
        }
        else {
            if (y <= top + scrollThreshold) {
                this._timer.setInterval(
                    { this._scrollView.scrollBy(0, -scrollDistancePerCallback) },
                    scrollInterval
                )
            }
            else if (y >= bottom - scrollThreshold) {
                this._timer.setInterval(
                    { this._scrollView.scrollBy(0, scrollDistancePerCallback) },
                    scrollInterval
                )
            }
        }
    }

    /**
     * Shows a dialog allowing the user to input text.
     *
     * @param title         The title of the dialog.
     * @param defaultValue  The value to show by default.
     * @param isUrl         If true, a URL will be expected as input. If false, a file name will be expected as input.
     *
     * @return The selected name, guaranteed to be valid, or null if the dialog is canceled or if an invalid name is specified.
     */
    public suspend fun showInputDialog(
        title: String,
        defaultValue: String,
        isUrl: Boolean
    ): String? {
        val input = EditText(this)
        input.inputType = InputType.TYPE_CLASS_TEXT
        if (isUrl) {
            input.inputType = input.inputType or InputType.TYPE_TEXT_VARIATION_URI
            input.setHint(R.string.hintPasteFromBrowser)
        }
        input.setText(defaultValue)

        val result = AlertDialog.Builder(this)
            .setTitle(title)
            .setView(input)
            .showAsync(R.string.ok, R.string.cancel)
        if (!result) {
            return null
        }
        val name = input.text.toString().trim()
        if (isUrl) {
            if (UrlValidator().isValid(name)) {
                return name
            }
            else {
                Toast.makeText(this, R.string.invalidUrl, Toast.LENGTH_SHORT)
                    .show()
                return null
            }
        }
        else {
            if (validateName(this, name)) {
                return name
            }
            else {
                return null
            }
        }
    }

    /**
     * Checks that the given file/folder name is valid and not already in use, and shows the appropriate error message otherwise.
     *
     * @param name  The name to validate without the path. The file/folder is assumed to be inside the current folder.
     *
     * @return True if the name is valid, false otherwise.
     */
    private fun validateName(activity: FileExplorerActivity, name: String): Boolean {
        if (name.isEmpty()) {
            Toast.makeText(activity, R.string.emptyNotAllowed, Toast.LENGTH_SHORT).show()
            return false
        }
        if (name.contains("/")) {
            Toast.makeText(activity, R.string.slashNotAllowed, Toast.LENGTH_SHORT).show()
            return false
        }
        if (File(activity.currentFolder().absolutePath() + "/" + name).exists()) {
            Toast.makeText(
                activity,
                activity.getString(R.string.alreadyExists, name),
                Toast.LENGTH_SHORT
            ).show()
            return false
        }
        return true
    }
}
package io.github.gustavlindberg99.files.activity

import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import com.github.gustavlindberg99.androidsuspendutils.launch
import io.github.gustavlindberg99.files.R
import io.github.gustavlindberg99.files.file.Archive
import io.github.gustavlindberg99.files.file.FileOrFolder
import io.github.gustavlindberg99.files.file.Folder
import io.github.gustavlindberg99.files.file.LnkFile
import io.github.gustavlindberg99.files.file.UrlFile
import io.github.gustavlindberg99.files.utils.uriToFile

/**
 * The main activity, in which the list of files is displayed.
 */
class MainActivity : FileExplorerActivity(R.layout.activity_main) {
    protected override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val uri = this.intent.data
        if (uri != null) {
            this.handleOpenFile(uri)
        }
    }

    protected override fun onFileClick(view: FileView) {
        view.file.open(this)
    }

    protected override suspend fun fileShouldBeShown(file: FileOrFolder): Boolean {
        return true
    }

    /**
     * Handles a request from another app to open a file with this app.
     *
     * @param uri   The URI to open.
     */
    private fun handleOpenFile(uri: Uri) = this.lifecycleScope.launch {
        val file: FileOrFolder? = uriToFile(this, uri)
        if (file !is Archive && file !is LnkFile && file !is UrlFile) {
            Toast.makeText(this, R.string.formatNotSupported, Toast.LENGTH_SHORT).show()
        }
        else {
            file.open(this)
        }
        if (file !is Folder && (file !is LnkFile || file.target() !is Folder)) {
            this.finish()
        }
    }
}
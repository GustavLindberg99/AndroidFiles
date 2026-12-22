package io.github.gustavlindberg99.files.activity

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.lifecycle.lifecycleScope
import com.github.gustavlindberg99.androidsuspendutils.launch
import com.github.gustavlindberg99.androidsuspendutils.withContext
import io.github.gustavlindberg99.files.R
import io.github.gustavlindberg99.files.file.Directory
import io.github.gustavlindberg99.files.file.Drive
import io.github.gustavlindberg99.files.file.FileOrFolder
import io.github.gustavlindberg99.files.file.FileWithCustomIcon
import io.github.gustavlindberg99.files.file.GeneralFile
import io.github.gustavlindberg99.files.file.LnkFile
import io.github.gustavlindberg99.files.file.ThisPhoneFolder
import io.github.gustavlindberg99.files.file.Trash
import io.github.gustavlindberg99.files.file.UrlFile
import io.github.gustavlindberg99.files.utils.fileSizeToString
import kotlinx.coroutines.NonCancellable
import java.io.File
import java.io.IOException
import java.nio.file.attribute.FileTime
import java.text.DateFormat

class PropertiesActivity : AppCompatActivity() {
    companion object {
        public const val FILE_PATH = "filePath"
    }

    private lateinit var _file: FileOrFolder
    private val _fileName: EditText by lazy { this.findViewById(R.id.PropertiesActivity_fileName) }

    public override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_properties)
        this.supportActionBar!!.elevation = 0.0f

        val path = this.intent?.getStringExtra(FILE_PATH)
        this.lifecycleScope.launch {
            val file = if (path == null) null else FileOrFolder.fromPath(path)
            if (file == null) {
                Toast.makeText(this, R.string.failedToViewProperties, Toast.LENGTH_LONG).show()
                this.finish()
                return@launch
            }
            this._file = file

            this.initializeIcon()
            this.initializeFileName()
            this.initializeType()
            this.initializeSizeAndContents()
            this.initializeCompressedSize()
            this.initializeLastModified()
            this.initializeTarget()
            this.initializeOriginalLocation()
            this.initializeDeletionDate()
            this.initializeMediaFolder()
        }
    }

    public override fun onStop() {
        super.onStop()
        val newName = this._fileName.text.toString()
        val file = this._file
        if (newName != file.name()) {
            this.lifecycleScope.launch {
                try {
                    withContext(NonCancellable) {
                        file.rename(newName)
                    }
                }
                catch (e: IOException) {
                    Log.w(this.javaClass.name, e.message, e)
                    Toast.makeText(
                        this,
                        this.getString(R.string.failedToRename, file.name(), newName),
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    /**
     * Initializes icon button with the current icon, and enable clicking it to change the icon if possible.
     */
    private fun initializeIcon() {
        val file = this._file
        val iconButton: ImageButton = this.findViewById(R.id.PropertiesActivity_iconButton)
        iconButton.setImageDrawable(file.icon())
        if (file is FileWithCustomIcon) {
            iconButton.isEnabled = true
            val iconSelectorLauncher = IconSelectorActivity.createResultLauncher(this, { icon ->
                try {
                    file.setIcon(icon)
                    iconButton.setImageDrawable(icon.drawable)
                }
                catch (e: IOException) {
                    Log.w(this.javaClass.name, e.message, e)
                    Toast.makeText(this, R.string.failedToChangeIcon, Toast.LENGTH_LONG).show()
                }
            })
            iconButton.setOnClickListener {
                val intent = Intent(this, IconSelectorActivity::class.java)
                intent.putExtra(IconSelectorActivity.RELATIVE_PATH_ROOT, this._file.absolutePath())
                iconSelectorLauncher.launch(intent)
            }
        }
        else {
            iconButton.isEnabled = false
        }
    }

    /**
     * Initializes the text field containing the name of this file. The callback to rename the file is set up in onStop().
     */
    private fun initializeFileName() {
        this._fileName.setText(this._file.name())
        if (this._file is ThisPhoneFolder || this._file is Drive || this._file is Trash) {
            this._fileName.isEnabled = false
        }
    }

    /**
     * Initializes the row containing the file's type.
     */
    private fun initializeType() {
        val typeRow: TextView = this.findViewById(R.id.PropertiesActivity_typeRow)
        val typeString =
            if (this._file.extension().isEmpty()) this._file.typeName()
            else "${this._file.typeName()} (.${this._file.extension()})"
        typeRow.text = this.getString(R.string.type, typeString)
    }

    /**
     * Initializes the rows containing the file's size and this folder's contents.
     */
    private fun initializeSizeAndContents() = this.lifecycleScope.launch {
        val sizeRow: TextView = this.findViewById(R.id.PropertiesActivity_sizeRow)
        val contentsRow: TextView = this.findViewById(R.id.PropertiesActivity_contentsRow)
        val file = this._file
        if (file is GeneralFile) {
            val size = file.size
            sizeRow.text = this.getString(R.string.size, fileSizeToString(size), size)
            contentsRow.visibility = View.GONE
        }
        else if (file is Drive) {
            sizeRow.text = this.getString(
                R.string.freeDiskSpace,
                fileSizeToString(file.freeDiskSpace()),
                fileSizeToString(file.totalDiskSpace())
            )
        }
        else if (file is Directory) {
            val allFilesAndFolders = file.recursiveFiles()
            val allFiles = allFilesAndFolders.filterIsInstance<GeneralFile>()
            val size = allFiles.sumOf { it.size }
            sizeRow.text = this.getString(
                R.string.size,
                fileSizeToString(size),
                size
            )
            contentsRow.text = this.getString(
                R.string.contents,
                allFiles.size,
                allFilesAndFolders.size - allFiles.size
            )
        }
        else {
            sizeRow.visibility = View.GONE
            contentsRow.visibility = View.GONE
        }
    }

    /**
     * Initializes the row containing the file's compressed size.
     */
    private fun initializeCompressedSize() = this.lifecycleScope.launch {
        val compressedSizeRow: TextView =
            this.findViewById(R.id.PropertiesActivity_compressedSizeRow)
        val compressedSize = (this._file as? GeneralFile)?.compressedSize()
        if (compressedSize != null) {
            compressedSizeRow.text = this.getString(
                R.string.compressedSize,
                fileSizeToString(compressedSize),
                compressedSize
            )
        }
        else {
            compressedSizeRow.visibility = View.GONE
        }
    }

    /**
     * Initializes the row containing the file's last modified date.
     */
    private fun initializeLastModified() = this.lifecycleScope.launch {
        val lastModifiedRow: TextView =
            this.findViewById(R.id.PropertiesActivity_lastModifiedRow)
        val lastModified: FileTime? = this._file.lastModified()
        if (this._file !is ThisPhoneFolder && lastModified != null) {
            lastModifiedRow.text = this.getString(
                R.string.lastModified,
                DateFormat.getDateTimeInstance().format(lastModified.toMillis())
            )
        }
        else {
            lastModifiedRow.visibility = View.GONE
        }
    }

    /**
     * Initializes the row containing the shortcut's target.
     */
    private fun initializeTarget() = this.lifecycleScope.launch {
        val targetRow: TextView = this.findViewById(R.id.PropertiesActivity_targetRow)
        val file = this._file
        if (file is LnkFile) {
            targetRow.text = this.getString(R.string.target, file.target()?.absolutePath())
        }
        else if (file is UrlFile) {
            targetRow.text = this.getString(R.string.target, file.targetUrl())
        }
        else {
            targetRow.visibility = View.GONE
        }
    }

    /**
     * Initializes the row containing the trashed file's original location.
     */
    private fun initializeOriginalLocation() {
        val originalLocationRow: TextView =
            this.findViewById(R.id.PropertiesActivity_originalLocationRow)
        val originalLocation = this._file.originalLocation()
        if (originalLocation != null) {
            originalLocationRow.text = this.getString(R.string.originalLocation, originalLocation)
        }
        else {
            originalLocationRow.visibility = View.GONE
        }
    }

    /**
     * Initializes the row containing the trashed file's deletion date.
     */
    private fun initializeDeletionDate() {
        val deletionDateRow: TextView =
            this.findViewById(R.id.PropertiesActivity_deletionDateRow)
        val deletionDate = this._file.deletionDate()
        if (deletionDate != null) {
            deletionDateRow.text = this.getString(
                R.string.deletionDate,
                DateFormat.getDateTimeInstance().format(deletionDate.toMillis())
            )
        }
        else {
            deletionDateRow.visibility = View.GONE
        }
    }

    /**
     * Initializes the switch allowing to choose if this directory is a media folder.
     */
    private fun initializeMediaFolder() {
        val mediaFolderSwitch: SwitchCompat by lazy { this.findViewById(R.id.PropertiesActivity_mediaFolderSwitch) }
        val file = this._file
        if (file is Directory) {
            mediaFolderSwitch.isEnabled = file.canBeMediaDirectory()
            mediaFolderSwitch.isChecked = file.isMediaDirectory()
            mediaFolderSwitch.setOnCheckedChangeListener { _, isChecked: Boolean ->
                val nomediaFile = File(file.absolutePath() + "/.nomedia")
                try {
                    if (isChecked) {
                        if (!nomediaFile.delete()) {
                            throw IOException("Failed to delete ${nomediaFile.absolutePath}")
                        }
                    }
                    else {
                        if (!nomediaFile.createNewFile()) {
                            throw IOException("Failed to create file ${nomediaFile.absolutePath}")
                        }
                    }
                }
                catch (e: IOException) {
                    Log.w(this.javaClass.name, e.message, e)
                    Toast.makeText(this, R.string.nomediaError, Toast.LENGTH_LONG).show()
                    mediaFolderSwitch.isChecked = !isChecked
                }
            }
        }
        else {
            mediaFolderSwitch.visibility = View.GONE
        }
    }
}
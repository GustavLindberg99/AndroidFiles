package io.github.gustavlindberg99.files.utils

import io.github.gustavlindberg99.files.R
import io.github.gustavlindberg99.files.activity.App
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Paths
import kotlin.collections.iterator

/**
 * Writes contents to an ini file. If the file doesn't exist, creates it. If the file already exists, overwrites it.
 *
 * @param filePath  The absolute path of the file to write to.
 * @param contents  The contents to write as a Map<sections, Map<keys, values>>.
 *
 * @throws IOException if the file could not be written to.
 */
public fun writeIniFile(filePath: String, contents: Map<String, Map<String, Any>>) {
    var output = ""
    for ((sectionName, section) in contents) {
        output += "[$sectionName]\n"
        for ((key, value) in section) {
            output += "$key=$value\n"
        }
    }
    Files.write(Paths.get(filePath), output.encodeToByteArray())
}

/**
 * Converts a file size to a string with the appropriate unit (bytes, kB, MB, etc depending on the size).
 *
 * @param size  The file size to convert to a string.
 *
 * @return A human-readable string with the file size.
 */
public fun fileSizeToString(size: Long): String {
    val byte = 1L
    val kilobyte = 1024L
    val megabyte = 1024L * 1024L
    val gigabyte = 1024L * 1024L * 1024L
    val terabyte = 1024L * 1024L * 1024L * 1024L
    val (stringResource, unit) = when (size) {
        in 0..<kilobyte -> Pair(R.plurals.bytes, byte)
        in kilobyte..<megabyte -> Pair(R.plurals.kilobytes, kilobyte)
        in megabyte..<gigabyte -> Pair(R.plurals.megabytes, megabyte)
        in gigabyte..<terabyte -> Pair(R.plurals.gigabytes, gigabyte)
        else -> Pair(R.plurals.terabytes, terabyte)
    }
    val sizeInUnit = (size / unit).toInt()
    return App.context.resources.getQuantityString(stringResource, sizeInUnit, sizeInUnit)
}
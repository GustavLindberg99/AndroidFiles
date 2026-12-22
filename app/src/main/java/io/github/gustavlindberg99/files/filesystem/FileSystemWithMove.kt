package io.github.gustavlindberg99.files.filesystem

/**
 * A file system that has a native move operation which is faster than just copying and deleting.
 */
abstract class FileSystemWithMove : FileSystem() {
    /**
     * Moves a file.
     *
     * @param originalRelativePath      The path of the original file, relative to the file system's root.
     * @param destinationRelativePath   The path of the destination file, relative to the file system's root.
     */
    public abstract suspend fun moveFile(originalRelativePath: String, destinationRelativePath: String)
}
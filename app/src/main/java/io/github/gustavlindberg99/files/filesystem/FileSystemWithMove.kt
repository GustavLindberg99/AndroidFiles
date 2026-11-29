package io.github.gustavlindberg99.files.filesystem

abstract class FileSystemWithMove: FileSystem() {
    /**
     * Moves a file.
     *
     * @param originalRelativePath      The path of the original file, relative to the file system's root.
     * @param destinationRelativePath   The path of the destination file, relative to the file system's root.
     */
    public abstract fun moveFile(originalRelativePath: String, destinationRelativePath: String)
}
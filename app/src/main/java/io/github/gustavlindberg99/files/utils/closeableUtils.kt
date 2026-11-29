package io.github.gustavlindberg99.files.utils

import java.io.Closeable
import java.io.FilterInputStream
import java.io.InputStream

/**
 * Tries to run the callback. If it throws an exception, closes this [Closeable] then re-throws the exception. Unlike [use], only closes the closeable if an exception is thrown, otherwise leaves it open.
 *
 * @return The value returned by the callback.
 */
public inline fun <T : Closeable?, R> T.tryUse(block: (T) -> R): R {
    try {
        return block(this)
    }
    catch (e: Throwable) {
        this?.close()
        throw e
    }
}

/**
 * Returns an input stream that closes another closeable as well when closed (the closeable is closed after the input stream).
 *
 * @param inputStream   The original input stream.
 * @param closeable     The other closeable.
 *
 * @return The new input stream.
 */
public fun inputStreamWithCloseable(
    inputStream: InputStream,
    closeable: Closeable
) = object : FilterInputStream(inputStream) {
    public override fun close() {
        super.close()
        closeable.close()
    }
}
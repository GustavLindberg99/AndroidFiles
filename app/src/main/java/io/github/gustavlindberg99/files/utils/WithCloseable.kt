package io.github.gustavlindberg99.files.utils

import java.io.Closeable

class WithCloseable<R, T : Closeable>(public val value: R, public val closeable: T) : Closeable {
    operator fun component1() = this.value
    operator fun component2() = this.closeable

    public override fun close() {
        this.closeable.close()
    }
}
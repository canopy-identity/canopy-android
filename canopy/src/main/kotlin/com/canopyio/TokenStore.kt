package com.canopyio

/**
 * Where a client keeps its session between launches: the tokens, as one opaque value the SDK writes
 * and reads back.
 *
 * The client owns its store: it is handed over when the client is made and called only by that
 * client, one call at a time, off the main thread, so an implementation needs no locking of its own
 * and may do blocking work.
 */
public interface TokenStore {
    /** The value last written, or `null` when there is none. */
    public fun read(): ByteArray?

    /** Replace the stored value. */
    public fun write(data: ByteArray)

    /** Remove the stored value. Removing one that is not there is not an error. */
    public fun delete()
}

/**
 * A store that keeps the session in memory only, so it is gone when the process ends: the next
 * launch starts signed out.
 */
public class InMemoryTokenStore : TokenStore {
    private var data: ByteArray? = null

    /** The value last written, or `null`. */
    override fun read(): ByteArray? = data?.copyOf()

    /** Replace the value. */
    override fun write(data: ByteArray) {
        this.data = data.copyOf()
    }

    /** Forget the value. */
    override fun delete() {
        data = null
    }
}

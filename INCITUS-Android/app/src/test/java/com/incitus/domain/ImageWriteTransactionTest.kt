package com.incitus.domain

import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class ImageWriteTransactionTest {
    @Test fun encoding_failure_discards_without_publishing() {
        var discarded = false
        var published = false
        assertFalse(writeShareImage(
            write = { false }, publish = { published = true; true }, discard = { discarded = true }
        ))
        assertTrue(discarded)
        assertFalse(published)
    }

    @Test fun zero_row_publication_discards_the_pending_image() {
        var discarded = false
        assertFalse(writeShareImage(write = { true }, publish = { false }, discard = { discarded = true }))
        assertTrue(discarded)
    }

    @Test fun publication_exception_discards_and_preserves_the_original_error() {
        val failure = IOException("media provider unavailable")
        var discarded = false
        val caught = runCatching {
            writeShareImage(write = { true }, publish = { throw failure }, discard = { discarded = true })
        }.exceptionOrNull()
        assertSame(failure, caught)
        assertTrue(discarded)
    }

    @Test fun cleanup_failure_cannot_mask_the_write_failure() {
        val failure = IOException("disk full")
        val caught = runCatching {
            writeShareImage(write = { throw failure }, discard = { error("cleanup failed") })
        }.exceptionOrNull()
        assertSame(failure, caught)
    }

    @Test fun cancellation_cleans_up_and_propagates() {
        val cancellation = CancellationException("screen closed")
        var discarded = false
        val caught = runCatching {
            writeShareImage(write = { throw cancellation }, discard = { discarded = true })
        }.exceptionOrNull()
        assertSame(cancellation, caught)
        assertTrue(discarded)
    }

    @Test fun success_publishes_once_and_keeps_the_image() {
        var publishes = 0
        var discards = 0
        assertTrue(writeShareImage(write = { true }, publish = { publishes++; true }, discard = { discards++ }))
        assertEquals(1, publishes)
        assertEquals(0, discards)
    }
}

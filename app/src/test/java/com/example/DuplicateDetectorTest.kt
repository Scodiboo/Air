package com.example

import com.example.liteboost.data.storage.DuplicateCandidate
import com.example.liteboost.data.storage.DuplicateDetector
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.util.concurrent.atomic.AtomicInteger

class DuplicateDetectorTest {

    private val detector = DuplicateDetector()

    @Test
    fun `unique sizes never open input streams`() = runTest {
        val streamOpens = AtomicInteger(0)
        val candidates = listOf(
            DuplicateCandidate("a", 1024L) {
                streamOpens.incrementAndGet()
                ByteArrayInputStream(ByteArray(1024))
            },
            DuplicateCandidate("b", 2048L) {
                streamOpens.incrementAndGet()
                ByteArrayInputStream(ByteArray(2048))
            },
            DuplicateCandidate("c", 0L) {
                streamOpens.incrementAndGet()
                ByteArrayInputStream(ByteArray(0))
            }
        )

        val groups = detector.findDuplicates(candidates)
        assertTrue(groups.isEmpty())
        assertEquals(0, streamOpens.get())
    }

    @Test
    fun `same size with different content is not flagged as duplicate`() = runTest {
        val payloadA = ByteArray(100_000) { 1 }
        val payloadB = ByteArray(100_000) { 1 }
        // Differ only near the end (after 64 KB prefix) to test stage-2 full SHA-256 verification
        payloadB[99_999] = 9

        val candidates = listOf(
            DuplicateCandidate("file_a", payloadA.size.toLong()) { ByteArrayInputStream(payloadA) },
            DuplicateCandidate("file_b", payloadB.size.toLong()) { ByteArrayInputStream(payloadB) }
        )

        val groups = detector.findDuplicates(candidates)
        assertTrue(groups.isEmpty())
    }

    @Test
    fun `identical multi-chunk files are grouped into duplicate group`() = runTest {
        val identical = ByteArray(150_000) { index -> (index % 251).toByte() }
        val decoy = ByteArray(150_000) { 7 }

        val candidates = listOf(
            DuplicateCandidate("copy1", identical.size.toLong()) { ByteArrayInputStream(identical) },
            DuplicateCandidate("decoy", decoy.size.toLong()) { ByteArrayInputStream(decoy) },
            DuplicateCandidate("copy2", identical.size.toLong()) { ByteArrayInputStream(identical) }
        )

        val groups = detector.findDuplicates(candidates)
        assertEquals(1, groups.size)
        assertEquals(listOf("copy1", "copy2"), groups.first().candidateIds)
        assertEquals(150_000L, groups.first().fileSizeBytes)
    }
}

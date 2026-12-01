package com.example.liteboost.data.storage

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.InputStream
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

data class DuplicateCandidate(
    val id: String,
    val sizeBytes: Long,
    val openStream: () -> InputStream?
)

data class DetectedDuplicateGroup(
    val groupId: String,
    val sha256: String,
    val fileSizeBytes: Long,
    val candidateIds: List<String>
)

/**
 * Two-stage, memory-flat duplicate detector for 1-3 GB RAM devices:
 * 1) Group by exact byte size (zero I/O for unique sizes).
 * 2) Compute 64 KB prefix hash on size-matched candidates, then stream full SHA-256
 *    with a single reusable 16 KB buffer only when prefixes also collide.
 */
@Singleton
class DuplicateDetector @Inject constructor() {

    suspend fun findDuplicates(
        candidates: List<DuplicateCandidate>,
        onCandidateProgress: suspend (candidateGroups: Int, hashedCount: Int) -> Unit = { _, _ -> }
    ): List<DetectedDuplicateGroup> {
        val sizeGroups = candidates
            .asSequence()
            .filter { it.sizeBytes > 0L }
            .groupBy { it.sizeBytes }
            .values
            .filter { it.size >= 2 }

        if (sizeGroups.isEmpty()) return emptyList()

        val buffer = ByteArray(STREAM_BUFFER_BYTES)
        val totalGroups = sizeGroups.size
        var hashedCount = 0
        val duplicateGroups = ArrayList<DetectedDuplicateGroup>()

        for (group in sizeGroups) {
            currentCoroutineContext().ensureActive()

            // Stage 1: Fast 64 KB prefix digest so mismatched large files abort early
            val prefixBuckets = HashMap<String, MutableList<DuplicateCandidate>>()
            for (candidate in group) {
                currentCoroutineContext().ensureActive()
                val prefixHash = computePartialHash(candidate, buffer, PREFIX_PROBE_BYTES)
                if (prefixHash != null) {
                    prefixBuckets.getOrPut(prefixHash) { ArrayList(2) }.add(candidate)
                }
                hashedCount++
                onCandidateProgress(totalGroups, hashedCount)
            }

            // Stage 2: Full streaming SHA-256 only for prefix-matched candidates
            for (prefixGroup in prefixBuckets.values) {
                if (prefixGroup.size < 2) continue

                val fileSize = prefixGroup.first().sizeBytes
                if (fileSize <= PREFIX_PROBE_BYTES) {
                    // Entire file was already hashed within the 64 KB probe
                    val fullSha = computeFullHash(prefixGroup.first(), buffer) ?: continue
                    // Re-verify all items with full hash for safety (trivial <= 64 KB)
                    val verified = HashMap<String, MutableList<String>>()
                    for (item in prefixGroup) {
                        currentCoroutineContext().ensureActive()
                        val sha = computeFullHash(item, buffer) ?: continue
                        verified.getOrPut(sha) { ArrayList(2) }.add(item.id)
                    }
                    verified.forEach { (sha, ids) ->
                        if (ids.size >= 2) {
                            duplicateGroups += DetectedDuplicateGroup(
                                groupId = "dup_${sha.take(12)}_$fileSize",
                                sha256 = sha,
                                fileSizeBytes = fileSize,
                                candidateIds = ids
                            )
                        }
                    }
                    continue
                }

                val fullBuckets = HashMap<String, MutableList<String>>()
                for (candidate in prefixGroup) {
                    currentCoroutineContext().ensureActive()
                    val fullSha = computeFullHash(candidate, buffer) ?: continue
                    fullBuckets.getOrPut(fullSha) { ArrayList(2) }.add(candidate.id)
                }
                fullBuckets.forEach { (sha, ids) ->
                    if (ids.size >= 2) {
                        duplicateGroups += DetectedDuplicateGroup(
                            groupId = "dup_${sha.take(12)}_$fileSize",
                            sha256 = sha,
                            fileSizeBytes = fileSize,
                            candidateIds = ids
                        )
                    }
                }
            }
        }

        return duplicateGroups.sortedByDescending { it.fileSizeBytes * (it.candidateIds.size - 1) }
    }

    private fun computePartialHash(
        candidate: DuplicateCandidate,
        buffer: ByteArray,
        maxBytes: Int
    ): String? {
        return try {
            candidate.openStream()?.use { stream ->
                val digest = MessageDigest.getInstance("SHA-256")
                var remaining = maxBytes
                while (remaining > 0) {
                    val toRead = minOf(buffer.size, remaining)
                    val read = stream.read(buffer, 0, toRead)
                    if (read <= 0) break
                    digest.update(buffer, 0, read)
                    remaining -= read
                }
                digest.digest().toHexString()
            }
        } catch (_: SecurityException) {
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun computeFullHash(
        candidate: DuplicateCandidate,
        buffer: ByteArray
    ): String? {
        return try {
            candidate.openStream()?.use { stream ->
                val digest = MessageDigest.getInstance("SHA-256")
                while (true) {
                    val read = stream.read(buffer)
                    if (read <= 0) break
                    digest.update(buffer, 0, read)
                }
                digest.digest().toHexString()
            }
        } catch (_: SecurityException) {
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun ByteArray.toHexString(): String = buildString(size * 2) {
        for (byte in this@toHexString) {
            val v = byte.toInt() and 0xFF
            append(HEX_CHARS[v ushr 4])
            append(HEX_CHARS[v and 0x0F])
        }
    }

    companion object {
        const val STREAM_BUFFER_BYTES = 16 * 1024 // 16 KB fixed buffer
        const val PREFIX_PROBE_BYTES = 64 * 1024  // 64 KB early-reject probe
        private val HEX_CHARS = "0123456789abcdef".toCharArray()
    }
}

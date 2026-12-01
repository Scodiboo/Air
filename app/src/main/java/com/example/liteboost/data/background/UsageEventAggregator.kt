package com.example.liteboost.data.background

import android.app.usage.UsageEvents
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import javax.inject.Inject
import javax.inject.Singleton

data class AggregatedUsageFrequency(
    val foregroundMoveCount: Int,
    val totalForegroundMillis: Long,
    val lastForegroundMillis: Long
)

/**
 * Single-pass streaming aggregator for UsageStatsManager.queryEvents().
 * Uses one reusable UsageEvents.Event instance and compact per-package accumulators
 * so memory stays flat even across thousands of events on 1 GB RAM devices.
 */
@Singleton
class UsageEventAggregator @Inject constructor() {

    private class MutablePackageAccumulator {
        var foregroundMoves: Int = 0
        var totalForegroundMillis: Long = 0L
        var lastResumeTimestamp: Long = 0L
        var lastForegroundMillis: Long = 0L
    }

    suspend fun aggregate(events: UsageEvents): Map<String, AggregatedUsageFrequency> {
        val accumulators = HashMap<String, MutablePackageAccumulator>(64)
        val reusableEvent = UsageEvents.Event()
        var processed = 0

        while (events.hasNextEvent()) {
            if (++processed % 256 == 0) {
                currentCoroutineContext().ensureActive()
            }
            if (!events.getNextEvent(reusableEvent)) break
            val pkg = reusableEvent.packageName ?: continue
            processEvent(
                accumulators = accumulators,
                packageName = pkg,
                eventType = reusableEvent.eventType,
                timestamp = reusableEvent.timeStamp
            )
        }

        return buildResultMap(accumulators)
    }

    fun aggregateRawEvents(
        events: Sequence<Triple<String, Int, Long>>
    ): Map<String, AggregatedUsageFrequency> {
        val accumulators = HashMap<String, MutablePackageAccumulator>(32)
        for ((pkg, type, ts) in events) {
            processEvent(accumulators, pkg, type, ts)
        }
        return buildResultMap(accumulators)
    }

    private fun processEvent(
        accumulators: HashMap<String, MutablePackageAccumulator>,
        packageName: String,
        eventType: Int,
        timestamp: Long
    ) {
        when (eventType) {
            EVENT_ACTIVITY_RESUMED -> {
                val acc = accumulators.getOrPut(packageName) { MutablePackageAccumulator() }
                acc.foregroundMoves++
                acc.lastResumeTimestamp = timestamp
                if (timestamp > acc.lastForegroundMillis) {
                    acc.lastForegroundMillis = timestamp
                }
            }
            EVENT_ACTIVITY_PAUSED -> {
                val acc = accumulators[packageName] ?: return
                if (acc.lastResumeTimestamp > 0L && timestamp > acc.lastResumeTimestamp) {
                    val delta = (timestamp - acc.lastResumeTimestamp).coerceAtMost(MAX_SINGLE_SESSION_MILLIS)
                    acc.totalForegroundMillis += delta
                    acc.lastResumeTimestamp = 0L
                }
            }
        }
    }

    private fun buildResultMap(
        accumulators: Map<String, MutablePackageAccumulator>
    ): Map<String, AggregatedUsageFrequency> {
        if (accumulators.isEmpty()) return emptyMap()
        val result = HashMap<String, AggregatedUsageFrequency>(accumulators.size)
        for ((pkg, acc) in accumulators) {
            result[pkg] = AggregatedUsageFrequency(
                foregroundMoveCount = acc.foregroundMoves,
                totalForegroundMillis = acc.totalForegroundMillis,
                lastForegroundMillis = acc.lastForegroundMillis
            )
        }
        return result
    }

    companion object {
        // UsageEvents.Event.ACTIVITY_RESUMED / MOVE_TO_FOREGROUND == 1 across API 26-35
        const val EVENT_ACTIVITY_RESUMED = 1
        // UsageEvents.Event.ACTIVITY_PAUSED / MOVE_TO_BACKGROUND == 2 across API 26-35
        const val EVENT_ACTIVITY_PAUSED = 2
        private const val MAX_SINGLE_SESSION_MILLIS = 12L * 60L * 60L * 1000L
    }
}

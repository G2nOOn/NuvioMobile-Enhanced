package com.nuvio.app.features.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import com.nuvio.app.core.logging.InAppLogger
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * Fork debug: why the Settings page lags, written to Settings > Advanced > Debug Logs
 * (category "SettingsTiming"). Times are milliseconds since that Settings screen was created.
 *
 * It logs:
 * - when the first layout and the first frame were done (reading all the settings groups
 *   happens before that)
 * - each time one of the settings groups the Settings screen watches changes, with its name
 *   (the whole Settings screen is redrawn for that)
 * - once a second while frames are slow or the screen was redrawn: frames drawn, slow frames
 *   (over 25 ms), the slowest one, and how many times the whole screen was redrawn
 *
 * Measure-only: the groups are read through snapshotFlow, outside the screen's own drawing,
 * so watching them does not cause extra redraws.
 */
internal class SettingsTimingProbe(label: String) {
    private val opened: TimeMark = TimeSource.Monotonic.markNow()
    internal var compositions = 0
    internal var groupChanges = 0

    init {
        log("---- Settings screen created (starts on $label)")
    }

    fun log(message: String) {
        InAppLogger.info(TAG, message)
    }

    fun logTimed(message: String) {
        log("+${opened.elapsedNow().inWholeMilliseconds}ms $message")
    }

    companion object {
        const val TAG = "SettingsTiming"
        const val SlowFrameMs = 25L
    }
}

@Composable
internal fun rememberSettingsTimingProbe(initialPageName: String): SettingsTimingProbe =
    remember { SettingsTimingProbe(initialPageName) }

/**
 * [watched] gives each settings group's name and a reader for its current value. The readers
 * point at the screen's own collected states, which stay the same objects for the screen's life.
 */
@Composable
internal fun SettingsTimingProbe.Watch(
    page: String,
    active: Boolean,
    watched: List<Pair<String, () -> Any?>>,
) {
    val probe = this
    val readers = remember { watched }

    SideEffect {
        probe.compositions++
        if (probe.compositions == 1) probe.logTimed("$page: first layout done (${readers.size} settings groups read)")
    }

    LaunchedEffect(Unit) {
        var last: List<Any?>? = null
        snapshotFlow { readers.map { it.second() } }.collect { values ->
            val previous = last
            last = values
            if (previous == null) return@collect
            // A settings group hands out a new object only when its value changed.
            val changed = values.indices
                .filter { index -> previous.getOrNull(index) !== values[index] }
                .map { index -> readers[index].first }
            if (changed.isNotEmpty()) {
                probe.groupChanges++
                probe.logTimed("$page: settings changed, so the whole Settings screen redraws: ${changed.joinToString()}")
            }
        }
    }

    // The Debug Logs page itself is skipped: its list redraws for every new log line.
    LaunchedEffect(page, active) {
        if (!active || page == SettingsPage.DebugLogs.name) return@LaunchedEffect
        val first = withFrameNanos { it }
        probe.logTimed("$page: first frame drawn")
        var windowStart = first
        var last = first
        var frames = 0
        var slow = 0
        var worst = 0L
        var compositionsAtStart = probe.compositions
        var changesAtStart = probe.groupChanges
        while (true) {
            val now = withFrameNanos { it }
            val gapMs = (now - last) / 1_000_000
            last = now
            frames++
            if (gapMs > SettingsTimingProbe.SlowFrameMs) slow++
            if (gapMs > worst) worst = gapMs
            if (now - windowStart >= 1_000_000_000L) {
                val redraws = probe.compositions - compositionsAtStart
                val changes = probe.groupChanges - changesAtStart
                if (slow > 0 || redraws > 0) {
                    probe.logTimed(
                        "$page: last second: $frames frames, $slow slow (over ${SettingsTimingProbe.SlowFrameMs} ms), " +
                            "slowest $worst ms, whole screen redrawn $redraws times, settings changes $changes",
                    )
                }
                windowStart = now
                frames = 0
                slow = 0
                worst = 0
                compositionsAtStart = probe.compositions
                changesAtStart = probe.groupChanges
            }
        }
    }
}

package com.nuvio.app.features.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import com.nuvio.app.core.logging.InAppLogger
import com.nuvio.app.core.ui.smooth.SmoothnessMode
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * Fork debug: why the Settings page lags, written to Settings > Advanced > Debug Logs
 * (category "SettingsTiming"). Times are milliseconds since that Settings screen was created.
 *
 * Only while Settings > Layout > Performance > Timing logs is on. It logs:
 * - when the first frame was drawn (reading all the settings groups happens before that)
 * - each time one of the settings groups the Settings screen watches changes, with its name
 *   (the whole Settings screen is redrawn for that)
 * - visible hitches: a frame over 50 ms, at most one line a second, with the redraw count
 *
 * Measure-only: the groups are read through snapshotFlow, outside the screen's own drawing,
 * so watching them does not cause extra redraws.
 */
internal class SettingsTimingProbe(label: String) {
    private val opened: TimeMark = TimeSource.Monotonic.markNow()
    internal var compositions = 0
    internal var groupChanges = 0

    init {
        log("---- Settings opened (on $label)")
    }

    fun log(message: String) {
        if (SmoothnessMode.debugLogs) InAppLogger.info(TAG, message)
    }

    fun logTimed(message: String) {
        log("+${opened.elapsedNow().inWholeMilliseconds}ms $message")
    }

    companion object {
        const val TAG = "SettingsTiming"
        const val SlowFrameMs = 50L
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

    SideEffect { probe.compositions++ }

    LaunchedEffect(Unit) {
        if (!SmoothnessMode.debugLogs) return@LaunchedEffect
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
                probe.logTimed("$page: whole screen redrawn because these changed: ${changed.joinToString()}")
            }
        }
    }

    // The Debug Logs page itself is skipped: its list redraws for every new log line.
    LaunchedEffect(page, active, SmoothnessMode.debugLogs) {
        if (!SmoothnessMode.debugLogs || !active || page == SettingsPage.DebugLogs.name) return@LaunchedEffect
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
                // Over 5 s means the app was in the background, not a hitch.
                if (slow > 0 && worst < 5_000) {
                    probe.logTimed(
                        "$page: hitch $worst ms ($slow frames over ${SettingsTimingProbe.SlowFrameMs} ms in the last " +
                            "second, $frames frames drawn, whole screen redrawn $redraws times, settings changes $changes)",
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

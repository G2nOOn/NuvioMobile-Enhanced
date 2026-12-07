package com.nuvio.app.features.player.seekpreview

/**
 * Fork: how warm the phone is, for pacing the seek-bar pictures.
 * 0 normal, 1 warm ("fair"), 2 hot ("serious"), 3 very hot ("critical").
 */
internal expect fun seekPreviewThermalLevel(): Int

internal fun thermalName(level: Int): String = when (level) {
    0 -> "normal"
    1 -> "warm"
    2 -> "hot"
    3 -> "very hot"
    else -> "unknown"
}

/** Fork: true when the battery is below 20% and not charging (the background pictures pause). */
internal expect fun seekPreviewBatteryLow(): Boolean

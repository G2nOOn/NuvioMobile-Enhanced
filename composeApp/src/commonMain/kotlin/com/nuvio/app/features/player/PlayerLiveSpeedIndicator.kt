package com.nuvio.app.features.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.player_live_bitrate_label
import nuvio.composeapp.generated.resources.player_live_speed_label
import org.jetbrains.compose.resources.stringResource

private const val LiveNetworkSpeedPollMs = 1_000L
private const val BitratePollEveryTicks = 5
private const val BitrateSmoothing = 0.4

/** How well the current download speed covers what the video needs. */
internal enum class LiveSpeedHealth { Unknown, Good, Fair, Poor }

internal data class LiveNetworkSpeed(
    val speedText: String,
    /** Video bitrate label (e.g. "12.4 Mbps"), or null when the engine can't report it. */
    val bitrateText: String?,
    val health: LiveSpeedHealth,
)

/**
 * Compares the measured download speed with the bitrate the video needs.
 *
 * The engine only downloads while its buffer has room, so a low or zero rate with a full
 * buffer is normal and must not read as a problem. The buffer therefore overrides the ratio.
 */
internal fun liveSpeedHealth(
    bytesPerSecond: Long,
    videoBitsPerSecond: Int?,
    bufferAheadMs: Long,
    isBuffering: Boolean,
): LiveSpeedHealth {
    if (isBuffering) return LiveSpeedHealth.Poor
    if (bufferAheadMs >= 30_000L) return LiveSpeedHealth.Good
    val requiredBytesPerSecond = videoBitsPerSecond?.takeIf { it > 0 }?.let { it / 8.0 }
        ?: return LiveSpeedHealth.Unknown
    val ratio = bytesPerSecond.coerceAtLeast(0L) / requiredBytesPerSecond
    return when {
        ratio >= 1.5 -> LiveSpeedHealth.Good
        ratio >= 1.0 -> LiveSpeedHealth.Fair
        // Below real-time speed, but a 10s cushion means playback is still safe for now.
        bufferAheadMs >= 10_000L -> LiveSpeedHealth.Fair
        else -> LiveSpeedHealth.Poor
    }
}

internal fun formatLiveBitrate(bitsPerSecond: Int): String =
    when {
        bitsPerSecond >= 1_000_000 -> {
            val tenths = (bitsPerSecond / 100_000.0).roundToInt()
            "${tenths / 10}.${tenths % 10} Mbps"
        }
        bitsPerSecond >= 1_000 -> "${(bitsPerSecond / 1_000.0).roundToInt()} kbps"
        else -> "$bitsPerSecond bps"
    }

/**
 * Polls the engine once per second for the real download rate while [enabled], and the video
 * bitrate every few seconds. [snapshot] is read inside the polling loop, so playback progress
 * never recomposes the caller. Returns null when disabled or when the engine reports no rate.
 */
@Composable
internal fun rememberLiveNetworkSpeed(
    controller: PlayerEngineController?,
    enabled: Boolean,
    snapshot: () -> PlayerPlaybackSnapshot,
): LiveNetworkSpeed? {
    val state by produceState<LiveNetworkSpeed?>(null, controller, enabled) {
        value = null
        if (!enabled || controller == null) return@produceState
        var smoothedBitrate: Double? = null
        var tick = 0
        while (true) {
            if (tick % BitratePollEveryTicks == 0) {
                controller.getMediaInfo().videoBitrate?.takeIf { it > 0 }?.let { measured ->
                    smoothedBitrate = smoothedBitrate
                        ?.let { it * (1 - BitrateSmoothing) + measured * BitrateSmoothing }
                        ?: measured.toDouble()
                }
            }
            tick++
            val bytesPerSecond = controller.networkSpeedBytesPerSecond()
            value = if (bytesPerSecond == null) {
                null
            } else {
                val bitrate = smoothedBitrate?.roundToInt()
                val current = snapshot()
                LiveNetworkSpeed(
                    speedText = formatNetworkSpeed(bytesPerSecond),
                    bitrateText = bitrate?.let(::formatLiveBitrate),
                    health = liveSpeedHealth(
                        bytesPerSecond = bytesPerSecond,
                        videoBitsPerSecond = bitrate,
                        bufferAheadMs = current.bufferedPositionMs - current.positionMs,
                        isBuffering = current.isLoading && !current.isOpening,
                    ),
                )
            }
            delay(LiveNetworkSpeedPollMs)
        }
    }
    return state
}

private val HealthGood = Color(0xFF4ADE80)
private val HealthFair = Color(0xFFFBBF24)
private val HealthPoor = Color(0xFFF87171)

private fun LiveSpeedHealth.tint(): Color = when (this) {
    LiveSpeedHealth.Good -> HealthGood
    LiveSpeedHealth.Fair -> HealthFair
    LiveSpeedHealth.Poor -> HealthPoor
    LiveSpeedHealth.Unknown -> Color.White.copy(alpha = 0.85f)
}

/**
 * One-line translucent pill, two segments told apart by icon rather than text:
 * a health-tinted download arrow + live speed (bright), then a film icon + the bitrate the
 * video needs (dim). Numbers always carry the meaning; colour is only a hint.
 */
@Composable
internal fun PlayerLiveSpeedIndicator(
    speed: LiveNetworkSpeed,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(percent = 50))
            .padding(start = 8.dp, end = 10.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.ArrowDownward,
            contentDescription = stringResource(Res.string.player_live_speed_label),
            tint = speed.health.tint(),
            modifier = Modifier.size(12.dp),
        )
        Text(
            text = speed.speedText,
            color = Color.White,
            style = TextStyle(
                fontSize = 12.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
                textAlign = TextAlign.End,
            ),
            maxLines = 1,
            softWrap = false,
            // Fixed minimum width keeps the pill from jittering as digits change.
            modifier = Modifier.widthIn(min = 54.dp),
        )
        speed.bitrateText?.let { bitrate ->
            Box(
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .width(1.dp)
                    .height(12.dp)
                    .background(Color.White.copy(alpha = 0.25f)),
            )
            Icon(
                imageVector = Icons.Rounded.Movie,
                contentDescription = stringResource(Res.string.player_live_bitrate_label),
                tint = Color.White.copy(alpha = 0.6f),
                modifier = Modifier.size(12.dp),
            )
            Text(
                text = bitrate,
                color = Color.White.copy(alpha = 0.7f),
                style = TextStyle(
                    fontSize = 12.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "tnum",
                ),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

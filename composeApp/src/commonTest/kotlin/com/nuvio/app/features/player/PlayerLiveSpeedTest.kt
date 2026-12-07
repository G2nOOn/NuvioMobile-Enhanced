package com.nuvio.app.features.player

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PlayerLiveSpeedTest {
    // 8 Mbps video needs 1_000_000 bytes/s.
    private val videoBits = 8_000_000

    private fun health(
        speed: Long,
        bitrate: Int? = videoBits,
        aheadMs: Long = 0L,
        buffering: Boolean = false,
    ) = liveSpeedHealth(speed, bitrate, aheadMs, buffering)

    @Test
    fun `live speed indicator defaults on`() {
        assertTrue(PlayerSettingsUiState().showLiveNetworkSpeed)
    }

    @Test
    fun `speed is formatted per magnitude`() {
        assertEquals("0 B/s", formatNetworkSpeed(0L))
        assertEquals("512 KB/s", formatNetworkSpeed(512_000L))
        assertEquals("4.2 MB/s", formatNetworkSpeed(4_200_000L))
    }

    @Test
    fun `bitrate is formatted per magnitude`() {
        assertEquals("12.4 Mbps", formatLiveBitrate(12_400_000))
        assertEquals("850 kbps", formatLiveBitrate(850_000))
        assertEquals("500 bps", formatLiveBitrate(500))
    }

    @Test
    fun `health follows speed against required bitrate`() {
        assertEquals(LiveSpeedHealth.Good, health(speed = 1_600_000L))
        assertEquals(LiveSpeedHealth.Fair, health(speed = 1_100_000L))
        assertEquals(LiveSpeedHealth.Poor, health(speed = 400_000L))
    }

    @Test
    fun `unknown bitrate gives neutral health`() {
        assertEquals(LiveSpeedHealth.Unknown, health(speed = 5_000_000L, bitrate = null))
    }

    @Test
    fun `full buffer overrides a low speed`() {
        assertEquals(LiveSpeedHealth.Good, health(speed = 0L, aheadMs = 45_000L))
        assertEquals(LiveSpeedHealth.Fair, health(speed = 200_000L, aheadMs = 15_000L))
    }

    @Test
    fun `buffering is always poor`() {
        assertEquals(LiveSpeedHealth.Poor, health(speed = 9_000_000L, aheadMs = 60_000L, buffering = true))
    }
}

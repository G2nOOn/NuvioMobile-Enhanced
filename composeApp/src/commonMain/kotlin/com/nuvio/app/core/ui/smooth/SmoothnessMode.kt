package com.nuvio.app.core.ui.smooth

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.nuvio.app.features.downloads.DownloadNetworkGuard

/**
 * Fork: Smoothness mode. When active, the app skips its most expensive drawing
 * (live liquid-glass blur and refraction, the per-card Glass UI backdrop slice and
 * text shadows) so scrolling has more headroom. It can be switched on by hand, or
 * automatically while the device is in Low Power Mode, has Reduce Transparency on,
 * or is running hot.
 */
object SmoothnessMode {
    private const val UserEnabledKey = "fork_smoothness_mode_enabled"
    private const val AutomaticKey = "fork_smoothness_mode_automatic"
    private const val LoadAheadKey = "fork_home_load_ahead"
    private const val MobileEssentialsKey = "fork_mobile_data_essentials_only"
    private const val FastOpenKey = "fork_fast_open"
    private const val LoadingBackdropKey = "fork_loading_backdrop"
    private const val DebugLogsKey = "fork_debug_logs"

    var userEnabled: Boolean by mutableStateOf(SmoothnessPlatform.loadBoolean(UserEnabledKey) ?: false)
        private set

    var automatic: Boolean by mutableStateOf(SmoothnessPlatform.loadBoolean(AutomaticKey) ?: true)
        private set

    /** Home prepares the rows just below the screen (posters included) before you scroll. */
    var loadAhead: Boolean by mutableStateOf(SmoothnessPlatform.loadBoolean(LoadAheadKey) ?: true)
        private set

    /**
     * On mobile data, only do what's needed for what you're looking at now; skip the extras that
     * load things before you need them (Home rows ahead, title lookups ahead). Wi-Fi does everything.
     */
    var mobileEssentialsOnly: Boolean by mutableStateOf(SmoothnessPlatform.loadBoolean(MobileEssentialsKey) ?: true)
        private set

    /** Titles open without waiting for TMDB: IMDb ids are saved, and looked up ahead (an extra). */
    var fastOpen: Boolean by mutableStateOf(SmoothnessPlatform.loadBoolean(FastOpenKey) ?: true)
        private set

    /** While a title's details load, show its backdrop the way the page will show it. */
    var loadingBackdrop: Boolean by mutableStateOf(SmoothnessPlatform.loadBoolean(LoadingBackdropKey) ?: true)
        private set

    /** The fork's own timing lines in Debug Logs (OpenTiming, SettingsTiming). */
    var debugLogs: Boolean by mutableStateOf(SmoothnessPlatform.loadBoolean(DebugLogsKey) ?: true)
        private set

    /** True on Wi-Fi, or anywhere when "On mobile data, only essentials" is off. */
    val extrasAllowed: Boolean
        get() = !mobileEssentialsOnly || DownloadNetworkGuard.transportState.value

    /** Why the device currently asks for less work, or null when it doesn't. */
    var deviceReason: SmoothnessReason? by mutableStateOf(null)
        internal set

    val active: Boolean
        get() = userEnabled || (automatic && deviceReason != null)

    init {
        SmoothnessPlatform.startObserving { deviceReason = it }
    }

    fun updateUserEnabled(enabled: Boolean) {
        userEnabled = enabled
        SmoothnessPlatform.saveBoolean(UserEnabledKey, enabled)
    }

    fun updateLoadAhead(enabled: Boolean) {
        loadAhead = enabled
        SmoothnessPlatform.saveBoolean(LoadAheadKey, enabled)
    }

    fun updateMobileEssentialsOnly(enabled: Boolean) {
        mobileEssentialsOnly = enabled
        SmoothnessPlatform.saveBoolean(MobileEssentialsKey, enabled)
    }

    fun updateFastOpen(enabled: Boolean) {
        fastOpen = enabled
        SmoothnessPlatform.saveBoolean(FastOpenKey, enabled)
    }

    fun updateLoadingBackdrop(enabled: Boolean) {
        loadingBackdrop = enabled
        SmoothnessPlatform.saveBoolean(LoadingBackdropKey, enabled)
    }

    fun updateDebugLogs(enabled: Boolean) {
        debugLogs = enabled
        SmoothnessPlatform.saveBoolean(DebugLogsKey, enabled)
    }

    fun updateAutomatic(enabled: Boolean) {
        automatic = enabled
        SmoothnessPlatform.saveBoolean(AutomaticKey, enabled)
    }
}

enum class SmoothnessReason(val label: String) {
    LowPower("Low Power Mode is on"),
    ReduceTransparency("Reduce Transparency is on"),
    Hot("Your phone is warm"),
}

internal expect object SmoothnessPlatform {
    fun loadBoolean(key: String): Boolean?
    fun saveBoolean(key: String, value: Boolean)
    fun loadString(key: String): String?
    fun saveString(key: String, value: String)

    /** Calls [onChange] now and whenever the device state changes, on the main thread. */
    fun startObserving(onChange: (SmoothnessReason?) -> Unit)
}

package com.nuvio.app.features.downloads

import com.nuvio.app.core.logging.InAppLogger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import platform.Network.nw_interface_type_cellular
import platform.Network.nw_interface_type_wifi
import platform.Network.nw_interface_type_wired
import platform.Network.nw_path_get_status
import platform.Network.nw_path_is_constrained
import platform.Network.nw_path_is_expensive
import platform.Network.nw_path_monitor_create
import platform.Network.nw_path_monitor_set_queue
import platform.Network.nw_path_monitor_set_update_handler
import platform.Network.nw_path_monitor_start
import platform.Network.nw_path_status_satisfied
import platform.Network.nw_path_uses_interface_type
import platform.darwin.dispatch_get_main_queue

actual object DownloadNetworkGuard {
    // Not Wi-Fi until the monitor's first update, which arrives right after it starts.
    private val _transportState = MutableStateFlow(false)
    actual val transportState = _transportState.asStateFlow()
    private var lastNote: String? = null

    // Fork: a connection through Wi-Fi (or a cable) counts as Wi-Fi even when iOS flags it
    // "expensive" — iOS did that on a normal home NBN line, which paused seek-bar pictures as if on
    // mobile data. Low Data Mode on that network still counts as mobile data. Logs what iOS reports.
    private val monitor = nw_path_monitor_create().also { monitor ->
        nw_path_monitor_set_update_handler(monitor) { path ->
            val connected = nw_path_get_status(path) == nw_path_status_satisfied
            val wifi = nw_path_uses_interface_type(path, nw_interface_type_wifi)
            val wired = nw_path_uses_interface_type(path, nw_interface_type_wired)
            val cellular = nw_path_uses_interface_type(path, nw_interface_type_cellular)
            val expensive = nw_path_is_expensive(path)
            val lowData = nw_path_is_constrained(path)
            val onWifi = connected && !lowData && ((wifi || wired) || !expensive)
            _transportState.value = onWifi
            val note = "network: ${if (connected) "connected" else "not connected"}, " +
                "Wi-Fi ${yes(wifi)}, cable ${yes(wired)}, mobile ${yes(cellular)}, " +
                "iOS says expensive ${yes(expensive)}, Low Data Mode ${yes(lowData)} " +
                "-> counted as ${if (onWifi) "Wi-Fi (full speed)" else "mobile data"}"
            if (note != lastNote) {
                lastNote = note
                InAppLogger.info("Network", note)
            }
        }
        nw_path_monitor_set_queue(monitor, dispatch_get_main_queue())
        nw_path_monitor_start(monitor)
    }

    private fun yes(value: Boolean) = if (value) "yes" else "no"

    actual fun isOnWifi(): Boolean = _transportState.value
}

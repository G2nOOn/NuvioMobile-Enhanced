package com.nuvio.app.features.settings

import androidx.compose.foundation.lazy.LazyListScope
import com.nuvio.app.core.ui.smooth.SmoothnessMode

// Fork: Settings > Layout > Performance.
internal fun LazyListScope.smoothnessSettingsContent(isTablet: Boolean) {
    item {
        val reason = SmoothnessMode.deviceReason
        val autoNote = when {
            SmoothnessMode.userEnabled -> null
            SmoothnessMode.automatic && reason != null -> "On now: ${reason.label}."
            else -> null
        }
        SettingsSection(
            title = "PERFORMANCE",
            isTablet = isTablet,
        ) {
            SettingsGroup(isTablet = isTablet) {
                SettingsSwitchRow(
                    title = "Smoothness mode",
                    description = "Smoother scrolling. Swaps the live glass blur and text shadows for a " +
                        "lighter frosted look. Your glass settings are kept for when you turn it off.",
                    checked = SmoothnessMode.userEnabled,
                    isTablet = isTablet,
                    onCheckedChange = SmoothnessMode::updateUserEnabled,
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Turn on automatically",
                    description = listOfNotNull(
                        "When your iPhone is in Low Power Mode, has Reduce Transparency on, or gets warm.",
                        autoNote,
                    ).joinToString(" "),
                    checked = SmoothnessMode.automatic,
                    enabled = !SmoothnessMode.userEnabled,
                    isTablet = isTablet,
                    onCheckedChange = SmoothnessMode::updateAutomatic,
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Open titles faster",
                    description = "Remembers each title's IMDb number so it opens without waiting for TMDB, " +
                        "and looks up the titles on screen before you tap them.",
                    checked = SmoothnessMode.fastOpen,
                    isTablet = isTablet,
                    onCheckedChange = SmoothnessMode::updateFastOpen,
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Backdrop while loading",
                    description = "While a title's details load, shows its backdrop exactly where the page " +
                        "puts it, in the page's colours. Off: a plain screen with the spinner.",
                    checked = SmoothnessMode.loadingBackdrop,
                    isTablet = isTablet,
                    onCheckedChange = SmoothnessMode::updateLoadingBackdrop,
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Load Home ahead",
                    description = "Prepares the rows below the screen, posters included, before you scroll " +
                        "to them. Paused in Low Power Mode.",
                    checked = SmoothnessMode.loadAhead,
                    isTablet = isTablet,
                    onCheckedChange = SmoothnessMode::updateLoadAhead,
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "On mobile data, only essentials",
                    description = "On mobile data, only loads what you're looking at: Home rows and title " +
                        "lookups aren't prepared ahead. On Wi-Fi everything runs.",
                    checked = SmoothnessMode.mobileEssentialsOnly,
                    isTablet = isTablet,
                    onCheckedChange = SmoothnessMode::updateMobileEssentialsOnly,
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Timing logs",
                    description = "Writes timing lines to Debug Logs (OpenTiming, SettingsTiming) for " +
                        "checking fixes. Turn off when you're not testing.",
                    checked = SmoothnessMode.debugLogs,
                    isTablet = isTablet,
                    onCheckedChange = SmoothnessMode::updateDebugLogs,
                )
            }
        }
    }
}

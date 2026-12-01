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
                    title = "On mobile data, only essentials",
                    description = "On mobile data, only loads what you open. On Wi-Fi the app also prepares " +
                        "Home rows below the screen and the titles on screen (their backdrops and IDs), so " +
                        "they open instantly.",
                    checked = SmoothnessMode.mobileEssentialsOnly,
                    isTablet = isTablet,
                    onCheckedChange = SmoothnessMode::updateMobileEssentialsOnly,
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "Poster style details page",
                    description = "Titles open with their poster on blurred artwork, shown straight away from " +
                        "what the catalog already knows. Off: the full-width backdrop. Phones only.",
                    checked = SmoothnessMode.posterDetails,
                    isTablet = isTablet,
                    onCheckedChange = SmoothnessMode::updatePosterDetails,
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsSwitchRow(
                    title = "For You Home",
                    description = "Home is built from what you watch: Top 10, Because you watched, picks " +
                        "for you, your favourite genres and every streaming service. Off: your addon and " +
                        "collection rows.",
                    checked = com.nuvio.app.features.home.ForkHome.enabled,
                    isTablet = isTablet,
                    onCheckedChange = com.nuvio.app.features.home.ForkHome::updateEnabled,
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsNavigationRow(
                    title = "Customise Home",
                    description = "Rows and their order, shows that shape your picks, not interested, " +
                        "genres, languages, streaming services and their pages, how often it updates.",
                    isTablet = isTablet,
                    onClick = com.nuvio.app.features.home.ForkHome::openSettings,
                )
            }
        }
    }
}

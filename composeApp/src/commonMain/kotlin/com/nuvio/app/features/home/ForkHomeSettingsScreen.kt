package com.nuvio.app.features.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.nuvio.app.core.ui.Chip
import com.nuvio.app.core.ui.smooth.SmoothnessMode
import com.nuvio.app.features.settings.SettingsChipRow
import com.nuvio.app.features.settings.SettingsGroup
import com.nuvio.app.features.settings.SettingsGroupDivider
import com.nuvio.app.features.settings.SettingsNavigationRow
import com.nuvio.app.features.settings.SettingsSection
import com.nuvio.app.features.settings.SettingsSwitchRow
import com.nuvio.app.features.watchprogress.ContinueWatchingPreferencesRepository
import com.nuvio.app.features.watchprogress.ContinueWatchingSectionStyle
import com.nuvio.app.navigation.LocalUseNativeNavigation
import kotlin.time.Clock

/**
 * Fork: Settings > Enhanced. Everything this version adds, in one place: smoothness, the
 * "For You" Home, streaming services and their pages. Debug lines: tag "TmdbHome".
 */
@Composable
internal fun ForkHomeSettingsScreen(onBack: () -> Unit) {
    val prefs = ForkHomePrefsStore.prefs
    val useNativeNavigation = LocalUseNativeNavigation.current
    val cwPrefs by ContinueWatchingPreferencesRepository.uiState.collectAsStateWithLifecycle()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isTablet = maxWidth >= 600.dp
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item {
                Column(
                    modifier = Modifier
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(top = if (useNativeNavigation) 0.dp else 52.dp),
                ) {
                    if (!useNativeNavigation) {
                        Text(
                            "Enhanced",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            // ---------------------------------------------------------------- smoothness
            item {
                val reason = SmoothnessMode.deviceReason
                val autoNote = if (!SmoothnessMode.userEnabled && SmoothnessMode.automatic && reason != null) {
                    "On now: ${reason.label}."
                } else {
                    null
                }
                SettingsSection(title = "SPEED AND LOOK", isTablet = isTablet) {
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
                            description = "Titles open with their poster on blurred artwork, gliding in from the " +
                                "card you tapped. Off: the full-width backdrop. Phones only.",
                            checked = SmoothnessMode.posterDetails,
                            isTablet = isTablet,
                            onCheckedChange = SmoothnessMode::updatePosterDetails,
                        )
                    }
                }
            }

            // ---------------------------------------------------------------- basics
            item {
                SettingsSection(title = "FOR YOU HOME", isTablet = isTablet) {
                    SettingsGroup(isTablet = isTablet) {
                        SettingsSwitchRow(
                            title = "For You Home",
                            description = "Off: your addon and collection rows come back.",
                            checked = ForkHome.enabled,
                            isTablet = isTablet,
                            onCheckedChange = ForkHome::updateEnabled,
                        )
                        SettingsGroupDivider(isTablet = isTablet)
                        SettingsNavigationRow(
                            title = "Refresh now",
                            description = if (ForkHome.rebuilding) "Updating…" else updatedAgo(ForkHome.lastBuiltAtMs),
                            isTablet = isTablet,
                            onClick = { ForkHome.ensureFresh(ForkHome.recentSeeds, force = true) },
                        )
                        SettingsGroupDivider(isTablet = isTablet)
                        SettingsChipRow(
                            title = "Refresh every",
                            description = "Home updates from TMDB in the background this often. On mobile data " +
                                "with \"only essentials\" on, half as often. It also updates when you start " +
                                "watching something new.",
                            isTablet = isTablet,
                        ) {
                            listOf(30 to "30 min", 60 to "1 hour", 180 to "3 hours").forEach { (minutes, label) ->
                                Chip(
                                    label = label,
                                    selected = prefs.refreshMinutes == minutes,
                                    onClick = { ForkHome.updatePrefs { it.copy(refreshMinutes = minutes) } },
                                )
                            }
                        }
                        SettingsGroupDivider(isTablet = isTablet)
                        SettingsChipRow(
                            title = "Top 10 style",
                            description = "Ribbon: a red TOP ribbon on each poster. Numbers: big outlined numbers " +
                                "beside the posters (no titles). Badges: a small #1 on each poster.",
                            isTablet = isTablet,
                        ) {
                            listOf(
                                ForkTop10Style.Ribbon to "Ribbon",
                                ForkTop10Style.Numbers to "Numbers",
                                ForkTop10Style.Badges to "Badges",
                            ).forEach { (key, label) ->
                                Chip(
                                    label = label,
                                    selected = prefs.top10Style == key,
                                    onClick = { ForkHome.updatePrefs { it.copy(top10Style = key) } },
                                )
                            }
                        }
                        SettingsGroupDivider(isTablet = isTablet)
                        SettingsChipRow(
                            title = "Continue Watching cards",
                            description = "For You rows are always posters.",
                            isTablet = isTablet,
                        ) {
                            listOf(
                                ContinueWatchingSectionStyle.Poster to "Poster",
                                ContinueWatchingSectionStyle.Card to "Card",
                                ContinueWatchingSectionStyle.Wide to "Wide",
                            ).forEach { (style, label) ->
                                Chip(
                                    label = label,
                                    selected = cwPrefs.style == style,
                                    onClick = { ContinueWatchingPreferencesRepository.setStyle(style) },
                                )
                            }
                        }
                    }
                }
            }

            // ---------------------------------------------------------------- rows
            item {
                SettingsSection(title = "ROWS", isTablet = isTablet) {
                    SettingsGroup(isTablet = isTablet) {
                        SettingsSwitchRow(
                            title = "Order by your taste",
                            description = "Genre rows follow what you watch. Off: use the arrows to set your own order.",
                            checked = prefs.autoOrder,
                            isTablet = isTablet,
                            onCheckedChange = { auto ->
                                ForkHome.updatePrefs { it.copy(autoOrder = auto, order = it.effectiveSlotOrder()) }
                            },
                        )
                        val order = prefs.effectiveSlotOrder()
                        order.forEachIndexed { index, key ->
                            val slot = ForkHomeSlots.firstOrNull { it.key == key } ?: return@forEachIndexed
                            SettingsGroupDivider(isTablet = isTablet)
                            ReorderRow(
                                title = slot.label,
                                checked = key !in prefs.hiddenRows,
                                canMove = !prefs.autoOrder,
                                canUp = index > 0,
                                canDown = index < order.lastIndex,
                                onChecked = { on ->
                                    ForkHome.updatePrefs {
                                        it.copy(hiddenRows = if (on) it.hiddenRows - key else it.hiddenRows + key)
                                    }
                                },
                                onMove = { delta -> ForkHome.updatePrefs { it.copy(order = order.move(key, delta)) } },
                            )
                        }
                    }
                }
            }

            // ---------------------------------------------------------------- taste
            item {
                SettingsSection(title = "SHOWS THAT SHAPE YOUR HOME", isTablet = isTablet) {
                    SettingsGroup(isTablet = isTablet) {
                        val seeds = ForkHome.recentSeeds
                        if (seeds.isEmpty()) {
                            HintText("Watch something and it appears here.")
                        }
                        seeds.forEachIndexed { index, seed ->
                            if (index > 0) SettingsGroupDivider(isTablet = isTablet)
                            SettingsSwitchRow(
                                title = seed.name,
                                description = if (seed.id in prefs.seedsOff) {
                                    "Not used for recommendations"
                                } else {
                                    "Recommendations come from this"
                                },
                                checked = seed.id !in prefs.seedsOff,
                                isTablet = isTablet,
                                onCheckedChange = { on ->
                                    ForkHome.updatePrefs(rebuild = true) {
                                        it.copy(seedsOff = if (on) it.seedsOff - seed.id else it.seedsOff + seed.id)
                                    }
                                },
                            )
                        }
                    }
                }
            }

            item {
                SettingsSection(title = "NOT INTERESTED", isTablet = isTablet) {
                    SettingsGroup(isTablet = isTablet) {
                        HintText("Long-press any poster and choose Not interested. It disappears from Home and stops shaping your picks.")
                        prefs.blocked.entries.groupBy({ it.value }, { it.key }).forEach { (name, ids) ->
                            SettingsGroupDivider(isTablet = isTablet)
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = {
                                        ForkHome.updatePrefs(rebuild = ForkHome.recentSeeds.any { it.id in ids }) {
                                            it.copy(blocked = it.blocked - ids.toSet(), seedsOff = it.seedsOff - ids.toSet())
                                        }
                                    },
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Show again", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }

            item {
                SettingsSection(title = "WHAT TO SHOW", isTablet = isTablet) {
                    SettingsGroup(isTablet = isTablet) {
                        SettingsChipRow(
                            title = "Hide these genres",
                            description = "Hidden from every Home row and service page.",
                            isTablet = isTablet,
                        ) {
                            ForkGenreGroups.forEach { group ->
                                val on = group.key in prefs.blockedGenres
                                Chip(
                                    label = group.label,
                                    selected = on,
                                    onClick = {
                                        ForkHome.updatePrefs {
                                            it.copy(blockedGenres = if (on) it.blockedGenres - group.key else it.blockedGenres + group.key)
                                        }
                                    },
                                )
                            }
                        }
                        SettingsGroupDivider(isTablet = isTablet)
                        val languages = ForkHome.currentLanguages()
                        SettingsChipRow(
                            title = "Language rows",
                            description = "A row of hits for each language, on Home and on service pages. " +
                                "Starts with your second audio language.",
                            isTablet = isTablet,
                        ) {
                            ForkLanguages.forEach { language ->
                                val on = language.code in languages
                                Chip(
                                    label = language.name,
                                    selected = on,
                                    onClick = {
                                        val next = if (on) languages - language.code else languages + language.code
                                        ForkHome.updatePrefs(rebuild = true) { it.copy(languages = next) }
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // ---------------------------------------------------------------- services
            item {
                SettingsSection(title = "STREAMING SERVICES", isTablet = isTablet) {
                    SettingsGroup(isTablet = isTablet) {
                        HintText(
                            "Pick which services show on Home and their order. Country: each service " +
                                "shows what's on it in that country (Auto picks where it's biggest).",
                        )
                        val services = ForkHome.allServices.sortedBy { service ->
                            prefs.serviceOrder.indexOf(service.id).let { if (it < 0) 999 else it }
                        }
                        val ids = services.map { it.id }
                        services.forEachIndexed { index, service ->
                            SettingsGroupDivider(isTablet = isTablet)
                            ServiceRow(
                                service = service,
                                region = prefs.serviceRegions[service.id],
                                checked = service.id !in prefs.hiddenServices,
                                canUp = index > 0,
                                canDown = index < services.lastIndex,
                                onChecked = { on ->
                                    ForkHome.updatePrefs {
                                        it.copy(hiddenServices = if (on) it.hiddenServices - service.id else it.hiddenServices + service.id)
                                    }
                                },
                                onMove = { delta -> ForkHome.updatePrefs { it.copy(serviceOrder = ids.move(service.id, delta)) } },
                                onRegion = { region ->
                                    ForkHome.updatePrefs {
                                        it.copy(
                                            serviceRegions = if (region == null) it.serviceRegions - service.id
                                            else it.serviceRegions + (service.id to region),
                                        )
                                    }
                                },
                            )
                        }
                    }
                }
            }

            item {
                SettingsSection(title = "SERVICE PAGES", isTablet = isTablet) {
                    SettingsGroup(isTablet = isTablet) {
                        HintText("The rows on every streaming service page, in this order. Each row has See all, and the Filters button on the page finds anything.")
                        val order = prefs.effectiveServiceSectionOrder()
                        order.forEachIndexed { index, key ->
                            val section = ForkServiceSections.firstOrNull { it.key == key } ?: return@forEachIndexed
                            SettingsGroupDivider(isTablet = isTablet)
                            ReorderRow(
                                title = section.label.replace("{s}", "the service"),
                                checked = key !in prefs.servicePageHidden,
                                canMove = true,
                                canUp = index > 0,
                                canDown = index < order.lastIndex,
                                onChecked = { on ->
                                    ForkHome.updatePrefs {
                                        it.copy(servicePageHidden = if (on) it.servicePageHidden - key else it.servicePageHidden + key)
                                    }
                                },
                                onMove = { delta -> ForkHome.updatePrefs { it.copy(servicePageOrder = order.move(key, delta)) } },
                            )
                        }
                    }
                }
            }
        }
        if (!useNativeNavigation) ForkBackButton(onBack, Modifier.align(Alignment.TopStart))
    }
}

@Composable
private fun ReorderRow(
    title: String,
    checked: Boolean,
    canMove: Boolean,
    canUp: Boolean,
    canDown: Boolean,
    onChecked: (Boolean) -> Unit,
    onMove: (Int) -> Unit,
    subtitle: (@Composable () -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        leading?.invoke()
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            subtitle?.invoke()
        }
        if (canMove) {
            IconButton(onClick = { onMove(-1) }, enabled = canUp, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Move up")
            }
            IconButton(onClick = { onMove(1) }, enabled = canDown, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Move down")
            }
        }
        Switch(checked = checked, onCheckedChange = onChecked)
    }
}

@Composable
private fun ServiceRow(
    service: ForkHomeService,
    region: String?,
    checked: Boolean,
    canUp: Boolean,
    canDown: Boolean,
    onChecked: (Boolean) -> Unit,
    onMove: (Int) -> Unit,
    onRegion: (String?) -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    ReorderRow(
        title = service.name,
        checked = checked,
        canMove = true,
        canUp = canUp,
        canDown = canDown,
        onChecked = onChecked,
        onMove = onMove,
        leading = {
            if (service.logo != null) {
                AsyncImage(
                    model = service.logo,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)),
                )
            }
        },
        subtitle = {
            Box {
                Text(
                    text = "Country: " + (region?.let { code -> ForkRegions.firstOrNull { it.first == code }?.second ?: code }
                        ?: "Auto (${service.region})"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable { menu = true }.padding(vertical = 2.dp),
                )
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Auto (${service.region})") }, onClick = { menu = false; onRegion(null) })
                    ForkRegions.forEach { (code, name) ->
                        DropdownMenuItem(text = { Text(name) }, onClick = { menu = false; onRegion(code) })
                    }
                }
            }
        },
    )
}

@Composable
private fun HintText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
    )
}

private fun <T> List<T>.move(item: T, delta: Int): List<T> {
    val from = indexOf(item)
    if (from < 0) return this
    val to = (from + delta).coerceIn(0, lastIndex)
    if (to == from) return this
    return toMutableList().apply { add(to, removeAt(from)) }
}

private fun updatedAgo(builtAtMs: Long): String {
    if (builtAtMs <= 0L) return "Not updated yet"
    val minutes = (Clock.System.now().toEpochMilliseconds() - builtAtMs) / 60_000
    return when {
        minutes < 1 -> "Updated just now"
        minutes < 60 -> "Updated $minutes min ago"
        else -> "Updated ${minutes / 60} h ${minutes % 60} min ago"
    }
}

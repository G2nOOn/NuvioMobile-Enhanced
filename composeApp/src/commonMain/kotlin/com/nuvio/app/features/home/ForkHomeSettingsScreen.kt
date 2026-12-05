package com.nuvio.app.features.home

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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.nuvio.app.core.ui.Chip
import com.nuvio.app.core.ui.smooth.SmoothnessMode
import com.nuvio.app.features.settings.SettingsChipRow
import com.nuvio.app.features.settings.SettingsGroup
import com.nuvio.app.features.settings.SettingsGroupDivider
import com.nuvio.app.features.settings.SettingsSection
import com.nuvio.app.features.settings.SettingsSwitchRow
import com.nuvio.app.navigation.LocalUseNativeNavigation

/**
 * Fork: Settings > Enhanced. Only the essentials (trimmed 2 Dec): speed, For You Home and its
 * rows, what shapes the picks, not interested, streaming services and their country.
 * Debug lines: tag "TmdbHome".
 */
@Composable
internal fun ForkHomeSettingsScreen(onBack: () -> Unit) {
    val prefs = ForkHomePrefsStore.prefs
    val useNativeNavigation = LocalUseNativeNavigation.current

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

            // ---------------------------------------------------------------- speed
            item {
                val reason = SmoothnessMode.deviceReason
                val autoNote = if (!SmoothnessMode.userEnabled && SmoothnessMode.automatic && reason != null) {
                    " On now: ${reason.label}."
                } else {
                    ""
                }
                SettingsSection(title = "SPEED", isTablet = isTablet) {
                    SettingsGroup(isTablet = isTablet) {
                        SettingsSwitchRow(
                            title = "Smoothness mode",
                            description = "Smoother scrolling: a lighter frosted look instead of the live glass blur. " +
                                "Also turns on by itself in Low Power Mode or when the phone gets warm.$autoNote",
                            checked = SmoothnessMode.userEnabled,
                            isTablet = isTablet,
                            onCheckedChange = SmoothnessMode::updateUserEnabled,
                        )
                        SettingsGroupDivider(isTablet = isTablet)
                        SettingsSwitchRow(
                            title = "On mobile data, only essentials",
                            description = "On mobile data, only loads what you open. On Wi-Fi it also gets the " +
                                "titles on screen ready, so they open instantly.",
                            checked = SmoothnessMode.mobileEssentialsOnly,
                            isTablet = isTablet,
                            onCheckedChange = SmoothnessMode::updateMobileEssentialsOnly,
                        )
                    }
                }
            }

            // ---------------------------------------------------------------- home
            item {
                SettingsSection(title = "HOME", isTablet = isTablet) {
                    SettingsGroup(isTablet = isTablet) {
                        SettingsSwitchRow(
                            title = "For You Home",
                            description = "Rows picked from what you watch, plus your streaming services. " +
                                "Off: your addon rows come back.",
                            checked = ForkHome.enabled,
                            isTablet = isTablet,
                            onCheckedChange = ForkHome::updateEnabled,
                        )
                        SettingsGroupDivider(isTablet = isTablet)
                        val languages = ForkHome.currentLanguages()
                        SettingsChipRow(
                            title = "Language rows",
                            description = "A row of hits for each language you pick.",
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

            // ---------------------------------------------------------------- posters
            item {
                // Uses the app's own "Custom poster source" (Settings > Poster Card Style), so the
                // choice applies everywhere: For You Home, service pages, Discover and Luqman's screens.
                val pattern by com.nuvio.app.core.poster.CustomPosterUrlRepository.pattern.collectAsState()
                val source = ForkPosterSources.of(pattern)
                val yours = remember(pattern) { ForkPosterSources.savedYours() }
                var link by remember { mutableStateOf("") }
                var message by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
                SettingsSection(title = "POSTERS", isTablet = isTablet) {
                    SettingsGroup(isTablet = isTablet) {
                        SettingsChipRow(
                            title = "Poster style",
                            description = "TMDB: the normal posters. BetterPosters: cleaner, nicer posters " +
                                "(btttr.cc). If one can't load, the normal poster shows instead.",
                            isTablet = isTablet,
                        ) {
                            Chip(label = "TMDB", selected = source == ForkPosterSource.Tmdb, onClick = { ForkPosterSources.pick(ForkPosterSource.Tmdb) })
                            Chip(label = "BetterPosters", selected = source == ForkPosterSource.BetterPosters, onClick = { ForkPosterSources.pick(ForkPosterSource.BetterPosters) })
                            // Only when your pasted look differs from plain BetterPosters (with every
                            // option off at btttr.cc it's the same link, so the chip would do nothing).
                            if ((yours != null && yours != ForkPosterSources.BetterPostersPattern) || source == ForkPosterSource.BetterPostersYours) {
                                Chip(
                                    label = "My BetterPosters",
                                    selected = source == ForkPosterSource.BetterPostersYours,
                                    onClick = { ForkPosterSources.pick(ForkPosterSource.BetterPostersYours) },
                                )
                            }
                            if (source == ForkPosterSource.Custom) Chip(label = "Your own link", selected = true, onClick = {})
                        }
                        SettingsChipRow(
                            title = "Title page picture",
                            description = "The big picture at the top when you open a title, with BetterPosters on. " +
                                "BetterPosters: the same poster, full size, its title stays. TMDB: TMDB's own " +
                                "poster at its biggest size, then the logo. Try both and keep the sharper one.",
                            isTablet = isTablet,
                        ) {
                            Chip(label = "BetterPosters", selected = !ForkTitlePicture.useTmdb, onClick = { ForkTitlePicture.update(false) })
                            Chip(label = "TMDB", selected = ForkTitlePicture.useTmdb, onClick = { ForkTitlePicture.update(true) })
                        }
                        if (source == ForkPosterSource.BetterPostersYours) {
                            HintText("Your style: " + ForkBetterPostersLink.describe(ForkBetterPostersLink.styleOf(pattern)))
                        }
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                "Your own BetterPosters look",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                "Pick what you like at btttr.cc/configure, tap Copy Manifest URL, and paste it here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            androidx.compose.material3.OutlinedTextField(
                                value = link,
                                onValueChange = { link = it; message = null },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = { Text("https://btttr.cc/…/manifest.json", style = MaterialTheme.typography.bodySmall) },
                                textStyle = MaterialTheme.typography.bodySmall,
                                singleLine = true,
                            )
                            androidx.compose.material3.Button(
                                onClick = {
                                    message = ForkPosterSources.useLink(link)
                                    if (message?.first == true) link = ""
                                },
                                enabled = link.isNotBlank(),
                            ) { Text("Use this look") }
                            message?.let { (ok, text) ->
                                Text(
                                    if (ok) "✓ $text" else text,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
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
                            description = "Off: use the arrows to set your own order.",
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
                SettingsSection(title = "SHOWS THAT SHAPE YOUR PICKS", isTablet = isTablet) {
                    SettingsGroup(isTablet = isTablet) {
                        val seeds = ForkHome.recentSeeds
                        if (seeds.isEmpty()) HintText("Watch something and it appears here.")
                        seeds.forEachIndexed { index, seed ->
                            if (index > 0) SettingsGroupDivider(isTablet = isTablet)
                            SettingsSwitchRow(
                                title = seed.name,
                                description = if (seed.id in prefs.seedsOff) "Not used for picks" else null,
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
                        val blocked = prefs.blocked.entries.groupBy({ it.value }, { it.key })
                        if (blocked.isEmpty()) {
                            HintText("Long-press any poster and choose Not interested to hide it from Home.")
                        }
                        blocked.entries.forEachIndexed { index, (name, ids) ->
                            if (index > 0) SettingsGroupDivider(isTablet = isTablet)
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

            // ---------------------------------------------------------------- services
            item {
                SettingsSection(title = "STREAMING SERVICES", isTablet = isTablet) {
                    SettingsGroup(isTablet = isTablet) {
                        SettingsChipRow(
                            title = "Country",
                            description = "Which country's catalogue the service pages show. Global: each service's " +
                                "main country, using the USA or India when it's nearly as big there.",
                            isTablet = isTablet,
                        ) {
                            Chip(
                                label = "Global",
                                selected = prefs.serviceRegion == null || ForkServiceCountries.none { it.first == prefs.serviceRegion },
                                onClick = { ForkHome.updatePrefs { it.copy(serviceRegion = null) } },
                            )
                            ForkServiceCountries.forEach { (code, name) ->
                                Chip(
                                    label = name,
                                    selected = prefs.serviceRegion == code,
                                    onClick = { ForkHome.updatePrefs { it.copy(serviceRegion = code) } },
                                )
                            }
                        }
                        val services = ForkHome.allServices.sortedBy { service ->
                            prefs.serviceOrder.indexOf(service.id).let { if (it < 0) 999 else it }
                        }
                        val ids = services.map { it.id }
                        services.forEachIndexed { index, service ->
                            SettingsGroupDivider(isTablet = isTablet)
                            ReorderRow(
                                title = service.name,
                                checked = service.id !in prefs.hiddenServices,
                                canMove = true,
                                canUp = index > 0,
                                canDown = index < services.lastIndex,
                                onChecked = { on ->
                                    ForkHome.updatePrefs {
                                        it.copy(hiddenServices = if (on) it.hiddenServices - service.id else it.hiddenServices + service.id)
                                    }
                                },
                                onMove = { delta -> ForkHome.updatePrefs { it.copy(serviceOrder = ids.move(service.id, delta)) } },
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

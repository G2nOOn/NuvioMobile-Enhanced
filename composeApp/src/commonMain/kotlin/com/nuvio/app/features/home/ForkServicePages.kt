package com.nuvio.app.features.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.nuvio.app.core.ui.Chip
import com.nuvio.app.core.ui.NuvioLoadingIndicator
import com.nuvio.app.core.ui.rememberPosterCardStyleUiState
import com.nuvio.app.features.watched.WatchedRepository
import com.nuvio.app.navigation.EntityBrowseRoute
import com.nuvio.app.navigation.LocalUseNativeNavigation
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

/**
 * Fork: draws the fork's own pages that ride on the TMDB browse route (see ForkPages).
 * Returns false for normal company/network pages.
 */
@Composable
internal fun ForkPageContent(
    route: EntityBrowseRoute,
    onBack: () -> Unit,
    onOpenMeta: (MetaPreview) -> Unit,
): Boolean {
    when (route.entityKind) {
        ForkPages.Service -> ForkServiceScreen(
            providerId = route.entityId,
            name = route.entityName,
            region = route.sourceType,
            onBack = onBack,
            onOpenMeta = onOpenMeta,
        )
        ForkPages.ServiceGrid -> {
            val query = remember(route.sourceType) { ForkHome.decodeQuery(route.sourceType) }
            if (query == null) {
                LaunchedEffect(Unit) { onBack() }
            } else {
                ForkServiceGridScreen(title = route.entityName, initial = query, onBack = onBack, onOpenMeta = onOpenMeta)
            }
        }
        ForkPages.Settings -> ForkHomeSettingsScreen(onBack = onBack)
        else -> return false
    }
    return true
}

// ------------------------------------------------------------------------ service page

private data class ServiceRowSpec(val key: String, val title: String, val query: ForkServiceQuery)

/**
 * A streaming service's page: Trending, its originals, New, Top rated, Hidden gems, your
 * languages and a row per genre, for series, movies or both. Rows load as you scroll to them.
 * "See all" opens a grid with filters. Which rows show, and their order: Customise Home.
 */
@Composable
internal fun ForkServiceScreen(
    providerId: Int,
    name: String,
    region: String,
    onBack: () -> Unit,
    onOpenMeta: (MetaPreview) -> Unit,
) {
    var type by rememberSaveable(providerId) { mutableStateOf("all") }
    val prefs = ForkHomePrefsStore.prefs
    val useNativeNavigation = LocalUseNativeNavigation.current
    val logo = remember(providerId) { ForkHome.allServices.firstOrNull { it.id == providerId }?.logo }
    val watchedUiState by remember {
        WatchedRepository.ensureLoaded()
        WatchedRepository.uiState
    }.collectAsStateWithLifecycle()
    val fullyWatchedSeriesKeys by WatchedRepository.fullyWatchedSeriesKeys.collectAsStateWithLifecycle()

    val specs = remember(providerId, region, type, prefs) {
        val base = ForkServiceQuery(providerId = providerId, region = region, type = type)
        prefs.effectiveServiceSectionOrder()
            .filter { it !in prefs.servicePageHidden }
            .flatMap { key ->
                val label = ForkServiceSections.firstOrNull { it.key == key }?.label?.replace("{s}", name) ?: key
                when {
                    key == "trending" -> listOf(ServiceRowSpec(key, label, base))
                    key == "originals" ->
                        if (ForkServiceNetworks.containsKey(providerId) && type != "movie") {
                            listOf(ServiceRowSpec(key, label, base.copy(type = "series", originals = true)))
                        } else {
                            emptyList()
                        }
                    key == "new" -> listOf(ServiceRowSpec(key, label, base.copy(sort = "newest")))
                    key == "top" -> listOf(ServiceRowSpec(key, label, base.copy(sort = "top")))
                    key == "gems" -> listOf(ServiceRowSpec(key, label, base.copy(gems = true)))
                    key == "languages" -> ForkHome.currentLanguages().map { code ->
                        ServiceRowSpec("lang_$code", "${forkLanguageName(code)} on $name", base.copy(language = code))
                    }
                    key.startsWith("g_") -> {
                        val genre = ForkServiceGenres.firstOrNull { "g_${it.key}" == key }
                        val available = genre != null && when (type) {
                            "series" -> genre.series != null
                            "movie" -> genre.movie != null
                            else -> true
                        }
                        if (available) listOf(ServiceRowSpec(key, label, base.copy(genre = genre!!.key))) else emptyList()
                    }
                    else -> emptyList()
                }
            }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 40.dp),
        ) {
            item(key = "header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(top = if (useNativeNavigation) 8.dp else 52.dp, bottom = 8.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (logo != null) {
                            AsyncImage(
                                model = logo,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)),
                            )
                        }
                        Text(
                            text = name,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = ForkHome::openSettings) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = "Customise",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.padding(start = 16.dp, top = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf("all" to "All", "series" to "Series", "movie" to "Movies").forEach { (value, label) ->
                            Chip(label = label, selected = type == value, onClick = { type = value })
                        }
                    }
                }
            }
            items(specs, key = { it.key }) { spec ->
                ForkServiceRow(
                    spec = spec,
                    watchedKeys = watchedUiState.watchedKeys,
                    fullyWatchedSeriesKeys = fullyWatchedSeriesKeys,
                    onOpenMeta = onOpenMeta,
                )
            }
        }
        if (!useNativeNavigation) ForkBackButton(onBack, Modifier.align(Alignment.TopStart))
    }
}

@Composable
private fun ForkServiceRow(
    spec: ServiceRowSpec,
    watchedKeys: Set<String>,
    fullyWatchedSeriesKeys: Set<String>,
    onOpenMeta: (MetaPreview) -> Unit,
) {
    var items by remember(spec.query) { mutableStateOf<List<MetaPreview>?>(null) }
    LaunchedEffect(spec.query) {
        items = ForkHome.discover(spec.query).first
    }
    val loaded = items
    when {
        loaded == null -> {
            val style = rememberPosterCardStyleUiState()
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(spec.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height((style.heightDp + 24).dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.04f)),
                )
            }
        }
        loaded.isEmpty() -> Unit
        else -> ForkPosterRow(
            title = spec.title,
            items = loaded,
            sectionPadding = 16.dp,
            watchedKeys = watchedKeys,
            fullyWatchedSeriesKeys = fullyWatchedSeriesKeys,
            onPosterClick = onOpenMeta,
            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
            onViewAllClick = { ForkHome.openServiceGrid(spec.title, spec.query) },
        )
    }
}

// ------------------------------------------------------------------------ "See all" grid

private data class FilterOption<T>(val label: String, val value: T)

/** Every title for one row, page after page, with filters you can change. */
@Composable
internal fun ForkServiceGridScreen(
    title: String,
    initial: ForkServiceQuery,
    onBack: () -> Unit,
    onOpenMeta: (MetaPreview) -> Unit,
) {
    var query by remember { mutableStateOf(initial) }
    var hideWatched by rememberSaveable { mutableStateOf(false) }
    val items = remember(query) { mutableStateListOf<MetaPreview>() }
    var page by remember(query) { mutableIntStateOf(0) }
    var hasMore by remember(query) { mutableStateOf(true) }
    var loading by remember(query) { mutableStateOf(false) }
    val gridState = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    val useNativeNavigation = LocalUseNativeNavigation.current
    val watchedUiState by remember {
        WatchedRepository.ensureLoaded()
        WatchedRepository.uiState
    }.collectAsStateWithLifecycle()
    val fullyWatchedSeriesKeys by WatchedRepository.fullyWatchedSeriesKeys.collectAsStateWithLifecycle()
    val currentYear = remember { Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).year }

    fun loadNext() {
        if (loading || !hasMore) return
        loading = true
        val requested = query
        scope.launch {
            val (list, more) = ForkHome.discover(requested, page + 1)
            if (requested != query) return@launch
            page += 1
            val known = items.map { it.stableKey() }.toHashSet()
            items.addAll(list.filter { known.add(it.stableKey()) })
            hasMore = more && list.isNotEmpty()
            loading = false
        }
    }

    LaunchedEffect(query) {
        loadNext()
        snapshotFlow { gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .collect { last -> if (last >= items.size - 9) loadNext() }
    }

    val shown = if (hideWatched) {
        items.filter { !forkIsWatched(it, watchedUiState.watchedKeys, fullyWatchedSeriesKeys) }
    } else {
        items
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            state = gridState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "filters") {
                Column(
                    modifier = Modifier
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(top = if (useNativeNavigation) 4.dp else 52.dp),
                ) {
                    if (!useNativeNavigation) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                        )
                    }
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 8.dp),
                    ) {
                        item {
                            FilterMenu(
                                label = "Type",
                                selected = query.type,
                                options = listOf(
                                    FilterOption("Series and movies", "all"),
                                    FilterOption("Series", "series"),
                                    FilterOption("Movies", "movie"),
                                ),
                                onSelect = { query = query.copy(type = it) },
                            )
                        }
                        item {
                            FilterMenu(
                                label = "Sort",
                                selected = if (query.gems) "gems" else query.sort,
                                options = listOf(
                                    FilterOption("Popular", "popular"),
                                    FilterOption("Newest", "newest"),
                                    FilterOption("Top rated", "top"),
                                    FilterOption("Hidden gems", "gems"),
                                ),
                                onSelect = { value ->
                                    query = if (value == "gems") {
                                        query.copy(gems = true)
                                    } else {
                                        query.copy(sort = value, gems = false)
                                    }
                                },
                            )
                        }
                        item {
                            FilterMenu(
                                label = "Genre",
                                selected = query.genre,
                                options = listOf<FilterOption<String?>>(FilterOption("Any genre", null)) +
                                    ForkServiceGenres.map { FilterOption<String?>(it.label, it.key) },
                                onSelect = { query = query.copy(genre = it) },
                            )
                        }
                        item {
                            val years = listOf<FilterOption<Pair<Int?, Int?>>>(
                                FilterOption("Any year", null to null),
                                FilterOption("This year", currentYear to currentYear),
                                FilterOption("Last 3 years", currentYear - 2 to currentYear),
                                FilterOption("2010s", 2010 to 2019),
                                FilterOption("2000s", 2000 to 2009),
                                FilterOption("1990s", 1990 to 1999),
                                FilterOption("Before 1990", null to 1989),
                            )
                            FilterMenu(
                                label = "Year",
                                selected = query.yearFrom to query.yearTo,
                                options = years,
                                onSelect = { (from, to) -> query = query.copy(yearFrom = from, yearTo = to) },
                            )
                        }
                        item {
                            FilterMenu(
                                label = "Rating",
                                selected = query.minRating,
                                options = listOf<FilterOption<Int?>>(
                                    FilterOption("Any rating", null),
                                    FilterOption("6+", 6),
                                    FilterOption("7+", 7),
                                    FilterOption("8+", 8),
                                ),
                                onSelect = { query = query.copy(minRating = it) },
                            )
                        }
                        item {
                            FilterMenu(
                                label = "Language",
                                selected = query.language,
                                options = listOf<FilterOption<String?>>(FilterOption("Any language", null), FilterOption("English", "en")) +
                                    ForkLanguages.map { FilterOption<String?>(it.name, it.code) },
                                onSelect = { query = query.copy(language = it) },
                            )
                        }
                        if (ForkServiceNetworks.containsKey(query.providerId)) {
                            item {
                                Chip(
                                    label = "Originals only",
                                    selected = query.originals,
                                    onClick = { query = query.copy(originals = !query.originals) },
                                )
                            }
                        }
                        item {
                            Chip(label = "Hide watched", selected = hideWatched, onClick = { hideWatched = !hideWatched })
                        }
                    }
                }
            }
            items(shown, key = { it.stableKey() }) { item ->
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                    ForkPosterCard(
                        item = item,
                        isWatched = forkIsWatched(item, watchedUiState.watchedKeys, fullyWatchedSeriesKeys),
                        onClick = { onOpenMeta(item) },
                    )
                }
            }
            if (loading || (items.isEmpty() && hasMore)) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "loading") {
                    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        NuvioLoadingIndicator()
                    }
                }
            } else if (shown.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "empty") {
                    Text(
                        text = "Nothing matches these filters.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(24.dp),
                    )
                }
            }
        }
        if (!useNativeNavigation) ForkBackButton(onBack, Modifier.align(Alignment.TopStart))
    }
}

@Composable
private fun <T> FilterMenu(
    label: String,
    selected: T,
    options: List<FilterOption<T>>,
    onSelect: (T) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val current = options.firstOrNull { it.value == selected }
    val isDefault = current == null || current == options.first()
    Box {
        Chip(
            label = if (isDefault) label else current!!.label,
            selected = !isDefault,
            onClick = { open = true },
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(if (option.value == selected) "✓  ${option.label}" else option.label) },
                    onClick = {
                        open = false
                        if (option.value != selected) onSelect(option.value)
                    },
                )
            }
        }
    }
}

@Composable
internal fun ForkBackButton(onBack: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(
        onClick = onBack,
        modifier = modifier
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(start = 4.dp, top = 4.dp),
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Back",
            tint = MaterialTheme.colorScheme.onSurface,
        )
    }
}

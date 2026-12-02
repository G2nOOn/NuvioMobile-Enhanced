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
 * "See all" opens a grid with filters. Which rows show, and their order: Settings > Enhanced.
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
    var showFilters by remember { mutableStateOf(false) }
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
                                contentDescription = name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)),
                            )
                        }
                        // The top bar already says the name on iPhone.
                        Text(
                            text = if (useNativeNavigation) "" else name,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        FiltersButton(count = 0) { showFilters = true }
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
    if (showFilters) {
        ForkFilterSheet(
            initial = ForkServiceQuery(providerId = providerId, region = region, type = type),
            onApply = { query ->
                showFilters = false
                ForkHome.openServiceGrid("$name: results", query)
            },
            onDismiss = { showFilters = false },
        )
    }
}

/** The "Filters" pill, with how many filters are on. */
@Composable
internal fun FiltersButton(count: Int, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White.copy(alpha = if (count > 0) 0.16f else 0.07f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(Icons.Rounded.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp))
        Text(
            if (count > 0) "Filters · $count" else "Filters",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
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
    var showFilters by remember { mutableStateOf(false) }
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
                    Row(
                        modifier = Modifier.padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FiltersButton(count = query.activeFilters) { showFilters = true }
                        Chip(label = "Hide watched", selected = hideWatched, onClick = { hideWatched = !hideWatched })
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
    if (showFilters) {
        ForkFilterSheet(
            initial = query,
            onApply = { next ->
                showFilters = false
                query = next
            },
            onDismiss = { showFilters = false },
        )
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

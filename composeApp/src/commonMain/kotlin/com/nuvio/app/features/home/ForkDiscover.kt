package com.nuvio.app.features.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.app.features.details.DetailsIdWarmupEffect
import com.nuvio.app.features.home.components.PosterGridRow
import com.nuvio.app.features.home.components.PosterGridSkeletonRow
import com.nuvio.app.core.ui.smooth.SmoothnessPlatform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

/*
 * Fork: the Search tab's Discover, a port of VyseTV's Discover page
 * (lib/screens/discover/discover_page.dart, by the VyseTV developers (vysetv.cc), GPL-3.0), in Nuvio's greys: all of
 * TMDB in an endless poster grid, Vyse's sort bar and Filters, removable pills for what's set, and
 * results that change as you pick (the grid dims, a thin line runs, new posters fade up). A
 * "TMDB / Your addons" switch keeps Nuvio's own addon Discover one tap away.
 */

// ------------------------------------------------------------------------ lists

/** A Discover theme (a TMDB keyword) or studio (a company), found on TMDB by [search]. */
internal data class ForkDiscoverTheme(val key: String, val label: String, val search: String, val studio: Boolean = false)

internal val ForkDiscoverThemes = listOf(
    ForkDiscoverTheme("true_story", "Based on a true story", "based on true story"),
    ForkDiscoverTheme("book", "Based on a book", "based on novel or book"),
    ForkDiscoverTheme("comic", "Based on a comic", "based on comic"),
    ForkDiscoverTheme("superhero", "Superhero", "superhero"),
    ForkDiscoverTheme("time_travel", "Time travel", "time travel"),
    ForkDiscoverTheme("time_loop", "Time loop", "time loop"),
    ForkDiscoverTheme("heist", "Heist", "heist"),
    ForkDiscoverTheme("serial_killer", "Serial killer", "serial killer"),
    ForkDiscoverTheme("twist", "Twist ending", "twist ending"),
    ForkDiscoverTheme("revenge", "Revenge", "revenge"),
    ForkDiscoverTheme("survival", "Survival", "survival"),
    ForkDiscoverTheme("dystopia", "Dystopia", "dystopia"),
    ForkDiscoverTheme("post_apocalyptic", "Post-apocalyptic", "post-apocalyptic future"),
    ForkDiscoverTheme("zombie", "Zombies", "zombie"),
    ForkDiscoverTheme("space", "Space", "outer space"),
    ForkDiscoverTheme("ai", "Artificial intelligence", "artificial intelligence (a.i.)"),
    ForkDiscoverTheme("coming_of_age", "Coming of age", "coming of age"),
    ForkDiscoverTheme("high_school", "High school", "high school"),
    ForkDiscoverTheme("sports", "Sports", "sports"),
    ForkDiscoverTheme("martial_arts", "Martial arts", "martial arts"),
    ForkDiscoverTheme("gangster", "Gangster", "gangster"),
    ForkDiscoverTheme("courtroom", "Courtroom", "courtroom"),
    ForkDiscoverTheme("biography", "Biography", "biography"),
    ForkDiscoverTheme("small_town", "Small town", "small town"),
    ForkDiscoverTheme("road_trip", "Road trip", "road trip"),
    ForkDiscoverTheme("sequel", "Sequel", "sequel"),
    ForkDiscoverTheme("remake", "Remake", "remake"),
    ForkDiscoverTheme("marvel", "Marvel Studios", "Marvel Studios", studio = true),
    ForkDiscoverTheme("dc", "DC", "DC Studios", studio = true),
    ForkDiscoverTheme("pixar", "Pixar", "Pixar", studio = true),
    ForkDiscoverTheme("disney", "Walt Disney Pictures", "Walt Disney Pictures", studio = true),
    ForkDiscoverTheme("ghibli", "Studio Ghibli", "Studio Ghibli", studio = true),
    ForkDiscoverTheme("a24", "A24", "A24", studio = true),
    ForkDiscoverTheme("blumhouse", "Blumhouse", "Blumhouse Productions", studio = true),
    ForkDiscoverTheme("lucasfilm", "Lucasfilm", "Lucasfilm Ltd.", studio = true),
    ForkDiscoverTheme("warner", "Warner Bros.", "Warner Bros. Pictures", studio = true),
    ForkDiscoverTheme("universal", "Universal", "Universal Pictures", studio = true),
    ForkDiscoverTheme("legendary", "Legendary", "Legendary Pictures", studio = true),
    ForkDiscoverTheme("hbo", "HBO", "HBO", studio = true),
    ForkDiscoverTheme("sun_pictures", "Sun Pictures", "Sun Pictures", studio = true),
    ForkDiscoverTheme("lyca", "Lyca Productions", "Lyca Productions", studio = true),
    ForkDiscoverTheme("hombale", "Hombale Films", "Hombale Films", studio = true),
    ForkDiscoverTheme("red_chillies", "Red Chillies", "Red Chillies Entertainment", studio = true),
    ForkDiscoverTheme("yrf", "Yash Raj Films", "Yash Raj Films", studio = true),
)

internal val ForkRuntimes = listOf<Triple<String, Int?, Int?>>(
    Triple("Under 30 min", null, 30),
    Triple("30 – 60 min", 30, 60),
    Triple("Under 90 min", null, 90),
    Triple("90 min – 2 h", 90, 120),
    Triple("2 – 2½ h", 120, 150),
    Triple("Over 2½ h", 150, null),
)

internal val ForkCountries = listOf(
    "US" to "USA", "IN" to "India", "GB" to "UK", "KR" to "Korea", "JP" to "Japan", "CA" to "Canada",
    "AU" to "Australia", "FR" to "France", "ES" to "Spain", "DE" to "Germany", "IT" to "Italy",
    "CN" to "China", "HK" to "Hong Kong", "TW" to "Taiwan", "TH" to "Thailand", "TR" to "Turkey",
    "MX" to "Mexico", "BR" to "Brazil", "SE" to "Sweden", "DK" to "Denmark", "NO" to "Norway",
    "IE" to "Ireland", "NZ" to "New Zealand",
)

internal val ForkCertifications = listOf("G", "PG", "PG-13", "R", "NC-17", "NR")

internal val ForkReleaseTypes = listOf(
    3 to "In cinemas", 2 to "Limited cinemas", 4 to "Digital", 5 to "DVD / Blu-ray", 6 to "On TV", 1 to "Premiere",
)

internal val ForkTvStatuses = listOf(
    0 to "Still running", 3 to "Ended", 4 to "Cancelled", 2 to "In production", 1 to "Planned", 5 to "Pilot",
)

internal val ForkTvTypes = listOf(
    4 to "Scripted", 2 to "Miniseries", 0 to "Documentary", 3 to "Reality", 5 to "Talk show", 1 to "News", 6 to "Video",
)

/** TMDB ids for the themes and studios, looked up by name once and saved. */
internal object ForkDiscoverThemeIds {
    private const val Key = "fork_discover_theme_ids_v1"
    private val ids: MutableMap<String, Int> = runCatching {
        SmoothnessPlatform.loadString(Key).orEmpty().split(';').mapNotNull { part ->
            val (k, v) = part.split('=').takeIf { it.size == 2 } ?: return@mapNotNull null
            v.toIntOrNull()?.let { k to it }
        }.toMap().toMutableMap()
    }.getOrDefault(mutableMapOf())

    fun idOf(theme: ForkDiscoverTheme): Int? = ids[theme.key]

    /** Looks up the picked themes TMDB hasn't told us about yet. */
    suspend fun ensure(keys: List<String>) {
        val missing = keys.mapNotNull { key -> ForkDiscoverThemes.firstOrNull { it.key == key } }.filter { it.key !in ids }
        if (missing.isEmpty()) return
        var changed = false
        missing.forEach { theme ->
            ForkHome.lookUpTheme(theme)?.let {
                ids[theme.key] = it
                changed = true
            }
        }
        if (changed) runCatching { SmoothnessPlatform.saveString(Key, ids.entries.joinToString(";") { "${it.key}=${it.value}" }) }
    }
}

// ------------------------------------------------------------------------ state

internal data class ForkDiscoverUi(
    val query: ForkServiceQuery,
    val items: List<MetaPreview> = emptyList(),
    val total: Int? = null,
    /** Nothing on show yet. */
    val initialLoading: Boolean = true,
    /** New filters: the old results stay (dimmed) until the new ones come. */
    val reloading: Boolean = false,
    val loadingMore: Boolean = false,
    val hasMore: Boolean = true,
    val error: Boolean = false,
    /** Goes up with every new result set, so its posters fade in fresh. */
    val generation: Int = 0,
)

/** Vyse's DiscoverController: the query, the results, and paging. */
internal object ForkDiscover {
    private const val QueryKey = "fork_discover_query_v1"
    private const val SourceKey = "fork_discover_source_v1"
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null
    private var page = 0
    private var started = false

    val defaultQuery = ForkServiceQuery(providerId = 0, region = "US", providers = emptyList())

    private val saved: ForkServiceQuery = runCatching {
        SmoothnessPlatform.loadString(QueryKey)?.let { json.decodeFromString(ForkServiceQuery.serializer(), it) }
    }.getOrNull()?.copy(providers = emptyList(), originals = false, genre = null) ?: defaultQuery

    private val _state = MutableStateFlow(ForkDiscoverUi(query = saved))
    val state: StateFlow<ForkDiscoverUi> = _state.asStateFlow()

    /** "tmdb" (this page) or "addons" (Nuvio's own Discover of your addons' catalogs). */
    var source by mutableStateOf(SmoothnessPlatform.loadString(SourceKey) ?: "tmdb")
        private set

    fun pickSource(value: String) {
        if (value == source) return
        source = value
        runCatching { SmoothnessPlatform.saveString(SourceKey, value) }
        ForkHome.log("discover: showing ${if (value == "tmdb") "TMDB" else "your addons' catalogs"}")
        if (value == "tmdb") start()
    }

    /** Loads the first page the first time Discover is shown. */
    fun start() {
        if (started) return
        started = true
        ForkHome.log("discover: opened with [${_state.value.query.describe()}]")
        fetch(_state.value.query, debounce = false)
    }

    /** New filters or sort: Vyse applies them straight away (sliders and typing a moment later). */
    fun update(query: ForkServiceQuery) {
        if (query == _state.value.query) return
        _state.update { it.copy(query = query, reloading = it.items.isNotEmpty(), initialLoading = it.items.isEmpty(), error = false) }
        runCatching { SmoothnessPlatform.saveString(QueryKey, json.encodeToString(ForkServiceQuery.serializer(), query)) }
        fetch(query, debounce = true)
    }

    fun retry() {
        ForkHome.log("discover: retry")
        fetch(_state.value.query, debounce = false)
    }

    private fun fetch(query: ForkServiceQuery, debounce: Boolean) {
        job?.cancel()
        job = scope.launch {
            if (debounce) delay(300)
            ForkDiscoverThemeIds.ensure(query.themes)
            val count = async { ForkHome.countResults(query) }
            val (items, more) = runCatching { ForkHome.discover(query, 1) }
                .onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }
                .getOrDefault(emptyList<MetaPreview>() to false)
            val total = count.await()
            page = 1
            _state.update {
                it.copy(
                    items = items,
                    total = total,
                    initialLoading = false,
                    reloading = false,
                    loadingMore = false,
                    hasMore = more && items.isNotEmpty(),
                    error = items.isEmpty() && total == null,
                    generation = it.generation + 1,
                )
            }
            ForkHome.log("discover: ${total ?: "?"} titles, showing ${items.size}${if (more) ", more" else ""} [${query.describe()}]")
        }
    }

    /** The next page, when you near the end of the grid. */
    fun loadMore() {
        val now = _state.value
        if (now.loadingMore || now.reloading || now.initialLoading || !now.hasMore || job?.isActive == true) return
        _state.update { it.copy(loadingMore = true) }
        val query = now.query
        job = scope.launch {
            val (items, more) = runCatching { ForkHome.discover(query, page + 1) }
                .onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }
                .getOrDefault(emptyList<MetaPreview>() to false)
            if (_state.value.query != query) return@launch
            page += 1
            _state.update { ui ->
                val known = ui.items.map { it.stableKey() }.toHashSet()
                ui.copy(
                    items = ui.items + items.filter { known.add(it.stableKey()) },
                    loadingMore = false,
                    hasMore = more && items.isNotEmpty(),
                )
            }
        }
    }

    /** Rows already faded in for this result set (scrolling back doesn't replay it). */
    private val shownRows = HashSet<String>()

    private var shownGeneration = -1

    fun firstShow(key: String): Boolean {
        val generation = key.substringBefore('/').toIntOrNull() ?: -1
        if (generation != shownGeneration) {
            shownRows.clear() // a new result set: forget the old one's rows
            shownGeneration = generation
        }
        return shownRows.add(key)
    }
}

// ------------------------------------------------------------------------ UI

private val EaseOutCubic = CubicBezierEasing(0.33f, 1f, 0.68f, 1f)

/** TMDB or your addons, in the sort bar's look (Vyse's `_CatalogBar`). */
@Composable
internal fun ForkDiscoverSourceBar(modifier: Modifier = Modifier) {
    VyseSortBar(
        selected = ForkDiscover.source,
        onPick = ForkDiscover::pickSource,
        options = listOf("tmdb" to "TMDB", "addons" to "Your addons"),
        modifier = modifier,
    )
}

/**
 * Discover's list: subtitle with the count, sort bar and Filters, pills for what's set, the
 * progress line, then the grid and its footer.
 */
internal fun LazyListScope.forkDiscoverContent(
    ui: ForkDiscoverUi,
    columns: Int,
    watchedKeys: Set<String>,
    fullyWatchedSeriesKeys: Set<String>,
    onOpenFilters: () -> Unit,
    onPosterClick: ((MetaPreview) -> Unit)?,
    onPosterLongClick: ((MetaPreview) -> Unit)?,
) {
    val q = ui.query
    // Open like Home does: swap the TMDB id for the IMDb id first, so streams, progress and
    // watched marks all match the rest of the app.
    val open: ((MetaPreview) -> Unit)? = onPosterClick?.let { click -> { meta -> ForkHome.open(meta, click) } }
    item(key = "fork_discover_head") {
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            DiscoverSubtitle(total = ui.total, type = q.type)
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                VyseSortBar(
                    selected = if (q.gems) "gems" else q.sort,
                    onPick = { key ->
                        ForkHome.log("discover sort: $key")
                        ForkDiscover.update(if (key == "gems") q.copy(gems = true) else q.copy(sort = key, gems = false))
                    },
                    options = DiscoverSorts,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(10.dp))
                FiltersButton(count = q.activeFilters, onClick = onOpenFilters)
            }
            ActiveFilterPills(query = q, onChanged = ForkDiscover::update)
            Spacer(Modifier.height(16.dp))
            // Thin line while a new result set is on its way.
            val lineAlpha by animateFloatAsState(if (ui.reloading) 1f else 0f, tween(200))
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .graphicsLayer { alpha = lineAlpha }
                    .clip(RoundedCornerShape(2.dp)),
                color = VyseColors.accent,
                trackColor = Color.White.copy(alpha = 0.08f),
                strokeCap = StrokeCap.Round,
            )
            Spacer(Modifier.height(10.dp))
        }
    }

    val shown = if (q.hideWatched) {
        ui.items.filter { !forkIsWatched(it, watchedKeys, fullyWatchedSeriesKeys) }
    } else {
        ui.items
    }

    when {
        ui.initialLoading || (ui.items.isEmpty() && ui.reloading) -> items(4, key = { "fork_discover_skeleton_$it" }) {
            PosterGridSkeletonRow(columns = columns, modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp))
        }
        ui.error -> item(key = "fork_discover_error") {
            DiscoverMessage(
                icon = Icons.Rounded.WifiOff,
                title = "Couldn't reach TMDB",
                body = "Check your connection and try again.",
                action = "Retry",
                onAction = ForkDiscover::retry,
            )
        }
        shown.isEmpty() && !ui.hasMore -> item(key = "fork_discover_empty") {
            DiscoverMessage(
                icon = Icons.Rounded.TravelExplore,
                title = "Nothing matches these filters",
                body = "Try widening the years, lowering the rating, or removing a genre.",
                action = "Clear filters",
                onAction = { ForkDiscover.update(q.cleared()) },
            )
        }
        else -> {
            val rows = (shown.size + columns - 1) / columns
            items(count = rows, key = { "fork_discover_${ui.generation}_$it" }, contentType = { "fork_discover_row" }) { rowIndex ->
                val first = rowIndex * columns
                val rowItems = shown.subList(first, minOf(first + columns, shown.size))
                rowItems.forEach { DetailsIdWarmupEffect(it) }
                FadeSlideIn(key = "${ui.generation}/$rowIndex", delayMs = (rowIndex % 6) * 60) {
                    val dim by animateFloatAsState(if (ui.reloading) 0.35f else 1f, tween(220))
                    // TMDB-id cards: add their keys when the IMDb id is known watched, so the
                    // watched mark shows here as it does on Home.
                    val rowWatchedKeys = remember(rowItems, watchedKeys, fullyWatchedSeriesKeys) {
                        watchedKeys + rowItems
                            .filter { forkIsWatched(it, watchedKeys, fullyWatchedSeriesKeys) }
                            .flatMap { com.nuvio.app.features.watched.watchedItemKeys(type = it.type, id = it.id) }
                    }
                    PosterGridRow(
                        items = rowItems,
                        columns = columns,
                        modifier = Modifier
                            .padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
                            .graphicsLayer { alpha = dim },
                        watchedKeys = rowWatchedKeys,
                        fullyWatchedSeriesKeys = fullyWatchedSeriesKeys,
                        onPosterClick = open,
                        onPosterLongClick = onPosterLongClick,
                    )
                }
            }
            item(key = "fork_discover_footer") {
                Box(modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 24.dp), contentAlignment = Alignment.Center) {
                    when {
                        ui.loadingMore || (ui.hasMore && shown.isEmpty()) ->
                            androidx.compose.material3.CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.dp,
                                color = VyseColors.accent,
                            )
                        !ui.hasMore -> Text("That's everything", style = TextStyle(fontSize = 12.sp, color = VyseColors.textFaint))
                        else -> Spacer(Modifier.height(22.dp))
                    }
                }
            }
        }
    }
}

/** "Movies and TV shows · 12,345 titles"; the count rolls to each new number. */
@Composable
private fun DiscoverSubtitle(total: Int?, type: String) {
    val rolled by animateIntAsState(total ?: 0, tween(700, easing = EaseOutCubic))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            when (type) {
                "movie" -> "Movies"
                "series" -> "TV shows"
                else -> "Movies and TV shows"
            },
            style = TextStyle(fontSize = 13.sp, color = VyseColors.textDim),
        )
        if ((total ?: 0) > 0) {
            Text("  ·  ", style = TextStyle(fontSize = 13.sp, color = VyseColors.textFaint))
            Text("${fmtThousands(rolled)} titles", style = TextStyle(fontSize = 13.sp, color = VyseColors.textFaint))
        }
    }
}

/** Vyse's FadeSlideIn, once per row per result set. */
@Composable
private fun FadeSlideIn(key: String, delayMs: Int, content: @Composable () -> Unit) {
    val fresh = remember(key) { ForkDiscover.firstShow(key) }
    val progress = remember(key) { Animatable(if (fresh) 0f else 1f) }
    LaunchedEffect(key) {
        if (fresh) {
            delay(delayMs.toLong())
            progress.animateTo(1f, tween(380, easing = EaseOutCubic))
        }
    }
    Box(
        modifier = Modifier.graphicsLayer {
            alpha = progress.value
            translationY = (1f - progress.value) * 12.dp.toPx()
        },
    ) { content() }
}

/** Vyse's `_ActiveFilters`: a pill for every filter that's set, tap to remove; "Clear all". */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveFilterPills(query: ForkServiceQuery, onChanged: (ForkServiceQuery) -> Unit) {
    val q = query
    val pills = buildList<Pair<String, ForkServiceQuery>> {
        q.genres.forEach { key -> add((ForkFilterGenres.firstOrNull { it.key == key }?.label ?: key) to q.copy(genres = q.genres - key)) }
        q.excludeGenres.forEach { key -> add("No ${ForkFilterGenres.firstOrNull { it.key == key }?.label ?: key}" to q.copy(excludeGenres = q.excludeGenres - key)) }
        if (q.yearFrom != null || q.yearTo != null) add(yearLabel(q.yearFrom, q.yearTo) to q.copy(yearFrom = null, yearTo = null))
        if (q.includeUpcoming) add("Incl. upcoming" to q.copy(includeUpcoming = false))
        if (q.hasRating) add(ratingLabel(q.minRating ?: 0.0, q.maxRating ?: 10.0) to q.copy(minRating = null, maxRating = null))
        q.minVotes?.let { add("${shortCount(it)}+ ratings" to q.copy(minVotes = null)) }
        q.language?.let { add(forkLanguageName(it) to q.copy(language = null)) }
        if (q.anyLanguage) add("Any language" to q.copy(anyLanguage = false))
        if (q.runtimeMin != null || q.runtimeMax != null) {
            val label = ForkRuntimes.firstOrNull { it.second == q.runtimeMin && it.third == q.runtimeMax }?.first
                ?: "${q.runtimeMin ?: 0}–${q.runtimeMax ?: "…"} min"
            add(label to q.copy(runtimeMin = null, runtimeMax = null))
        }
        q.countries.forEach { c -> add((ForkCountries.firstOrNull { it.first == c }?.second ?: c) to q.copy(countries = q.countries - c)) }
        q.themes.forEach { t -> add((ForkDiscoverThemes.firstOrNull { it.key == t }?.label ?: t) to q.copy(themes = q.themes - t)) }
        q.people.forEach { p -> add(p.name to q.copy(people = q.people - p)) }
        q.certifications.forEach { c -> add("Rated $c" to q.copy(certifications = q.certifications - c)) }
        q.releaseTypes.forEach { r -> add((ForkReleaseTypes.firstOrNull { it.first == r }?.second ?: "$r") to q.copy(releaseTypes = q.releaseTypes - r)) }
        q.tvStatus.forEach { s -> add((ForkTvStatuses.firstOrNull { it.first == s }?.second ?: "$s") to q.copy(tvStatus = q.tvStatus - s)) }
        q.tvTypes.forEach { t -> add((ForkTvTypes.firstOrNull { it.first == t }?.second ?: "$t") to q.copy(tvTypes = q.tvTypes - t)) }
        if (q.hideWatched) add("Hide watched" to q.copy(hideWatched = false))
    }
    Box(modifier = Modifier.fillMaxWidth().animateContentSize(tween(260, easing = EaseOutCubic))) {
        if (pills.isNotEmpty()) {
            FlowRow(
                modifier = Modifier.padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                pills.forEach { (label, next) ->
                    RemovablePill(label = label, onRemove = {
                        ForkHome.log("discover pill removed: $label")
                        onChanged(next)
                    })
                }
                Text(
                    "Clear all",
                    style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = VyseColors.textDim),
                    modifier = Modifier
                        .align(Alignment.CenterVertically)
                        .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) {
                            ForkHome.log("discover: clear all")
                            onChanged(q.cleared())
                        }
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                )
            }
        }
    }
}

/** Vyse's `_RemovablePill`. */
@Composable
private fun RemovablePill(label: String, onRemove: () -> Unit) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    AnimatedVisibility(visible = visible, enter = fadeIn(tween(220)), exit = fadeOut(tween(150))) {
        val shape = RoundedCornerShape(14.dp)
        Row(
            modifier = Modifier
                .clip(shape)
                .background(VyseColors.accent.copy(alpha = 0.14f))
                .border(1.dp, VyseColors.accent.copy(alpha = 0.35f), shape)
                .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }, onClick = onRemove)
                .padding(start = 10.dp, top = 5.dp, end = 6.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = VyseColors.text))
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = VyseColors.textDim, modifier = Modifier.size(14.dp))
        }
    }
}

/** Vyse's `_Message`: icon in a soft circle, title, a line, one button. */
@Composable
private fun DiscoverMessage(icon: ImageVector, title: String, body: String, action: String, onAction: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 70.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(64.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.05f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = VyseColors.textDim, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text(title, style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Bold, color = VyseColors.text))
        Spacer(Modifier.height(6.dp))
        Text(body, textAlign = TextAlign.Center, style = TextStyle(fontSize = 13.sp, color = VyseColors.textDim))
        Spacer(Modifier.height(18.dp))
        Text(
            action,
            style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.Black),
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(Color.White)
                .clickable(onClick = onAction)
                .padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}

private fun yearLabel(from: Int?, to: Int?): String = when {
    from != null && from == to -> "$from"
    from == null && to != null -> "Before ${to + 1}"
    from != null && to == null -> "$from and later"
    else -> "$from – $to"
}

private fun shortCount(n: Int): String = if (n >= 1000 && n % 1000 == 0) "${n / 1000}K" else "$n"

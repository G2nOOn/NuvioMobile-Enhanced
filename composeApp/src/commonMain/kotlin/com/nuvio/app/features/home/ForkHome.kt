package com.nuvio.app.features.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.nuvio.app.core.logging.InAppLogger
import com.nuvio.app.core.ui.smooth.SmoothnessPlatform
import com.nuvio.app.features.addons.AddonRepository
import com.nuvio.app.features.addons.enabledAddons
import com.nuvio.app.features.addons.httpGetText
import com.nuvio.app.features.catalog.CatalogTarget
import com.nuvio.app.features.details.DetailsWarmup
import com.nuvio.app.features.details.MoreLikeThisSource
import com.nuvio.app.features.downloads.DownloadNetworkGuard
import com.nuvio.app.features.player.PlayerSettingsRepository
import com.nuvio.app.features.tmdb.TmdbService
import com.nuvio.app.features.tmdb.TmdbSettingsRepository
import com.nuvio.app.features.tmdb.buildTmdbUrl
import com.nuvio.app.features.tmdb.normalizeTmdbLanguage
import com.nuvio.app.features.watched.WatchedItem
import com.nuvio.app.features.watchprogress.WatchProgressEntry
import com.nuvio.app.navigation.EntityBrowseRoute
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.roundToInt
import kotlin.time.Clock

/*
 * Fork: "For You" Home. Replaces the addon and collection rows with rows built straight from
 * TMDB and shaped by what you watch: a Top 10, "Because you watched", a mix picked from your
 * history, genre rows ordered by your taste, a row in your second audio language, and every
 * streaming service (worldwide, no country to choose). Continue Watching stays as it is.
 *
 * The last Home is saved on the phone, so it appears at once on launch and is refreshed in the
 * background (every few hours, or when you start watching something new).
 * Debug lines: tag "TmdbHome".
 */

@Serializable
internal data class ForkHomeTitle(
    val tmdbId: Int,
    val type: String, // "movie" or "series"
    val name: String,
    val poster: String? = null,
    val backdrop: String? = null,
    val overview: String? = null,
    val date: String? = null,
    val rating: Double? = null,
    val votes: Int = 0,
    val popularity: Double = 0.0,
    val genreIds: List<Int> = emptyList(),
    val language: String? = null,
    val imdbId: String? = null,
)

@Serializable
internal data class ForkHomeService(
    val id: Int,
    val name: String,
    val logo: String? = null,
    val region: String = "US",
)

@Serializable
internal data class ForkHomeRow(
    val key: String,
    val title: String,
    val style: String = ForkHomeRowStyle.Posters,
    val titles: List<ForkHomeTitle> = emptyList(),
    val services: List<ForkHomeService> = emptyList(),
    /** For "Because you watched": the seed, so "See all" opens its full list. */
    val seedId: String? = null,
    val seedType: String? = null,
)

internal object ForkHomeRowStyle {
    const val Posters = "posters"
    const val Top10 = "top10"
    const val Services = "services"
}

@Serializable
internal data class ForkHomeSnapshot(
    val builtAtMs: Long = 0L,
    val language: String = "",
    val seedKey: String = "",
    val hero: List<ForkHomeTitle> = emptyList(),
    val rows: List<ForkHomeRow> = emptyList(),
)

internal data class ForkHomeRowUi(
    val key: String,
    val style: String,
    /** The row as Home's own row type, so it draws exactly like the other rows. */
    val section: HomeCatalogSection,
    val services: List<ForkHomeService>,
    /** "See all" only for "Because you watched" (opens the full list for that title). */
    val canSeeAll: Boolean,
)

internal data class ForkHomeUi(
    val loading: Boolean = false,
    val hero: List<MetaPreview> = emptyList(),
    val rows: List<ForkHomeRowUi> = emptyList(),
)

/** A title from your history that seeds the personal rows. */
internal data class ForkHomeSeed(val id: String, val type: String, val name: String)

internal object ForkHome {
    private const val Tag = "TmdbHome"
    private const val EnabledKey = "fork_tmdb_home"
    private const val SnapshotKey = "fork_tmdb_home_snapshot_v1"
    private const val MaxAgeWifiMs = 2L * 60 * 60 * 1000
    private const val MaxAgeMobileMs = 6L * 60 * 60 * 1000
    private const val ImageBase = "https://image.tmdb.org/t/p/"

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mainScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val limit = Semaphore(6)
    private var buildJob: Job? = null
    private var buildingKey: String? = null
    private var opening = false

    var enabled: Boolean by mutableStateOf(SmoothnessPlatform.loadBoolean(EnabledKey) ?: true)
        private set

    /** Set by the app shell: opens a streaming service page. */
    var openRoute: ((EntityBrowseRoute) -> Unit)? = null

    private var snapshot: ForkHomeSnapshot = loadSnapshot()
    private val _state = MutableStateFlow(snapshot.toUi(loading = false))
    val state: StateFlow<ForkHomeUi> = _state.asStateFlow()

    fun updateEnabled(value: Boolean) {
        enabled = value
        SmoothnessPlatform.saveBoolean(EnabledKey, value)
        log("For You Home ${if (value) "on" else "off"}")
        if (!value) {
            // Bring the addon rows back straight away.
            HomeRepository.refresh(AddonRepository.uiState.value.addons.enabledAddons(), force = true)
        }
    }

    fun log(message: String) = InAppLogger.info(Tag, message)

    // ---------------------------------------------------------------- seeds

    fun seedsFrom(progress: List<WatchProgressEntry>, watched: List<WatchedItem>): List<ForkHomeSeed> {
        val seeds = LinkedHashMap<String, ForkHomeSeed>()
        progress.sortedByDescending { it.lastUpdatedEpochMs }.forEach { entry ->
            val id = entry.parentMetaId.trim()
            if (id.isNotBlank() && !seeds.containsKey(id)) {
                seeds[id] = ForkHomeSeed(id = id, type = entry.parentMetaType, name = entry.title)
            }
        }
        watched.sortedByDescending { it.markedAtEpochMs }.forEach { item ->
            val id = item.id.trim()
            if (id.isNotBlank() && !seeds.containsKey(id)) {
                seeds[id] = ForkHomeSeed(id = id, type = item.type, name = item.name)
            }
        }
        return seeds.values.filter { it.name.isNotBlank() }.take(8)
    }

    private fun seedKey(seeds: List<ForkHomeSeed>): String = seeds.take(3).joinToString("|") { it.id }

    // ---------------------------------------------------------------- refresh

    /** Called by Home. Rebuilds only when the saved Home is old, or your recent titles changed. */
    fun ensureFresh(seeds: List<ForkHomeSeed>, force: Boolean = false) {
        if (!enabled) return
        val language = currentLanguage()
        val key = seedKey(seeds)
        val ageMs = nowMs() - snapshot.builtAtMs
        val maxAge = if (DownloadNetworkGuard.transportState.value) MaxAgeWifiMs else MaxAgeMobileMs
        val seedsChanged = key != snapshot.seedKey && !(seeds.isEmpty() && snapshot.seedKey.isNotEmpty())
        val needed = force || snapshot.rows.isEmpty() || ageMs > maxAge || seedsChanged ||
            language != snapshot.language
        if (!needed) return
        val buildKey = "$key#$language"
        if (buildJob?.isActive == true && buildingKey == buildKey && !force) return
        buildJob?.cancel()
        buildingKey = buildKey
        log(
            "rebuild: " + when {
                force -> "asked"
                snapshot.rows.isEmpty() -> "nothing saved yet"
                seedsChanged -> "new in your history (${seeds.firstOrNull()?.name})"
                language != snapshot.language -> "language changed"
                else -> "saved Home is ${ageMs / 60000} min old"
            },
        )
        if (snapshot.rows.isEmpty()) _state.value = _state.value.copy(loading = true)
        buildJob = scope.launch {
            val started = nowMs()
            val built = runCatching { build(seeds, language) }
                .onFailure { log("rebuild failed: ${it.message}") }
                .getOrNull()
            if (built != null && built.rows.isNotEmpty()) {
                snapshot = built
                saveSnapshot(built)
                _state.value = built.toUi(loading = false)
                log("rebuilt in ${nowMs() - started} ms: ${built.rows.size} rows, ${built.hero.size} hero")
            } else {
                _state.value = _state.value.copy(loading = false)
            }
        }
    }

    // ---------------------------------------------------------------- open

    /** Opens a title. TMDB ids are swapped for the IMDb id first, like everywhere else in the app. */
    fun open(meta: MetaPreview, open: (MetaPreview) -> Unit) {
        if (!meta.id.startsWith("tmdb:")) {
            open(meta)
            return
        }
        DetailsWarmup.savedImdbId(meta.type, meta.id)?.let { saved ->
            open(meta.copy(id = saved))
            return
        }
        if (opening) return
        opening = true
        DetailsWarmup.onPreviewOpening(meta)
        mainScope.launch {
            val tmdbId = meta.id.removePrefix("tmdb:").toIntOrNull()
            val imdb = tmdbId?.let {
                runCatching { TmdbService.tmdbToImdb(tmdbId = it, mediaType = meta.type) }.getOrNull()
            }
            DetailsWarmup.rememberImdbId(meta.type, meta.id, imdb)
            opening = false
            log("open ${meta.name}: ${if (imdb != null) "IMDb id looked up" else "no IMDb id, opening with TMDB id"}")
            open(meta.copy(id = imdb?.takeIf { it.startsWith("tt") } ?: meta.id))
        }
    }

    fun openService(service: ForkHomeService) {
        log("open service ${service.name} (${service.id}, ${service.region})")
        openRoute?.invoke(
            EntityBrowseRoute(
                entityKind = ForkProviderPage.Kind,
                entityId = service.id,
                entityName = service.name,
                sourceType = service.region,
            ),
        )
    }

    // ---------------------------------------------------------------- build

    private suspend fun build(seeds: List<ForkHomeSeed>, language: String): ForkHomeSnapshot = coroutineScope {
        val now = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
        val today = now.date.toString()
        val dailyPage = (now.date.dayOfYear % 4) + 1
        val weekendEvening = (now.dayOfWeek == DayOfWeek.FRIDAY || now.dayOfWeek == DayOfWeek.SATURDAY) &&
            now.hour >= 17

        val trendingDay = async { list("trending/all/day", language) }
        val seriesWeek = async { list("trending/tv/week", language, forcedType = "series") }
        val nowPlaying = async { list("movie/now_playing", language, forcedType = "movie") }
        val topRatedTv = async { list("tv/top_rated", language, forcedType = "series") }
        val upcoming = async {
            list("movie/upcoming", language, forcedType = "movie").filter { (it.date ?: "") > today }
        }
        val movieNight = async {
            list(
                "discover/movie",
                language,
                forcedType = "movie",
                query = mapOf(
                    "sort_by" to "popularity.desc",
                    "vote_average.gte" to "7.3",
                    "vote_count.gte" to "3000",
                    "page" to dailyPage.toString(),
                ),
            )
        }
        val genreLists = GenreRows.map { spec -> spec to async { list(spec.endpoint, language, spec.type, spec.query) } }
        val second = secondLanguage()
        val languageRow = second?.let { (code, name) ->
            async {
                ForkHomeRow(
                    key = "lang_$code",
                    title = "$name hits",
                    titles = list(
                        "discover/movie",
                        language,
                        forcedType = "movie",
                        query = mapOf(
                            "with_original_language" to code,
                            "sort_by" to "popularity.desc",
                            "vote_count.gte" to "40",
                            "primary_release_date.gte" to "${now.year - 4}-01-01",
                        ),
                    ),
                )
            }
        }
        val services = async { services() }

        // Personal: recommendations for your most recent titles.
        val resolvedSeeds = seeds.take(6).map { seed ->
            async {
                val mediaType = if (seed.type.isSeries()) "tv" else "movie"
                val tmdbId = limit.withPermit {
                    runCatching { TmdbService.ensureTmdbId(seed.id, mediaType) }.getOrNull()
                }?.toIntOrNull() ?: return@async null
                val recs = list("$mediaType/$tmdbId/recommendations", language)
                    .ifEmpty { list("$mediaType/$tmdbId/similar", language, forcedType = seed.type.normalType()) }
                Triple(seed, tmdbId, recs)
            }
        }.awaitAll().filterNotNull()
        log("seeds: ${resolvedSeeds.joinToString { "${it.first.name} (${it.third.size})" }.ifEmpty { "none yet" }}")
        val seedIds = resolvedSeeds.map { it.second }.toSet()
        fun ForkHomeTitle.notSeed() = tmdbId !in seedIds

        val because = resolvedSeeds.filter { it.third.size >= 6 }.take(3).map { (seed, _, recs) ->
            ForkHomeRow(
                key = "because_${seed.id}",
                title = "Because you watched ${seed.name}",
                titles = recs.filter { it.notSeed() },
                seedId = seed.id,
                seedType = seed.type,
            )
        }
        val shownInBecause = because.flatMap { row -> row.titles.take(8).map { it.key() } }.toSet()

        // "Picked for you": titles recommended for several of your titles rise to the top.
        val scores = HashMap<String, Double>()
        val byKey = HashMap<String, ForkHomeTitle>()
        val tasteGenres = HashMap<Int, Double>()
        resolvedSeeds.forEachIndexed { seedIndex, (_, _, recs) ->
            val seedWeight = 1.0 / (1 + seedIndex * 0.35)
            recs.forEachIndexed { rank, title ->
                val key = title.key()
                byKey[key] = title
                scores[key] = (scores[key] ?: 0.0) + seedWeight * (1.0 - rank / 40.0)
                title.genreIds.forEach { g -> tasteGenres[g] = (tasteGenres[g] ?: 0.0) + seedWeight }
            }
        }
        val picked = scores.entries
            .asSequence()
            .mapNotNull { (key, score) -> byKey[key]?.let { it to score + (it.rating ?: 0.0) / 40.0 } }
            .filter { (title, _) -> title.notSeed() && title.key() !in shownInBecause && title.votes >= 50 }
            .sortedByDescending { it.second }
            .map { it.first }
            .take(20)
            .toList()
        val pickedRow = ForkHomeRow(key = "picked", title = "Picked for you", titles = picked)

        // Genre rows, in the order of what you watch.
        val genreRows = genreLists.map { (spec, deferred) ->
            val score = spec.genres.sumOf { tasteGenres[it] ?: 0.0 }
            Triple(spec, score, deferred.await())
        }.sortedWith(compareByDescending<Triple<GenreRow, Double, List<ForkHomeTitle>>> { it.second }
            .thenBy { GenreRows.indexOf(it.first) })
            .map { (spec, _, titles) -> ForkHomeRow(key = spec.key, title = spec.title, titles = titles) }
        if (tasteGenres.isNotEmpty()) log("genre order: ${genreRows.joinToString { it.title }}")

        val trending = trendingDay.await()
        val top10 = ForkHomeRow(
            key = "top10",
            title = "Top 10 today",
            style = ForkHomeRowStyle.Top10,
            titles = trending.take(10),
        )
        val servicesRow = ForkHomeRow(
            key = "services",
            title = "Streaming services",
            style = ForkHomeRowStyle.Services,
            services = services.await(),
        )
        val movieNightRow = ForkHomeRow(
            key = "movie_night",
            title = if (weekendEvening) "Tonight's movie" else "Crowd-pleasing movies",
            titles = movieNight.await(),
        )

        val rows = buildList {
            add(top10)
            because.getOrNull(0)?.let { add(it) }
            add(pickedRow)
            if (weekendEvening) add(movieNightRow)
            add(ForkHomeRow(key = "series_week", title = "Series everyone's watching", titles = seriesWeek.await()))
            add(servicesRow)
            genreRows.getOrNull(0)?.let { add(it) }
            because.getOrNull(1)?.let { add(it) }
            genreRows.getOrNull(1)?.let { add(it) }
            add(ForkHomeRow(key = "cinemas", title = "New in cinemas", titles = nowPlaying.await()))
            genreRows.getOrNull(2)?.let { add(it) }
            languageRow?.await()?.let { add(it) }
            because.getOrNull(2)?.let { add(it) }
            genreRows.getOrNull(3)?.let { add(it) }
            if (!weekendEvening) add(movieNightRow)
            genreRows.getOrNull(4)?.let { add(it) }
            add(ForkHomeRow(key = "greats", title = "All-time great series", titles = topRatedTv.await()))
            genreRows.drop(5).forEach { add(it) }
            add(ForkHomeRow(key = "soon", title = "Coming soon", titles = upcoming.await()))
        }.map { row -> row.copy(titles = row.titles.distinctBy { it.key() }.take(20)) }
            .filter { it.titles.size >= 4 || it.services.isNotEmpty() }

        // Hero: today's trending, mixed with your picks. IMDb ids are looked up now so the hero
        // gets its logo and ratings like before, and opens without a wait.
        val heroCandidates = buildList {
            val a = trending.filter { it.backdrop != null }
            val b = picked.filter { it.backdrop != null && it.votes >= 300 }
            for (i in 0 until 6) {
                a.getOrNull(i)?.let { add(it) }
                b.getOrNull(i)?.let { add(it) }
            }
        }.distinctBy { it.key() }.take(6)
        val hero = heroCandidates.map { title ->
            async {
                val imdb = limit.withPermit {
                    runCatching { TmdbService.tmdbToImdb(title.tmdbId, title.type) }.getOrNull()
                }?.takeIf { it.startsWith("tt") }
                if (imdb != null) DetailsWarmup.rememberImdbId(title.type, "tmdb:${title.tmdbId}", imdb)
                imdb?.let { title.copy(imdbId = it) }
            }
        }.awaitAll().filterNotNull()

        ForkHomeSnapshot(
            builtAtMs = nowMs(),
            language = language,
            seedKey = seedKey(seeds),
            hero = hero,
            rows = rows,
        )
    }

    // ---------------------------------------------------------------- service page

    /** Rows for a streaming service page: what's on it, worldwide (its best-covered country). */
    suspend fun serviceRails(providerId: Int, region: String): List<Pair<String, List<MetaPreview>>> = coroutineScope {
        val language = currentLanguage()
        val now = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date.toString()
        fun q(vararg extra: Pair<String, String>) = mapOf(
            "with_watch_providers" to providerId.toString(),
            "watch_region" to region,
            "with_watch_monetization_types" to "flatrate|free|ads",
        ) + extra
        val specs = listOf(
            Triple("Popular series", "series", q("sort_by" to "popularity.desc")),
            Triple("Popular movies", "movie", q("sort_by" to "popularity.desc")),
            Triple("New series", "series", q("sort_by" to "first_air_date.desc", "first_air_date.lte" to now, "vote_count.gte" to "10")),
            Triple("New movies", "movie", q("sort_by" to "primary_release_date.desc", "primary_release_date.lte" to now, "vote_count.gte" to "10")),
            Triple("Top rated series", "series", q("sort_by" to "vote_average.desc", "vote_count.gte" to "400")),
            Triple("Top rated movies", "movie", q("sort_by" to "vote_average.desc", "vote_count.gte" to "1000")),
        )
        val started = nowMs()
        val rails = specs.map { (title, type, query) ->
            async {
                val endpoint = if (type == "series") "discover/tv" else "discover/movie"
                title to list(endpoint, language, forcedType = type, query = query).map { it.toMeta(heroImages = false) }
            }
        }.awaitAll().filter { it.second.isNotEmpty() }
        log("service page $providerId ($region): ${rails.size} rows in ${nowMs() - started} ms")
        rails
    }

    // ---------------------------------------------------------------- TMDB

    private suspend fun list(
        endpoint: String,
        language: String,
        forcedType: String? = null,
        query: Map<String, String> = emptyMap(),
    ): List<ForkHomeTitle> {
        val apiKey = TmdbSettingsRepository.effectiveApiKey().takeIf(String::isNotBlank) ?: return emptyList()
        val url = buildTmdbUrl(endpoint, apiKey, mapOf("language" to language) + query)
        val page = limit.withPermit {
            runCatching { json.decodeFromString<TmdbPage>(httpGetText(url)) }
                .onFailure { log("$endpoint failed: ${it.message}") }
                .getOrNull()
        } ?: return emptyList()
        return page.results.mapNotNull { it.toTitle(forcedType) }
    }

    private suspend fun services(): List<ForkHomeService> {
        val apiKey = TmdbSettingsRepository.effectiveApiKey().takeIf(String::isNotBlank) ?: return emptyList()
        val (tv, movie) = coroutineScope {
            val tv = async { providers("watch/providers/tv", apiKey) }
            val movie = async { providers("watch/providers/movie", apiKey) }
            tv.await() to movie.await()
        }
        val merged = LinkedHashMap<Int, TmdbProvider>()
        (tv + movie).forEach { p ->
            val old = merged[p.providerId]
            merged[p.providerId] = if (old == null) p else old.copy(displayPriorities = old.displayPriorities + p.displayPriorities)
        }
        val result = merged.values
            .filter { p -> p.providerName.isNotBlank() && ServiceDenyWords.none { p.providerName.contains(it, ignoreCase = true) } }
            .filter { p -> p.providerName.trim().lowercase() !in ServiceStores }
            .map { p ->
                val reach = p.displayPriorities.count { it.value <= 12 }
                p to reach
            }
            .filter { (p, reach) -> reach >= 2 || p.providerName.trim().lowercase() in ServiceAlwaysKeep }
            .sortedByDescending { it.second }
            .take(40)
            .map { (p, _) ->
                val best = p.displayPriorities.minOfOrNull { it.value }
                val region = p.displayPriorities.filterValues { it == best }.keys
                    .minByOrNull { RegionPreference.indexOf(it).let { i -> if (i < 0) 99 else i } }
                    ?: "US"
                ForkHomeService(
                    id = p.providerId,
                    name = p.providerName.trim(),
                    logo = p.logoPath?.let { "${ImageBase}w154$it" },
                    region = region,
                )
            }
        log("services: ${result.size} (${result.take(8).joinToString { it.name }}…)")
        return result
    }

    private suspend fun providers(endpoint: String, apiKey: String): List<TmdbProvider> {
        val url = buildTmdbUrl(endpoint, apiKey, mapOf("language" to "en-US"))
        return limit.withPermit {
            runCatching { json.decodeFromString<TmdbProviderList>(httpGetText(url)).results }
                .onFailure { log("$endpoint failed: ${it.message}") }
                .getOrNull()
        }.orEmpty()
    }

    // ---------------------------------------------------------------- helpers

    private fun currentLanguage(): String = normalizeTmdbLanguage(TmdbSettingsRepository.snapshot().language)

    /** Your second audio language (e.g. Tamil), if it isn't English. */
    private fun secondLanguage(): Pair<String, String>? {
        PlayerSettingsRepository.ensureLoaded()
        val settings = PlayerSettingsRepository.uiState.value
        return listOfNotNull(settings.secondaryPreferredAudioLanguage, settings.preferredAudioLanguage)
            .asSequence()
            .mapNotNull { raw -> LanguageNames.entries.firstOrNull { (codes, _) -> raw.trim().lowercase() in codes } }
            .map { (codes, name) -> codes.first() to name }
            .firstOrNull { it.first != "en" }
    }

    private fun nowMs(): Long = Clock.System.now().toEpochMilliseconds()

    private fun loadSnapshot(): ForkHomeSnapshot =
        SmoothnessPlatform.loadString(SnapshotKey)
            ?.let { runCatching { json.decodeFromString<ForkHomeSnapshot>(it) }.getOrNull() }
            ?: ForkHomeSnapshot()

    private fun saveSnapshot(value: ForkHomeSnapshot) {
        runCatching { SmoothnessPlatform.saveString(SnapshotKey, json.encodeToString(ForkHomeSnapshot.serializer(), value)) }
    }

    private fun ForkHomeSnapshot.toUi(loading: Boolean): ForkHomeUi = ForkHomeUi(
        loading = loading,
        hero = hero.map { it.toMeta(heroImages = true) },
        rows = rows.map { row ->
            val items = row.titles.map { it.toMeta(heroImages = false) }
            val seeAll = row.seedId != null && row.seedType != null
            ForkHomeRowUi(
                key = row.key,
                style = row.style,
                section = HomeCatalogSection(
                    key = "fork_${row.key}",
                    title = row.title,
                    subtitle = "",
                    addonName = "TMDB",
                    target = if (seeAll) {
                        CatalogTarget.MoreLikeThis(
                            itemId = row.seedId!!,
                            itemType = row.seedType!!,
                            source = MoreLikeThisSource.TMDB,
                        )
                    } else {
                        CatalogTarget.Addon(
                            manifestUrl = "fork://tmdb-home",
                            contentType = items.firstOrNull()?.type ?: "movie",
                            catalogId = row.key,
                        )
                    },
                    items = items,
                    hasMore = seeAll,
                ),
                services = row.services,
                canSeeAll = seeAll,
            )
        },
    )

    private fun ForkHomeTitle.toMeta(heroImages: Boolean): MetaPreview = MetaPreview(
        id = imdbId ?: "tmdb:$tmdbId",
        type = type,
        name = name,
        poster = poster?.let { "${ImageBase}w500$it" },
        banner = backdrop?.let { "${ImageBase}${if (heroImages) "w1280" else "w780"}$it" },
        description = overview,
        releaseInfo = date?.take(4)?.takeIf { it.length == 4 },
        rawReleaseDate = date,
        popularity = popularity,
        voteCount = votes,
        imdbRating = rating?.takeIf { votes >= 20 && it > 0.0 }?.let { ((it * 10).roundToInt() / 10.0).toString() },
        genres = genreIds.mapNotNull { GenreNames[it] }.distinct().take(3),
        language = language,
    )

    private fun ForkHomeTitle.key(): String = "$type:$tmdbId"

    private fun TmdbItem.toTitle(forcedType: String?): ForkHomeTitle? {
        if (id <= 0 || adult) return null
        val type = forcedType ?: when (mediaType) {
            "tv" -> "series"
            "movie" -> "movie"
            else -> return null
        }
        val name = (title ?: name ?: originalTitle ?: originalName)?.trim()?.takeIf { it.isNotBlank() } ?: return null
        if (posterPath == null) return null
        return ForkHomeTitle(
            tmdbId = id,
            type = type,
            name = name,
            poster = posterPath,
            backdrop = backdropPath,
            overview = overview?.trim()?.takeIf { it.isNotBlank() },
            date = (releaseDate ?: firstAirDate)?.takeIf { it.isNotBlank() },
            rating = voteAverage,
            votes = voteCount ?: 0,
            popularity = popularity ?: 0.0,
            genreIds = genreIds,
            language = originalLanguage,
        )
    }

    private fun String.isSeries(): Boolean = lowercase() in setOf("series", "tv", "show", "tvshow")
    private fun String.normalType(): String = if (isSeries()) "series" else "movie"
}

/** The streaming service page (opened from Home), carried on the TMDB browse route. */
internal object ForkProviderPage {
    const val Kind = "fork_provider"
}

// -------------------------------------------------------------------- row specs

internal data class GenreRow(
    val key: String,
    val title: String,
    val type: String,
    val genres: Set<Int>,
    val query: Map<String, String>,
) {
    val endpoint: String get() = if (type == "series") "discover/tv" else "discover/movie"
}

private fun tv(key: String, title: String, genres: Set<Int>, with: String, extra: Map<String, String> = emptyMap()) =
    GenreRow(
        key = key,
        title = title,
        type = "series",
        genres = genres,
        query = mapOf("with_genres" to with, "sort_by" to "popularity.desc", "vote_count.gte" to "250") + extra,
    )

private fun movie(key: String, title: String, genres: Set<Int>, with: String, extra: Map<String, String> = emptyMap()) =
    GenreRow(
        key = key,
        title = title,
        type = "movie",
        genres = genres,
        query = mapOf("with_genres" to with, "sort_by" to "popularity.desc", "vote_count.gte" to "800") + extra,
    )

// "|" means any of these genres; "," means all of them.
private val GenreRows = listOf(
    tv("sitcoms", "Sitcoms to binge", setOf(35), "35", mapOf("without_genres" to "16,10764,10767")),
    tv("crime_tv", "Crime & mystery series", setOf(80, 9648), "80|9648"),
    tv("scifi_tv", "Sci-fi & mind-benders", setOf(10765, 878), "10765", mapOf("without_genres" to "16")),
    movie("thrillers", "Edge-of-your-seat thrillers", setOf(53, 80), "53"),
    tv("anime", "Anime worth your time", setOf(16), "16", mapOf("with_original_language" to "ja", "vote_count.gte" to "150")),
    tv("drama_tv", "Gripping drama series", setOf(18), "18", mapOf("without_genres" to "16,10766")),
    movie("comedy_movies", "Feel-good comedies", setOf(35, 10751), "35"),
    movie("action_movies", "Big action nights", setOf(28, 12, 10759), "28"),
    movie("horror", "Lights-off horror", setOf(27), "27", mapOf("vote_count.gte" to "500")),
)

private val GenreNames = mapOf(
    28 to "Action", 12 to "Adventure", 16 to "Animation", 35 to "Comedy", 80 to "Crime",
    99 to "Documentary", 18 to "Drama", 10751 to "Family", 14 to "Fantasy", 36 to "History",
    27 to "Horror", 10402 to "Music", 9648 to "Mystery", 10749 to "Romance", 878 to "Sci-Fi",
    10770 to "TV Movie", 53 to "Thriller", 10752 to "War", 37 to "Western",
    10759 to "Action", 10762 to "Kids", 10763 to "News", 10764 to "Reality", 10765 to "Sci-Fi",
    10766 to "Soap", 10767 to "Talk", 10768 to "War",
)

private val LanguageNames = mapOf(
    listOf("ta", "tam", "tamil") to "Tamil",
    listOf("te", "tel", "telugu") to "Telugu",
    listOf("hi", "hin", "hindi") to "Hindi",
    listOf("ml", "mal", "malayalam") to "Malayalam",
    listOf("kn", "kan", "kannada") to "Kannada",
    listOf("ko", "kor", "korean") to "Korean",
    listOf("ja", "jpn", "japanese") to "Japanese",
    listOf("es", "spa", "spanish") to "Spanish",
    listOf("fr", "fra", "fre", "french") to "French",
    listOf("de", "deu", "ger", "german") to "German",
    listOf("it", "ita", "italian") to "Italian",
    listOf("pt", "por", "portuguese") to "Portuguese",
    listOf("ar", "ara", "arabic") to "Arabic",
    listOf("zh", "zho", "chi", "chinese") to "Chinese",
    listOf("en", "eng", "english") to "English",
)

/** Variants that would show a service twice, and shops that only rent or sell. */
private val ServiceDenyWords = listOf("with ads", "channel", "kids", "amazon video", "free with")
private val ServiceStores = setOf(
    "apple tv", "apple tv store", "google play movies", "youtube", "microsoft store", "vudu",
    "fandango at home", "rakuten tv", "sky store", "amazon video", "spectrum on demand",
    "redbox", "directv", "verizon", "freevee", "timvision", "chili",
)
private val ServiceAlwaysKeep = setOf("aha", "sun nxt", "hoichoi", "zee5", "sonyliv", "sony liv", "jiohotstar")
private val RegionPreference = listOf("US", "GB", "IN", "CA", "AU", "IE", "NZ", "SG", "DE", "FR")

// -------------------------------------------------------------------- TMDB json

@Serializable
private data class TmdbPage(val results: List<TmdbItem> = emptyList())

@Serializable
private data class TmdbItem(
    val id: Int = 0,
    @SerialName("media_type") val mediaType: String? = null,
    val title: String? = null,
    val name: String? = null,
    @SerialName("original_title") val originalTitle: String? = null,
    @SerialName("original_name") val originalName: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null,
    val overview: String? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null,
    @SerialName("vote_average") val voteAverage: Double? = null,
    @SerialName("vote_count") val voteCount: Int? = null,
    val popularity: Double? = null,
    @SerialName("genre_ids") val genreIds: List<Int> = emptyList(),
    @SerialName("original_language") val originalLanguage: String? = null,
    val adult: Boolean = false,
)

@Serializable
private data class TmdbProviderList(val results: List<TmdbProvider> = emptyList())

@Serializable
private data class TmdbProvider(
    @SerialName("provider_id") val providerId: Int = 0,
    @SerialName("provider_name") val providerName: String = "",
    @SerialName("logo_path") val logoPath: String? = null,
    @SerialName("display_priorities") val displayPriorities: Map<String, Int> = emptyMap(),
)

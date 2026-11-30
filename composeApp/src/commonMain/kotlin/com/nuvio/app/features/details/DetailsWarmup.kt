package com.nuvio.app.features.details

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Precision
import coil3.memory.MemoryCache
import coil3.size.Size
import com.nuvio.app.core.logging.InAppLogger
import com.nuvio.app.core.poster.CustomPosterFallbackInterceptor
import com.nuvio.app.navigation.DetailRoute
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * Fork: "GTA-style" head start for the details page.
 *
 * - When a details page is opened, its metadata starts loading straight away, before the
 *   native page push and the page's first frame, instead of from the page's first composition.
 * - The poster that was tapped is remembered, so while the details load the page shows that
 *   poster (already in the image cache) behind the loading indicator instead of a black screen.
 */
/**
 * Fork debug: timings for opening a title, written to Settings > Advanced > Debug Logs
 * (category "OpenTiming"). Times are milliseconds since the poster tap.
 */
internal object OpenTiming {
    private var start: TimeMark? = null
    private var title: String = ""

    fun begin(label: String) {
        start = TimeSource.Monotonic.markNow()
        title = label
        InAppLogger.info("OpenTiming", "---- tap $label")
    }

    fun log(event: String) {
        val ms = start?.elapsedNow()?.inWholeMilliseconds
        InAppLogger.info("OpenTiming", if (ms != null) "+${ms}ms $event" else "(no tap) $event")
    }
}

internal object DetailsWarmup {
    private const val MaxPlaceholders = 8
    private val PressWindow = 3.seconds
    private val DoubleTapWindow = 1.seconds

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var backdropJob: Job? = null

    /** Set by poster cards so the backdrop can be prefetched outside composition. */
    internal var imageContext: PlatformContext? = null

    /** The poster picture a card showed: its link and the link it falls back to. */
    internal data class PosterImage(val url: String, val fallbackUrl: String?)

    private var tappedPoster: PosterImage? = null
    private var tappedAt: TimeMark? = null
    private val placeholders = LinkedHashMap<String, PosterImage>()

    private var lastOpenedKey: String? = null
    private var lastOpenedAt: TimeMark? = null

    fun onPosterTapped(imageUrl: String?, fallbackUrl: String? = null) {
        tappedPoster = imageUrl?.takeIf { it.isNotBlank() }?.let {
            PosterImage(it, fallbackUrl?.takeIf { f -> f.isNotBlank() && f != it })
        }
        tappedAt = TimeSource.Monotonic.markNow()
        OpenTiming.begin("poster=${if (tappedPoster != null) "yes" else "none"}")
        tappedPoster?.let { poster ->
            OpenTiming.log("tapped poster ${shortUrl(poster.url)} fallback=${poster.fallbackUrl?.let(::shortUrl) ?: "none"}")
            imageContext?.let { OpenTiming.log("tapped poster cache: ${cacheReport(it, poster)}") }
        }
        // Runs as soon as the main thread has finished the tap and anything else queued on it.
        scope.launch { OpenTiming.log("main thread free again after tap") }
    }

    /** False when the same title was opened a moment ago (a double tap). */
    fun shouldOpen(route: DetailRoute): Boolean {
        val key = key(route.type, route.id)
        val recent = lastOpenedAt?.elapsedNow()?.let { it < DoubleTapWindow } == true
        if (recent && lastOpenedKey == key) {
            OpenTiming.log("ignored second open of $key (double tap)")
            return false
        }
        lastOpenedKey = key
        lastOpenedAt = TimeSource.Monotonic.markNow()
        return true
    }

    fun onNavigate(route: DetailRoute) {
        OpenTiming.log("navigate called ${route.type}:${route.id}")
        val key = key(route.type, route.id)
        val poster = tappedPoster?.takeIf { tappedAt?.elapsedNow()?.let { it < PressWindow } == true }
        tappedPoster = null
        tappedAt = null
        if (poster != null) {
            placeholders.remove(key)
            placeholders[key] = poster
            while (placeholders.size > MaxPlaceholders) placeholders.remove(placeholders.keys.first())
        }
        OpenTiming.log("placeholder ${if (poster != null) "saved" else "MISSING"}; checking saved details")
        val cached = MetaDetailsRepository.peek(route.type, route.id) != null
        OpenTiming.log("detailsCached=$cached; starting details load")
        runCatching { MetaDetailsRepository.load(route.type, route.id) }
            .onFailure { OpenTiming.log("details load threw ${it::class.simpleName}: ${it.message}") }
        OpenTiming.log("details load started, loading=${MetaDetailsRepository.uiState.value.isLoading}")
        prefetchBackdrop(route.type, route.id)
        OpenTiming.log("handing over to the page push")
    }

    /**
     * Download the hero backdrop as soon as the title's details are known, instead of when the
     * page first draws, so the big image is already on the phone when the page appears.
     */
    private fun prefetchBackdrop(type: String, id: String) {
        val context = imageContext ?: run { OpenTiming.log("backdrop prefetch skipped: no image context"); return }
        backdropJob?.cancel()
        backdropJob = scope.launch {
            val meta = withTimeoutOrNull(8.seconds) {
                MetaDetailsRepository.uiState.first { it.meta?.id == id && it.meta?.type == type }.meta
            } ?: run { OpenTiming.log("backdrop prefetch: details never arrived"); return@launch }
            OpenTiming.log("details arrived (repository)")
            val url = (meta.background ?: meta.poster)?.takeIf { it.isNotBlank() }
                ?: run { OpenTiming.log("backdrop prefetch: title has no backdrop"); return@launch }
            OpenTiming.log("backdrop ${shortUrl(url)} cache: ${cacheReport(context, PosterImage(url, null))}")
            runCatching {
                SingletonImageLoader.get(context).enqueue(
                    ImageRequest.Builder(context)
                        .data(url)
                        // Only warm the disk cache; the hero decodes it at its own size.
                        .size(Size(96, 54))
                        .memoryCachePolicy(CachePolicy.DISABLED)
                        .listener(
                            onSuccess = { _, result -> OpenTiming.log("backdrop prefetch done from ${result.dataSource}") },
                            onError = { _, result -> OpenTiming.log("backdrop prefetch FAILED: ${errorText(result.throwable)}") },
                        )
                        .build(),
                )
            }.onFailure { OpenTiming.log("backdrop prefetch threw ${errorText(it)}") }
        }
    }

    fun placeholderPoster(type: String, id: String): PosterImage? = placeholders[key(type, id)]

    /**
     * The same request a poster card makes for this picture (same link, same cache key), so the
     * copy already in memory is reused instead of being fetched again.
     */
    internal fun posterRequest(context: PlatformContext, poster: PosterImage): ImageRequest =
        ImageRequest.Builder(context)
            .data(poster.url)
            .apply {
                poster.fallbackUrl?.let {
                    memoryCacheKeyExtras(mapOf(CustomPosterFallbackInterceptor.FALLBACK_URL_KEY to it))
                }
            }
            .precision(Precision.INEXACT)
            .crossfade(false)
            .build()

    /** Debug: is this picture in the memory cache (and under which key), and on disk? */
    internal fun cacheReport(context: PlatformContext, poster: PosterImage): String = runCatching {
        val loader = SingletonImageLoader.get(context)
        val memory = loader.memoryCache
        val keys = memory?.keys?.filter { it.key == poster.url || it.key.endsWith(poster.url.takeLast(24)) }.orEmpty()
        val wanted = poster.fallbackUrl
            ?.let { MemoryCache.Key(poster.url, mapOf(CustomPosterFallbackInterceptor.FALLBACK_URL_KEY to it)) }
            ?: MemoryCache.Key(poster.url)
        val exact = memory?.get(wanted)
        val memoryText = when {
            memory == null -> "no memory cache"
            exact != null -> "memory=YES ${exact.image.width}x${exact.image.height}"
            keys.isNotEmpty() -> "memory=under other key (${keys.size}, extras=${keys.map { it.extras.keys }})"
            else -> "memory=no"
        }
        val disk = loader.diskCache?.let { cache ->
            cache.openSnapshot(poster.url)?.let { it.close(); "disk=YES" } ?: "disk=no"
        } ?: "no disk cache"
        "$memoryText, $disk"
    }.getOrElse { "cache check failed: ${errorText(it)}" }

    internal fun errorText(error: Throwable?): String =
        if (error == null) "no reason given" else "${error::class.simpleName}: ${error.message?.take(160)}"

    internal fun shortUrl(url: String): String {
        val host = url.substringAfter("://", "").substringBefore('/')
        val scheme = url.substringBefore("://", "?")
        return "$scheme://$host/…${url.takeLast(36)} (len=${url.length})"
    }

    private fun key(type: String, id: String) = "$type:$id"
}

/** Fork: the tapped poster, softly scaled up and darkened, shown while details load. */
@Composable
internal fun DetailsLoadingPlaceholder(type: String, id: String) {
    val context = LocalPlatformContext.current
    val poster = remember(type, id) {
        DetailsWarmup.placeholderPoster(type, id).also {
            OpenTiming.log("loading screen shown, poster ${if (it != null) "found" else "NOT FOUND"}")
            if (it != null) OpenTiming.log("loading-screen poster cache: ${DetailsWarmup.cacheReport(context, it)}")
        }
    } ?: return
    val request = remember(poster, context) { DetailsWarmup.posterRequest(context, poster) }
    Box(modifier = Modifier.fillMaxSize()) {
        AsyncImage(
            model = request,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
            onLoading = { OpenTiming.log("loading-screen poster: loading started") },
            onSuccess = { OpenTiming.log("loading-screen poster drawn from ${it.result.dataSource}") },
            onError = { OpenTiming.log("loading-screen poster FAILED: ${DetailsWarmup.errorText(it.result.throwable)}") },
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.45f),
                        0.6f to Color.Black.copy(alpha = 0.7f),
                        1f to Color.Black.copy(alpha = 0.92f),
                    ),
                ),
        )
    }
}

/**
 * Fork: drawn under the hero backdrop so the top of the page shows the tapped poster (or the
 * title's poster) while the big backdrop image is still loading, instead of black.
 */
@Composable
internal fun DetailsHeroPlaceholder(type: String, id: String, fallbackPoster: String?, modifier: Modifier = Modifier) {
    val context = LocalPlatformContext.current
    val poster = remember(type, id, fallbackPoster) {
        (
            DetailsWarmup.placeholderPoster(type, id)
                ?: fallbackPoster?.takeIf { it.isNotBlank() }?.let { DetailsWarmup.PosterImage(it, null) }
            ).also {
            OpenTiming.log(
                if (it == null) "hero poster: none to show"
                else "hero poster ${DetailsWarmup.shortUrl(it.url)} cache: ${DetailsWarmup.cacheReport(context, it)}",
            )
        }
    } ?: return
    val request = remember(poster, context) { DetailsWarmup.posterRequest(context, poster) }
    AsyncImage(
        model = request,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier.graphicsLayer { alpha = 0.85f },
        onSuccess = { OpenTiming.log("hero poster drawn from ${it.result.dataSource}") },
        onError = { OpenTiming.log("hero poster FAILED: ${DetailsWarmup.errorText(it.result.throwable)}") },
    )
}

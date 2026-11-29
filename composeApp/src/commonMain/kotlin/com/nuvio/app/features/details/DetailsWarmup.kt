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
import coil3.size.Size
import com.nuvio.app.core.logging.InAppLogger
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

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var backdropJob: Job? = null

    /** Set by poster cards so the backdrop can be prefetched outside composition. */
    internal var imageContext: PlatformContext? = null

    private var tappedPosterUrl: String? = null
    private var tappedAt: TimeMark? = null
    private val placeholders = LinkedHashMap<String, String>()

    fun onPosterTapped(imageUrl: String?) {
        tappedPosterUrl = imageUrl?.takeIf { it.isNotBlank() }
        tappedAt = TimeSource.Monotonic.markNow()
        OpenTiming.begin("poster=${if (tappedPosterUrl != null) "yes" else "none"}")
    }

    fun onNavigate(route: DetailRoute) {
        val key = key(route.type, route.id)
        val url = tappedPosterUrl?.takeIf { tappedAt?.elapsedNow()?.let { it < PressWindow } == true }
        tappedPosterUrl = null
        tappedAt = null
        if (url != null) {
            placeholders.remove(key)
            placeholders[key] = url
            while (placeholders.size > MaxPlaceholders) placeholders.remove(placeholders.keys.first())
        }
        val cached = MetaDetailsRepository.peek(route.type, route.id) != null
        OpenTiming.log("navigate ${route.type}:${route.id} placeholder=${if (url != null) "saved" else "MISSING"} detailsCached=$cached")
        runCatching { MetaDetailsRepository.load(route.type, route.id) }
        OpenTiming.log("details load started, loading=${MetaDetailsRepository.uiState.value.isLoading}")
        prefetchBackdrop(route.type, route.id)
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
            val url = (meta.background ?: meta.poster)?.takeIf { it.isNotBlank() } ?: return@launch
            runCatching {
                SingletonImageLoader.get(context).enqueue(
                    ImageRequest.Builder(context)
                        .data(url)
                        // Only warm the disk cache; the hero decodes it at its own size.
                        .size(Size(96, 54))
                        .memoryCachePolicy(CachePolicy.DISABLED)
                        .listener(
                            onSuccess = { _, result -> OpenTiming.log("backdrop prefetch done from ${result.dataSource}") },
                            onError = { _, _ -> OpenTiming.log("backdrop prefetch FAILED") },
                        )
                        .build(),
                )
            }
        }
    }

    fun placeholderPoster(type: String, id: String): String? = placeholders[key(type, id)]

    private fun key(type: String, id: String) = "$type:$id"
}

/** Fork: the tapped poster, softly scaled up and darkened, shown while details load. */
@Composable
internal fun DetailsLoadingPlaceholder(type: String, id: String) {
    val url = remember(type, id) {
        DetailsWarmup.placeholderPoster(type, id).also {
            OpenTiming.log("loading screen shown, poster ${if (it != null) "found" else "NOT FOUND"}")
        }
    } ?: return
    val context = LocalPlatformContext.current
    val request = remember(url, context) {
        ImageRequest.Builder(context)
            .data(url)
            // Small, inexact size so the poster already in the memory cache is reused.
            .size(Size(240, 360))
            .precision(Precision.INEXACT)
            .crossfade(false)
            .build()
    }
    Box(modifier = Modifier.fillMaxSize()) {
        AsyncImage(
            model = request,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
            onSuccess = { OpenTiming.log("loading-screen poster drawn from ${it.result.dataSource}") },
            onError = { OpenTiming.log("loading-screen poster FAILED to load") },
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
    val url = remember(type, id, fallbackPoster) {
        DetailsWarmup.placeholderPoster(type, id) ?: fallbackPoster?.takeIf { it.isNotBlank() }
    } ?: return
    val context = LocalPlatformContext.current
    val request = remember(url, context) {
        ImageRequest.Builder(context)
            .data(url)
            .size(Size(240, 360))
            .precision(Precision.INEXACT)
            .crossfade(false)
            .build()
    }
    AsyncImage(
        model = request,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier.graphicsLayer { alpha = 0.85f },
        onSuccess = { OpenTiming.log("hero poster drawn from ${it.result.dataSource}") },
        onError = { OpenTiming.log("hero poster FAILED to load") },
    )
}

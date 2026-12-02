package com.nuvio.app.features.details

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.PlatformContext
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.size.Precision
import com.nuvio.app.core.poster.CustomPosterFallbackInterceptor
import com.nuvio.app.core.ui.platformPhysicalTopInset
import com.nuvio.app.core.ui.smooth.SmoothnessMode
import com.nuvio.app.features.details.components.DetailHero
import com.nuvio.app.navigation.LocalUseNativeNavigation
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

/**
 * Fork: Vyse-style details page top for phones ("Poster style details page", on by default).
 *
 * The tapped poster sits as a card on a soft, blurred copy of the artwork, with the logo and
 * genres under it. There's no title text: the logo fades in once it has loaded (the poster
 * already shows the title); without a logo the space stays empty. It's built from what the catalog card already showed, so the
 * loading page shows the finished top at once (no spinner), with grey blocks where the rest of
 * the page will go. When the details arrive the real page draws the same top from the same
 * catalog info, so the top doesn't move or change; only the parts below fill in.
 *
 * Debug: Settings > Advanced > Debug Logs, category "OpenTiming" ("poster top ..." lines).
 */

/** Everything the poster-style top shows. */
internal data class PosterTopData(
    val name: String,
    val posterUrl: String?,
    val posterFallbackUrl: String?,
    val backdropUrl: String?,
    val logoUrl: String?,
    val genres: List<String>,
    val type: String = "",
    val id: String = "",
)

/**
 * The catalog's info wins over the details', so the loading page and the finished page show the
 * same pictures. The details fill in only what the catalog didn't have.
 */
internal fun posterTopData(type: String, id: String, meta: MetaDetails?): PosterTopData? {
    val saved = DetailsWarmup.savedPreview(type, id)
    val preview = saved?.meta
    if (preview == null && meta == null) return null
    return PosterTopData(
        name = preview?.name?.takeIf { it.isNotBlank() } ?: meta?.name.orEmpty(),
        posterUrl = saved?.posterUrl ?: meta?.poster?.takeIf { it.isNotBlank() },
        posterFallbackUrl = saved?.posterFallbackUrl,
        backdropUrl = preview?.banner?.takeIf { it.isNotBlank() } ?: meta?.background?.takeIf { it.isNotBlank() },
        logoUrl = preview?.logo?.takeIf { it.isNotBlank() } ?: meta?.logo?.takeIf { it.isNotBlank() },
        genres = preview?.genres?.takeIf { it.isNotEmpty() } ?: meta?.genres.orEmpty(),
        type = type,
        id = id,
    )
}

@Composable
private fun isPhoneWidth(): Boolean {
    val windowInfo = LocalWindowInfo.current
    val density = LocalDensity.current
    val widthDp = with(density) { windowInfo.containerSize.width.toDp() }
    return widthDp < 600.dp
}

/**
 * Fork hook for the loading state. Poster style: draws the finished top from the catalog's info
 * plus grey blocks and returns true (no spinner needed). Otherwise draws the backdrop loading
 * screen and returns false, so the page shows its spinner as before.
 */
@Composable
internal fun DetailsLoadingPage(type: String, id: String): Boolean {
    val data = remember(type, id) { posterTopData(type, id, meta = null) }
    if (!SmoothnessMode.posterDetails || !isPhoneWidth() || data == null) {
        LaunchedEffect(type, id) {
            OpenTiming.log(
                when {
                    !SmoothnessMode.posterDetails -> "style: backdrop (poster style is off)"
                    data == null -> "style: backdrop for loading (no catalog info for this title)"
                    else -> "style: backdrop (iPad or wide screen)"
                },
            )
        }
        DetailsLoadingPlaceholder(type = type, id = id)
        return false
    }
    LaunchedEffect(type, id) {
        OpenTiming.log(
            "poster top on the loading page: poster ${if (data.posterUrl != null) "yes" else "NO"}, " +
                "backdrop ${if (data.backdropUrl != null) "yes" else "NO"}, logo ${if (data.logoUrl != null) "yes" else "not yet (fades in with the details)"}, " +
                "grey blocks shown, no spinner",
        )
    }
    SideEffect { DetailsWarmup.loadingPageShownAt = TimeSource.Monotonic.markNow() }
    val pageColor = rememberPosterPageColor(data.backdropUrl ?: data.posterUrl)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pageColor),
    ) {
        ForkPosterTop(
            data = data,
            gradientColor = pageColor,
            phase = "loading page",
            onHeightChanged = { DetailsWarmup.loadingTopHeights["$type:$id"] = it },
        )
        DetailsSkeleton()
    }
    return true
}

/** The page colour: the same "Dominant colour" blend the details page uses, or the theme background. */
@Composable
private fun rememberPosterPageColor(url: String?): Color {
    val settings by MetaScreenSettingsRepository.uiState.collectAsStateWithLifecycle()
    val dominantEnabled = settings.backgroundMode == MetaScreenBackgroundMode.DominantColor && url != null
    val dominant = com.nuvio.app.core.ui.rememberArtworkDominantColor(url, enabled = dominantEnabled)
    val background = MaterialTheme.colorScheme.background
    return if (dominantEnabled && dominant != null) background.blendWith(dominant, 0.42f) else background
}

private fun Color.blendWith(target: Color, fraction: Float): Color = Color(
    red = red + (target.red - red) * fraction,
    green = green + (target.green - green) * fraction,
    blue = blue + (target.blue - blue) * fraction,
    alpha = alpha + (target.alpha - alpha) * fraction,
)

/**
 * Fork hook for the details page top: same parameters as [DetailHero]. Poster style on phones
 * draws [ForkPosterTop]; otherwise it is exactly Luqman's DetailHero.
 */
@Composable
internal fun ForkDetailHero(
    meta: MetaDetails,
    isTablet: Boolean = false,
    scrollOffset: () -> Int = { 0 },
    stretchPx: () -> Float = { 0f },
    contentMaxWidth: Dp = 560.dp,
    onHeightChanged: (Int) -> Unit = {},
    heroTrailerSourceUrl: String? = null,
    heroTrailerSourceAudioUrl: String? = null,
    heroTrailerReady: Boolean = false,
    heroTrailerPlayWhenReady: () -> Boolean = { false },
    heroTrailerMuted: Boolean = true,
    heroGradientColor: Color? = null,
    cinematicBackground: Boolean = false,
    onBackdropLoaded: (Painter, ImageBitmap?) -> Unit = { _, _ -> },
    onHeroTrailerMuteToggle: () -> Unit = {},
    onHeroTrailerReady: () -> Unit = {},
    onHeroTrailerEnded: () -> Unit = {},
    onHeroTrailerError: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (!SmoothnessMode.posterDetails || isTablet || !isPhoneWidth()) {
        DetailHero(
            meta = meta,
            isTablet = isTablet,
            scrollOffset = scrollOffset,
            stretchPx = stretchPx,
            contentMaxWidth = contentMaxWidth,
            onHeightChanged = onHeightChanged,
            heroTrailerSourceUrl = heroTrailerSourceUrl,
            heroTrailerSourceAudioUrl = heroTrailerSourceAudioUrl,
            heroTrailerReady = heroTrailerReady,
            heroTrailerPlayWhenReady = heroTrailerPlayWhenReady,
            heroTrailerMuted = heroTrailerMuted,
            heroGradientColor = heroGradientColor,
            cinematicBackground = cinematicBackground,
            onBackdropLoaded = onBackdropLoaded,
            onHeroTrailerMuteToggle = onHeroTrailerMuteToggle,
            onHeroTrailerReady = onHeroTrailerReady,
            onHeroTrailerEnded = onHeroTrailerEnded,
            onHeroTrailerError = onHeroTrailerError,
            modifier = modifier,
        )
        return
    }
    val data = remember(meta.type, meta.id, meta.poster, meta.background, meta.logo) {
        posterTopData(meta.type, meta.id, meta)!!
    }
    LaunchedEffect(meta.type, meta.id) {
        val saved = DetailsWarmup.savedPreview(meta.type, meta.id)
        if (saved == null) {
            OpenTiming.log("poster top on the page: no catalog info, using the details' pictures")
        } else {
            val notes = buildList {
                val metaLogo = meta.logo?.takeIf { it.isNotBlank() }
                if (saved.meta.logo.isNullOrBlank() && metaLogo != null) add("logo came from the details (catalog had none)")
                if (!saved.meta.logo.isNullOrBlank() && metaLogo != null && metaLogo != saved.meta.logo) add("kept the catalog logo (details had another)")
                if (saved.posterUrl != null && meta.poster != null && meta.poster != saved.posterUrl) add("kept the tapped poster (details had another)")
            }
            OpenTiming.log("poster top on the page: same catalog pictures as the loading page" + if (notes.isEmpty()) "" else "; " + notes.joinToString("; "))
        }
    }
    ForkPosterTop(
        data = data,
        gradientColor = heroGradientColor ?: MaterialTheme.colorScheme.background,
        phase = "page",
        scrollOffset = scrollOffset,
        onBackdropLoaded = onBackdropLoaded,
        modifier = modifier,
        onHeightChanged = { height ->
            onHeightChanged(height)
            val key = "${meta.type}:${meta.id}"
            DetailsWarmup.loadingTopHeights.remove(key)?.let { loading ->
                OpenTiming.log(
                    if (loading == height) "poster top height same as the loading page ($height px), no jump"
                    else "poster top height CHANGED from $loading to $height px (it will jump)",
                )
            }
        },
    )
}

/** Same request as the catalog card (data + fallback key), so the card's picture is reused. */
internal fun forkPosterRequest(context: PlatformContext, url: String, fallbackUrl: String?): ImageRequest =
    ImageRequest.Builder(context)
        .data(url)
        .apply {
            if (fallbackUrl != null) {
                memoryCacheKeyExtras(mapOf(CustomPosterFallbackInterceptor.FALLBACK_URL_KEY to fallbackUrl))
            }
        }
        .precision(Precision.INEXACT)
        .build()

/**
 * The poster-style top: soft artwork behind (decoded small and stretched, so it's blurry without
 * a live blur), the poster card, then the logo and the genres.
 */
@Composable
private fun ForkPosterTop(
    data: PosterTopData,
    gradientColor: Color,
    phase: String,
    modifier: Modifier = Modifier,
    scrollOffset: () -> Int = { 0 },
    onBackdropLoaded: ((Painter, ImageBitmap?) -> Unit)? = null,
    onHeightChanged: (Int) -> Unit = {},
) {
    val context = LocalPlatformContext.current
    val topPadding = if (LocalUseNativeNavigation.current) {
        platformPhysicalTopInset() + 52.dp
    } else {
        WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 56.dp
    }
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { onHeightChanged(it.height) },
    ) {
        val posterWidth = (maxWidth * 0.52f).coerceIn(160.dp, 240.dp)
        val backgroundUrl = data.backdropUrl ?: data.posterUrl
        Box(
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer { clip = true },
        ) {
            if (backgroundUrl != null) {
                val softRequest = remember(backgroundUrl) {
                    ImageRequest.Builder(context)
                        .data(backgroundUrl)
                        .size(96, 96)
                        .memoryCacheKey("$backgroundUrl#fork-soft")
                        .build()
                }
                AsyncImage(
                    model = softRequest,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            translationY = scrollOffset() * 0.5f
                            scaleX = 1.2f
                            scaleY = 1.2f
                        },
                    onSuccess = { state ->
                        onBackdropLoaded?.invoke(state.painter, null)
                        OpenTiming.log("poster top ($phase): soft background from ${state.result.dataSource}")
                    },
                    onError = { OpenTiming.log("poster top ($phase): soft background FAILED: ${DetailsWarmup.errorText(it.result.throwable)}") },
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to gradientColor.copy(alpha = 0.45f),
                            0.6f to gradientColor.copy(alpha = 0.62f),
                            1f to gradientColor,
                        ),
                    ),
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = topPadding, bottom = 10.dp, start = 18.dp, end = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val shape = RoundedCornerShape(14.dp)
            val density = LocalDensity.current.density
            Box(
                modifier = Modifier
                    .width(posterWidth)
                    .aspectRatio(2f / 3f)
                    // Hidden while the tapped poster glides here (PosterFlight.swift).
                    .graphicsLayer { alpha = if (PosterFlight.pagePosterHidden) 0f else 1f }
                    .onGloballyPositioned { coordinates ->
                        // Where the poster is on screen, for the glide back to the card.
                        val position = coordinates.positionInRoot()
                        PosterFlight.reportPagePoster(
                            androidx.compose.ui.geometry.Rect(
                                left = position.x,
                                top = position.y,
                                right = position.x + coordinates.size.width,
                                bottom = position.y + coordinates.size.height,
                            ),
                            density,
                        )
                    }
                    .shadow(elevation = 24.dp, shape = shape)
                    .clip(shape)
                    .background(Color.White.copy(alpha = 0.06f)),
            ) {
                val posterUrl = data.posterUrl
                if (posterUrl != null) {
                    val request = remember(posterUrl, data.posterFallbackUrl) {
                        forkPosterRequest(context, posterUrl, data.posterFallbackUrl)
                    }
                    AsyncImage(
                        model = request,
                        contentDescription = data.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                        onSuccess = { OpenTiming.log("poster top ($phase): poster from ${it.result.dataSource}") },
                        onError = { OpenTiming.log("poster top ($phase): poster FAILED: ${DetailsWarmup.errorText(it.result.throwable)}") },
                    )
                }
            }
            Spacer(modifier = Modifier.height(18.dp))
            // The logo fades in once loaded; no title text (the poster already shows the title).
            var logoLoaded by remember(data.logoUrl) { mutableStateOf(false) }
            val logoAlpha by animateFloatAsState(
                targetValue = if (logoLoaded) 1f else 0f,
                animationSpec = tween(260),
                label = "fork_poster_top_logo",
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.62f)
                    .height(64.dp),
                contentAlignment = Alignment.Center,
            ) {
                val logoUrl = data.logoUrl
                if (logoUrl != null) {
                    AsyncImage(
                        model = logoUrl,
                        contentDescription = data.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = logoAlpha },
                        onSuccess = {
                            logoLoaded = true
                            OpenTiming.log("poster top ($phase): logo from ${it.result.dataSource}, fading in")
                        },
                        onError = { OpenTiming.log("poster top ($phase): logo FAILED, space left empty") },
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            val genresAlpha by animateFloatAsState(
                targetValue = if (data.genres.isEmpty()) 0f else 1f,
                animationSpec = tween(260),
                label = "fork_poster_top_genres",
            )
            Text(
                text = data.genres.take(3).joinToString(" • "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(20.dp)
                    .graphicsLayer { alpha = genresAlpha },
            )
            // Fork: which of your streaming services have it (fixed height, so nothing jumps).
            if (data.id.isNotBlank() && com.nuvio.app.features.home.ForkHome.enabled) {
                Spacer(modifier = Modifier.height(10.dp))
                com.nuvio.app.features.home.ForkWhereToWatch(
                    type = data.type,
                    id = data.id,
                    name = data.name,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** Grey blocks roughly where the buttons, info and description will appear. */
@Composable
private fun DetailsSkeleton() {
    val transition = rememberInfiniteTransition(label = "fork_details_skeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.07f,
        targetValue = 0.16f,
        animationSpec = infiniteRepeatable(tween(850), RepeatMode.Reverse),
        label = "fork_details_skeleton_alpha",
    )
    val block = Color.White.copy(alpha = alpha)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(block),
        )
        Spacer(modifier = Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
            repeat(4) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(block),
                )
            }
        }
        Spacer(modifier = Modifier.height(22.dp))
        listOf(0.42f, 1f, 0.94f, 0.7f).forEach { fraction ->
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .align(Alignment.Start)
                    .height(12.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(block),
            )
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

/**
 * Fork hook in Luqman's DetailSectionContainer: right after the poster-style loading page (within
 * 1.5 s), each lower section fades in instead of popping over the grey blocks. Sections that
 * appear later (scrolling) are drawn normally.
 */
@Composable
internal fun Modifier.forkSectionReveal(): Modifier {
    val reveal = remember {
        DetailsWarmup.loadingPageShownAt?.elapsedNow()?.let { it < 1500.milliseconds } == true
    }
    if (!reveal) return this
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) { alpha.animateTo(1f, tween(240)) }
    return this.graphicsLayer { this.alpha = alpha.value }
}


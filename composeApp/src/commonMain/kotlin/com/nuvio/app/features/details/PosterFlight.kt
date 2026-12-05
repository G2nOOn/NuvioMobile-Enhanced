package com.nuvio.app.features.details

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import com.nuvio.app.core.logging.InAppLogger
import com.nuvio.app.core.ui.platformPhysicalTopInset
import com.nuvio.app.core.ui.smooth.SmoothnessMode
import com.nuvio.app.navigation.LocalUseNativeNavigation
import kotlin.time.TimeMark
import kotlinx.coroutines.launch
import kotlin.time.TimeSource

/**
 * Fork: where a poster glide starts and ends, in screen points. Built when a poster card is
 * tapped and read by iosApp/PosterFlight.swift when the details page is pushed.
 */
class PosterFlightPlan(
    val cardX: Double,
    val cardY: Double,
    val cardWidth: Double,
    val cardHeight: Double,
    val cardCorner: Double,
    val targetX: Double,
    val targetY: Double,
    val targetWidth: Double,
    val targetHeight: Double,
    val targetCorner: Double,
    /** The tapped card's picture, so the card can be hidden while the poster flies back into it. */
    val cardImageUrl: String,
)

/** How the bottom of the page's full picture melts into the page: its colour and where the fade starts (0-1). */
class PosterFlightMelt(val red: Double, val green: Double, val blue: Double, val start: Double, val strong: Double)

/** A rectangle in screen points. */
class PosterFlightRect(val x: Double, val y: Double, val width: Double, val height: Double)

/** Screen facts needed to work out where the poster lands, read during composition. */
internal class PosterFlightEnv(
    val density: Float,
    val screenWidthDp: Float,
    val topInsetDp: Float?,
)

@Composable
internal fun rememberPosterFlightEnv(): PosterFlightEnv {
    val density = LocalDensity.current
    val widthDp = with(density) { LocalWindowInfo.current.containerSize.width.toDp().value }
    val topInset = if (LocalUseNativeNavigation.current) platformPhysicalTopInset().value else null
    return PosterFlightEnv(density.density, widthDp, topInset)
}

/**
 * Fork: the Vyse-style poster glide (iPhone, poster style). Debug: Settings > Advanced >
 * Debug Logs, category "PosterFlight".
 */
object PosterFlight {
    private const val Tag = "PosterFlight"

    private var pending: PosterFlightPlan? = null
    private val ribbonScope = kotlinx.coroutines.MainScope()
    private var pendingAt: TimeMark? = null

    /** The page's real bottom fade (colour + start), so the flying poster melts into the same colour. */
    private var melt: PosterFlightMelt? = null
    private var meltLogged: String? = null

    internal fun reportMelt(red: Float, green: Float, blue: Float, start: Float, strong: Float) {
        val next = PosterFlightMelt(red.toDouble(), green.toDouble(), blue.toDouble(), start.toDouble(), strong.toDouble())
        val text = "rgb(${(red * 255).toInt()}, ${(green * 255).toInt()}, ${(blue * 255).toInt()}), fade from ${(start * 100).toInt()}%"
        // Logged once per opening (it used to log every frame while the page colour faded).
        if (meltLogged == null) log("page: bottom colour $text")
        meltLogged = text
        melt = next
    }

    /** The page's bottom colour right now, for the landing log line. */
    fun pageMeltText(): String = meltLogged ?: "not drawn yet"

    /** The page's bottom fade, if the page has drawn yet. */
    fun pageMelt(): PosterFlightMelt? = melt

    /** Where the open page's poster card is right now (points), for the glide back. */
    private var pagePoster: PosterFlightRect? = null

    fun log(message: String) {
        InAppLogger.info(Tag, message)
    }

    /** Called on a poster tap with the card's bounds (pixels, in the screen's coordinates). */
    /** While true the page's own poster isn't drawn (the flying copy is on its way there). */
    internal var pagePosterHidden by mutableStateOf(false)
        private set

    /** The card whose picture isn't drawn while the poster flies back into it. */
    internal var hiddenCardImageUrl by mutableStateOf<String?>(null)
        private set

    /** The card being flown: its overlays (the TOP ribbon) hide so they aren't in the photo. */
    internal var flyingCardImageUrl by mutableStateOf<String?>(null)
        private set

    fun clearFlyingCard() {
        flyingCardImageUrl = null
    }

    fun hidePagePoster(hidden: Boolean) {
        pagePosterHidden = hidden
    }

    fun hideCard(imageUrl: String?) {
        hiddenCardImageUrl = imageUrl
    }

    internal fun prepare(cardPx: Rect, env: PosterFlightEnv, cardCorner: Dp, cardImageUrl: String?) {
        pending = null
        pendingAt = null
        if (!SmoothnessMode.posterDetails) return
        env.topInsetDp ?: return // not the iPhone page system
        val d = env.density
        val w = cardPx.width / d
        val h = cardPx.height / d
        when {
            env.screenWidthDp >= 600f -> log("tap: wide screen, normal slide")
            w <= 0f || h < w * 1.2f -> log("tap: not a poster-shaped card (${w.toInt()}x${h.toInt()}), normal slide")
            cardImageUrl.isNullOrBlank() -> log("tap: card has no picture, normal slide")
            else -> {
                // Same layout as ForkPosterTop: the whole poster across the full width, from the top.
                pending = PosterFlightPlan(
                    cardX = (cardPx.left / d).toDouble(),
                    cardY = (cardPx.top / d).toDouble(),
                    cardWidth = w.toDouble(),
                    cardHeight = h.toDouble(),
                    cardCorner = cardCorner.value.toDouble(),
                    targetX = 0.0,
                    targetY = 0.0,
                    targetWidth = env.screenWidthDp.toDouble(),
                    targetHeight = (env.screenWidthDp * 1.5f).toDouble(),
                    targetCorner = 0.0,
                    cardImageUrl = cardImageUrl,
                )
                pendingAt = TimeSource.Monotonic.markNow()
                flyingCardImageUrl = cardImageUrl
                melt = null // the new page reports its own
                meltLogged = null
                DetailsWarmup.prefetchSharpPoster()
                // If the page never opens (the title couldn't be found), show the ribbon again.
                ribbonScope.launch {
                    kotlinx.coroutines.delay(3_000)
                    if (flyingCardImageUrl == cardImageUrl && pending != null) {
                        flyingCardImageUrl = null
                        pending = null
                        log("tap: the page didn't open, glide cancelled")
                    }
                }
                log("tap: card at ${w.toInt()}x${h.toInt()} (${(cardPx.left / d).toInt()}, ${(cardPx.top / d).toInt()}), glide planned")
            }
        }
    }

    /** The plan for the page being pushed now, if the tap was recent enough. Clears it. */
    fun takePending(maxAgeMs: Long): PosterFlightPlan? {
        val plan = pending ?: return null
        val age = pendingAt?.elapsedNow()?.inWholeMilliseconds ?: Long.MAX_VALUE
        pending = null
        pendingAt = null
        if (age > maxAgeMs) {
            flyingCardImageUrl = null
            log("open: tap was ${age} ms ago (slow lookup), normal slide")
            return null
        }
        return plan
    }

    /** A push that isn't a details page: forget any planned glide. */
    fun clear() {
        pending = null
        pendingAt = null
        flyingCardImageUrl = null
    }

    internal fun reportPagePoster(boundsPx: Rect, density: Float) {
        pagePoster = PosterFlightRect(
            x = (boundsPx.left / density).toDouble(),
            y = (boundsPx.top / density).toDouble(),
            width = (boundsPx.width / density).toDouble(),
            height = (boundsPx.height / density).toDouble(),
        )
    }

    /** Where the open page's poster card is now, or null. */
    fun pagePosterRect(): PosterFlightRect? = pagePoster
}

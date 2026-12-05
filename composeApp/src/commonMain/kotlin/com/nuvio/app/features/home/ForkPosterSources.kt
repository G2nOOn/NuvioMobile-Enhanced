package com.nuvio.app.features.home

import com.nuvio.app.core.poster.CustomPosterScreen
import com.nuvio.app.core.poster.CustomPosterUrlRepository
import com.nuvio.app.core.poster.withCustomPosterUrls
import com.nuvio.app.core.ui.smooth.SmoothnessPlatform
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/*
 * Fork: a one-tap poster style in Settings > Enhanced. It just fills (or clears) the app's own
 * "Custom poster source" pattern (Luqman's/Nuvio's CustomPosterUrlRepository), so the choice works
 * everywhere that setting already does, and the For You rows, service pages and Discover use it too.
 *
 * BetterPosters (btttr.cc) needs no key. It takes IMDb ids, and TMDB ids as "movie-123"/"series-123"
 * (Nuvio's resolver switches to those by itself for the TMDB-only titles in the For You rows).
 */
internal enum class ForkPosterSource { Tmdb, BetterPosters, BetterPostersYours, Custom }

internal object ForkPosterSources {
    /** Plain BetterPosters: just the poster, no genre, rating or tags on it. */
    val BetterPostersPattern = ForkBetterPostersLink.patternFor("https://btttr.cc", ForkBetterPostersLink.Plain)

    /** The first version used BetterPosters' default (genre + rating + trend tags). */
    private const val OldDefaultPattern = "https://btttr.cc/poster/imdb/poster-default/{imdb_id}.jpg"

    /** Your own BetterPosters style, from the link you pasted (kept so you can switch back to it). */
    private const val SavedLinkKey = "fork_better_posters_pattern_v1"

    fun savedYours(): String? = runCatching {
        SmoothnessPlatform.loadString(SavedLinkKey)
    }.getOrNull()?.takeIf { it.isNotBlank() }

    fun of(pattern: String): ForkPosterSource = when {
        pattern.isBlank() -> ForkPosterSource.Tmdb
        pattern == BetterPostersPattern -> ForkPosterSource.BetterPosters
        pattern.contains("btttr.cc") -> ForkPosterSource.BetterPostersYours
        else -> ForkPosterSource.Custom
    }

    /** The first build's BetterPosters showed genre + rating; you asked for none: switch once. */
    fun migrate() {
        CustomPosterUrlRepository.ensureLoaded()
        if (CustomPosterUrlRepository.pattern.value == OldDefaultPattern) {
            CustomPosterUrlRepository.setPattern(BetterPostersPattern)
            ForkHome.log("posters: switched the old BetterPosters link (genre + rating) to the plain one")
        }
    }

    /** A pasted btttr.cc link (manifest or poster link). Returns the message to show. */
    fun useLink(input: String): Pair<Boolean, String> {
        return when (val result = ForkBetterPostersLink.read(input)) {
            is ForkBetterPostersLink.Result.Failed -> {
                ForkHome.log("posters: BetterPosters link NOT used: ${result.reason}")
                false to result.reason
            }
            is ForkBetterPostersLink.Result.Ok -> {
                runCatching { SmoothnessPlatform.saveString(SavedLinkKey, result.pattern) }
                CustomPosterUrlRepository.setPattern(result.pattern)
                val style = ForkBetterPostersLink.describe(result.style)
                val same = result.pattern == BetterPostersPattern
                ForkHome.log("posters: using your BetterPosters style ($style)${if (same) ", same as plain BetterPosters" else ""}")
                ForkHome.refreshUi()
                ForkDiscover.refreshPosters()
                true to if (same) "That look is the same as plain BetterPosters (every option off), so it's using that." else "Using your style: $style"
            }
        }
    }

    fun pick(source: ForkPosterSource) {
        when (source) {
            ForkPosterSource.Tmdb -> CustomPosterUrlRepository.clearPattern()
            ForkPosterSource.BetterPosters -> CustomPosterUrlRepository.setPattern(BetterPostersPattern)
            ForkPosterSource.BetterPostersYours -> CustomPosterUrlRepository.setPattern(savedYours() ?: return)
            ForkPosterSource.Custom -> return
        }
        ForkHome.log("posters: now ${source.name} (${CustomPosterUrlRepository.pattern.value.ifBlank { "TMDB" }})")
        ForkHome.refreshUi()
        ForkDiscover.refreshPosters()
    }

    /** Applies the poster style to For You rows and service pages (Home) or Discover (Search). */
    fun apply(items: List<MetaPreview>, screen: CustomPosterScreen): List<MetaPreview> {
        CustomPosterUrlRepository.ensureLoaded()
        val pattern = CustomPosterUrlRepository.patternForScreen(screen)
        if (pattern.isBlank()) return items
        return items.withCustomPosterUrls(pattern)
    }

    /** One line for the log: which style the rows use right now. */
    fun describe(screen: CustomPosterScreen): String {
        val pattern = CustomPosterUrlRepository.patternForScreen(screen)
        return when (of(pattern)) {
            ForkPosterSource.Tmdb -> "TMDB"
            ForkPosterSource.BetterPosters -> "BetterPosters (plain)"
            ForkPosterSource.BetterPostersYours -> "BetterPosters (${ForkBetterPostersLink.describe(ForkBetterPostersLink.styleOf(pattern))})"
            ForkPosterSource.Custom -> "custom link (${pattern.substringAfter("://").substringBefore('/')})"
        }
    }
}

/**
 * Fork: which picture the full-width title page uses when the posters are BetterPosters.
 *  - BetterPosters: the same poster you tapped, at full size (its own title stays, nothing switches).
 *  - TMDB: TMDB's own poster at its biggest size; then the text-free one with the logo, like the
 *    normal posters. Pick whichever looks sharper on your phone.
 */
internal object ForkTitlePicture {
    private const val Key = "fork_title_picture_v1"

    var useTmdb by mutableStateOf(runCatching { SmoothnessPlatform.loadString(Key) }.getOrNull() == "tmdb")
        private set

    fun update(tmdb: Boolean) {
        useTmdb = tmdb
        runCatching { SmoothnessPlatform.saveString(Key, if (tmdb) "tmdb" else "same") }
        ForkHome.log("posters: title page picture now ${if (tmdb) "TMDB (biggest size)" else "the same BetterPoster"}")
    }
}

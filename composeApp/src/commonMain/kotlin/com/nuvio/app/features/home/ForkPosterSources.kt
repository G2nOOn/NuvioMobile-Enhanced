package com.nuvio.app.features.home

import com.nuvio.app.core.poster.CustomPosterScreen
import com.nuvio.app.core.poster.CustomPosterUrlRepository
import com.nuvio.app.core.poster.withCustomPosterUrls

/*
 * Fork: a one-tap poster style in Settings > Enhanced. It just fills (or clears) the app's own
 * "Custom poster source" pattern (Luqman's/Nuvio's CustomPosterUrlRepository), so the choice works
 * everywhere that setting already does, and the For You rows, service pages and Discover use it too.
 *
 * BetterPosters (btttr.cc) needs no key. It takes IMDb ids, and TMDB ids as "movie-123"/"series-123"
 * (Nuvio's resolver switches to those by itself for the TMDB-only titles in the For You rows).
 */
internal enum class ForkPosterSource { Tmdb, BetterPosters, Custom }

internal object ForkPosterSources {
    const val BetterPostersPattern = "https://btttr.cc/poster/imdb/poster-default/{imdb_id}.jpg"

    fun of(pattern: String): ForkPosterSource = when {
        pattern.isBlank() -> ForkPosterSource.Tmdb
        pattern == BetterPostersPattern -> ForkPosterSource.BetterPosters
        else -> ForkPosterSource.Custom
    }

    fun pick(source: ForkPosterSource) {
        when (source) {
            ForkPosterSource.Tmdb -> CustomPosterUrlRepository.clearPattern()
            ForkPosterSource.BetterPosters -> CustomPosterUrlRepository.setPattern(BetterPostersPattern)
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
            ForkPosterSource.BetterPosters -> "BetterPosters"
            ForkPosterSource.Custom -> "custom link (${pattern.substringAfter("://").substringBefore('/')})"
        }
    }
}

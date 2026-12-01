package com.nuvio.app.features.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nuvio.app.core.ui.NuvioShelfSection
import com.nuvio.app.core.ui.rememberPosterCardStyleUiState
import com.nuvio.app.features.home.components.HomeCatalogRowSection
import com.nuvio.app.features.home.components.HomePosterCard
import com.nuvio.app.features.watched.WatchedItem
import com.nuvio.app.features.watching.application.WatchingState
import com.nuvio.app.features.watchprogress.WatchProgressEntry
import kotlinx.coroutines.delay

/** Fork: with "For You" Home on, Home shows its rows and hero instead of the addon ones. */
internal fun HomeUiState.withForkHome(fork: ForkHomeUi): HomeUiState =
    if (!ForkHome.enabled) {
        this
    } else {
        HomeUiState(
            isLoading = fork.loading && fork.rows.isEmpty(),
            heroItems = fork.hero,
            sections = fork.rows.map { it.section },
        )
    }

/** Keeps the "For You" rows fresh: on open, every few hours, and when your history changes. */
@Composable
internal fun ForkHomeRefreshEffect(progress: List<WatchProgressEntry>, watched: List<WatchedItem>) {
    if (!ForkHome.enabled) return
    val seeds = remember(progress, watched) { ForkHome.seedsFrom(progress, watched) }
    LaunchedEffect(seeds.take(3).map { it.id }) {
        // History loads in steps at launch; wait for it to settle.
        delay(1500)
        ForkHome.ensureFresh(seeds)
    }
}

/**
 * Fork: the "For You" Home rows (ForkHome.kt), drawn in place of the addon and collection rows.
 * Normal rows use Home's own row, so cards, badges, the poster lift and the glide all match.
 */
internal fun LazyListScope.forkHomeRows(
    rows: List<ForkHomeRowUi>,
    sectionPadding: Dp,
    watchedKeys: Set<String>,
    fullyWatchedSeriesKeys: Set<String>,
    onPosterClick: ((MetaPreview) -> Unit)?,
    onPosterLongClick: ((MetaPreview) -> Unit)?,
    onCatalogClick: ((HomeCatalogSection) -> Unit)?,
) {
    val open: ((MetaPreview) -> Unit)? = onPosterClick?.let { click -> { meta -> ForkHome.open(meta, click) } }
    rows.forEach { row ->
        item(key = "fork_row_${row.key}", contentType = "fork_${row.style}") {
            when (row.style) {
                ForkHomeRowStyle.Services -> ForkServicesRow(row = row, sectionPadding = sectionPadding)
                ForkHomeRowStyle.Top10 -> ForkTop10Row(
                    row = row,
                    sectionPadding = sectionPadding,
                    watchedKeys = watchedKeys,
                    fullyWatchedSeriesKeys = fullyWatchedSeriesKeys,
                    onPosterClick = open,
                    onPosterLongClick = onPosterLongClick,
                )
                else -> HomeCatalogRowSection(
                    section = row.section,
                    entries = row.section.items,
                    modifier = Modifier.padding(bottom = 12.dp),
                    sectionPadding = sectionPadding,
                    onViewAllClick = if (row.canSeeAll) onCatalogClick?.let { { it(row.section) } } else null,
                    watchedKeys = watchedKeys,
                    fullyWatchedSeriesKeys = fullyWatchedSeriesKeys,
                    onPosterClick = open,
                    onPosterLongClick = onPosterLongClick,
                )
            }
        }
    }
}

/** Big outlined rank numbers tucked behind each poster. */
@Composable
private fun ForkTop10Row(
    row: ForkHomeRowUi,
    sectionPadding: Dp,
    watchedKeys: Set<String>,
    fullyWatchedSeriesKeys: Set<String>,
    onPosterClick: ((MetaPreview) -> Unit)?,
    onPosterLongClick: ((MetaPreview) -> Unit)?,
) {
    val style = rememberPosterCardStyleUiState()
    if (style.catalogLandscapeModeEnabled) {
        // Wide cards leave no room for the numbers: a plain row instead.
        HomeCatalogRowSection(
            section = row.section,
            modifier = Modifier.padding(bottom = 12.dp),
            sectionPadding = sectionPadding,
            watchedKeys = watchedKeys,
            fullyWatchedSeriesKeys = fullyWatchedSeriesKeys,
            onPosterClick = onPosterClick,
            onPosterLongClick = onPosterLongClick,
        )
        return
    }
    val posterHeight = style.heightDp.dp
    val numberSize = posterHeight * 0.62f
    val entries = remember(row.section.items) { row.section.items.withIndex().toList() }
    val numberColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
    NuvioShelfSection(
        title = row.section.title,
        entries = entries,
        modifier = Modifier.padding(bottom = 12.dp),
        headerHorizontalPadding = sectionPadding,
        rowContentPadding = PaddingValues(horizontal = sectionPadding),
        itemSpacing = 6.dp,
        key = { it.value.stableKey() },
    ) { (index, item) ->
        val number = (index + 1).toString()
        val numberWidth = if (number.length > 1) numberSize * 0.98f else numberSize * 0.56f
        Box {
            Text(
                text = number,
                style = TextStyle(
                    fontSize = numberSize.value.sp,
                    lineHeight = numberSize.value.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-4).sp,
                    drawStyle = Stroke(width = 5f, join = StrokeJoin.Round),
                ),
                color = numberColor,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(top = posterHeight - numberSize * 0.86f),
            )
            HomePosterCard(
                item = item,
                modifier = Modifier.padding(start = numberWidth * 0.78f),
                isWatched = WatchingState.isPosterWatched(
                    watchedKeys = watchedKeys,
                    item = item,
                    fullyWatchedSeriesKeys = fullyWatchedSeriesKeys,
                ),
                onClick = onPosterClick?.let { { it(item) } },
                onLongClick = onPosterLongClick?.let { { it(item) } },
            )
        }
    }
}

/** Every streaming service as an app-icon tile. Opens that service's page. */
@Composable
private fun ForkServicesRow(row: ForkHomeRowUi, sectionPadding: Dp) {
    NuvioShelfSection(
        title = row.section.title,
        entries = row.services,
        modifier = Modifier.padding(bottom = 16.dp),
        headerHorizontalPadding = sectionPadding,
        rowContentPadding = PaddingValues(horizontal = sectionPadding),
        itemSpacing = 14.dp,
        key = { it.id },
    ) { service ->
        Column(
            modifier = Modifier
                .width(72.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable { ForkHome.openService(service) },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.08f)),
                contentAlignment = Alignment.Center,
            ) {
                if (service.logo != null) {
                    AsyncImage(
                        model = service.logo,
                        contentDescription = service.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(
                        text = service.name.take(1),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            Text(
                text = service.name,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

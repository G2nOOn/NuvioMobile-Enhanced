package com.nuvio.app.features.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.NuvioModalBottomSheet
import com.nuvio.app.core.ui.NuvioPrimaryButton
import com.nuvio.app.core.ui.dismissNuvioBottomSheet
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.math.roundToInt
import kotlin.time.Clock

/**
 * Fork: the Filters sheet for streaming service pages and their "See all" grids.
 * Type, sort, genres, release year, rating, number of ratings, language and streaming services.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun ForkFilterSheet(
    initial: ForkServiceQuery,
    onApply: (ForkServiceQuery) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var draft by remember(initial) { mutableStateOf(initial.forSheet()) }
    val reset = remember(initial) { ForkServiceQuery(providerId = initial.providerId, region = initial.region) }
    val currentYear = remember { Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).year }
    val accent = MaterialTheme.colorScheme.primary
    val services = remember { ForkHome.allServices }

    fun close(then: () -> Unit) {
        scope.launch { dismissNuvioBottomSheet(sheetState) { then() } }
    }

    NuvioModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, fullHeight = true) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 720.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            // Header
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.width(10.dp))
                Text(
                    "Filters",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "Reset",
                    style = MaterialTheme.typography.titleMedium,
                    color = accent,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { draft = reset }.padding(6.dp),
                )
            }

            Section("Type") {
                Segmented(
                    options = listOf("all" to "All", "movie" to "Movies", "series" to "TV Shows"),
                    selected = draft.type,
                    onSelect = { draft = draft.copy(type = it, originals = if (it == "movie") false else draft.originals) },
                )
            }

            Section("Sort by") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val sortKey = if (draft.gems) "gems" else draft.sort
                    listOf("popular" to "Popular", "newest" to "Newest", "top" to "Top rated", "gems" to "Hidden gems")
                        .forEach { (key, label) ->
                            Pill(label, selected = sortKey == key) {
                                draft = if (key == "gems") draft.copy(gems = true) else draft.copy(sort = key, gems = false)
                            }
                        }
                }
            }

            Section("Genres") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ForkFilterGenres.forEach { genre ->
                        val on = genre.key in draft.genres
                        Pill(genre.label, selected = on) {
                            draft = draft.copy(genres = if (on) draft.genres - genre.key else draft.genres + genre.key)
                        }
                    }
                }
            }

            Section("Release year") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val decade = currentYear / 10 * 10
                    listOf(
                        Triple("This year", currentYear, currentYear),
                        Triple("${decade}s", decade, decade + 9),
                        Triple("${decade - 10}s", decade - 10, decade - 1),
                        Triple("${decade - 20}s", decade - 20, decade - 11),
                        Triple("${decade - 30}s", decade - 30, decade - 21),
                        Triple("Older", null, decade - 31),
                    ).forEach { (label, from, to) ->
                        val on = draft.yearFrom == from && draft.yearTo == to
                        Pill(label, selected = on) {
                            draft = if (on) draft.copy(yearFrom = null, yearTo = null) else draft.copy(yearFrom = from, yearTo = to)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val years = (currentYear + 1 downTo 1920).toList()
                    YearBox("From", draft.yearFrom, years, Modifier.weight(1f)) { draft = draft.copy(yearFrom = it) }
                    Text("to", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 10.dp))
                    YearBox("To", draft.yearTo, years, Modifier.weight(1f)) { draft = draft.copy(yearTo = it) }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Include upcoming releases",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(checked = draft.includeUpcoming, onCheckedChange = { draft = draft.copy(includeUpcoming = it) })
                }
            }

            Section("Rating") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(null to "Any score", 6 to "6+", 7 to "7+", 8 to "8+", 9 to "9+").forEach { (min, label) ->
                        val on = draft.minRating == min && (min != null || draft.maxRating == null)
                        Pill(label, selected = on, star = true) { draft = draft.copy(minRating = min, maxRating = null) }
                    }
                }
                val low = (draft.minRating ?: 0).toFloat()
                val high = (draft.maxRating ?: 10).toFloat()
                RangeSlider(
                    value = low..high,
                    onValueChange = { range ->
                        val a = range.start.roundToInt()
                        val b = range.endInclusive.roundToInt()
                        draft = draft.copy(minRating = a.takeIf { it > 0 }, maxRating = b.takeIf { it < 10 })
                    },
                    valueRange = 0f..10f,
                    steps = 9,
                    modifier = Modifier.padding(top = 6.dp),
                )
                Text(
                    when {
                        draft.minRating == null && draft.maxRating == null -> "Any score"
                        draft.maxRating == null -> "${draft.minRating} and up"
                        else -> "${draft.minRating ?: 0} to ${draft.maxRating}"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Section("Number of ratings") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(null to "Auto", 100 to "100+", 1000 to "1K+", 10000 to "10K+").forEach { (votes, label) ->
                        Pill(label, selected = draft.minVotes == votes) { draft = draft.copy(minVotes = votes) }
                    }
                }
            }

            Section("Original language") {
                val options = listOf<Pair<String?, String>>(null to "Any language", "en" to "English") +
                    ForkLanguages.map { it.code to it.name }
                DropBox(
                    text = options.firstOrNull { it.first == draft.language }?.second ?: "Any language",
                    options = options.map { it.second },
                    modifier = Modifier.fillMaxWidth(),
                ) { index -> draft = draft.copy(language = options[index].first) }
            }

            if (ForkServiceNetworks.containsKey(draft.providerId) && draft.type != "movie") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Only its originals",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(checked = draft.originals, onCheckedChange = { draft = draft.copy(originals = it) })
                }
            }

            if (services.isNotEmpty() && !draft.originals) {
                Section("Streaming on") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val chosen = draft.streamingOn
                        services.forEach { service ->
                            val on = service.id in chosen
                            Pill(service.name, selected = on) {
                                val next = if (on) chosen - service.id else chosen + service.id
                                draft = draft.copy(providers = if (next == listOf(draft.providerId)) null else next)
                            }
                        }
                    }
                    if (draft.streamingOn.isEmpty()) {
                        Text(
                            "None picked: shows titles from anywhere.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
            }

            NuvioPrimaryButton(
                text = "Show results",
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                onClick = {
                    val result = draft
                    ForkHome.log("filters applied: ${result.describe()}")
                    close { onApply(result) }
                },
            )
        }
    }
}

/** Plain words for the debug log. */
internal fun ForkServiceQuery.describe(): String = listOfNotNull(
    "type $type",
    if (gems) "sort gems" else "sort $sort",
    genres.takeIf { it.isNotEmpty() }?.let { "genres ${it.joinToString("|")}" },
    genre?.let { "row genre $it" },
    if (yearFrom != null || yearTo != null) "years ${yearFrom ?: "…"}-${yearTo ?: "…"}" else null,
    "upcoming".takeIf { includeUpcoming },
    if (minRating != null || maxRating != null) "rating ${minRating ?: 0}-${maxRating ?: 10}" else null,
    minVotes?.let { "votes $it+" },
    language?.let { "language $it" },
    "originals".takeIf { originals },
    "on ${streamingOn.joinToString("|").ifEmpty { "any service" }} ($region)",
).joinToString(", ")

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 10.dp),
        )
        content()
    }
}

@Composable
private fun Pill(label: String, selected: Boolean, star: Boolean = false, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    val background = if (selected) Color.White else Color.White.copy(alpha = 0.06f)
    val textColor = if (selected) Color(0xFF111111) else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier
            .clip(shape)
            .background(background)
            .border(1.dp, Color.White.copy(alpha = if (selected) 0f else 0.08f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (star) {
            Icon(Icons.Rounded.Star, contentDescription = null, tint = Color(0xFFFFB020), modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(label, style = MaterialTheme.typography.bodyLarge, color = textColor, fontWeight = if (selected) FontWeight.SemiBold else null)
    }
}

@Composable
private fun Segmented(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, Color.White.copy(alpha = 0.08f), shape)
            .padding(5.dp),
    ) {
        options.forEach { (key, label) ->
            val on = key == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (on) Color.White.copy(alpha = 0.14f) else Color.Transparent)
                    .clickable { onSelect(key) }
                    .padding(vertical = 11.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (on) FontWeight.SemiBold else null,
                )
            }
        }
    }
}

@Composable
private fun YearBox(label: String, value: Int?, years: List<Int>, modifier: Modifier, onSelect: (Int?) -> Unit) {
    DropBox(
        text = value?.toString() ?: label,
        options = listOf("Any") + years.map { it.toString() },
        modifier = modifier,
    ) { index -> onSelect(if (index == 0) null else years[index - 1]) }
}

@Composable
private fun DropBox(text: String, options: List<String>, modifier: Modifier, onSelect: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(Color.White.copy(alpha = 0.05f))
                .border(1.dp, Color.White.copy(alpha = 0.08f), shape)
                .clickable { open = true }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, modifier = Modifier.heightIn(max = 320.dp)) {
            options.forEachIndexed { index, option ->
                DropdownMenuItem(text = { Text(option) }, onClick = { open = false; onSelect(index) })
            }
        }
    }
}

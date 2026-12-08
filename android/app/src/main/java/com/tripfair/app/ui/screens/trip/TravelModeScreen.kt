package com.tripfair.app.ui.screens.trip

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.tripfair.app.R
import com.tripfair.app.data.trips.ItineraryDayDto
import com.tripfair.app.data.trips.ItineraryStopDto
import com.tripfair.app.data.trips.TripVisits
import com.tripfair.app.ui.components.EmptyState
import com.tripfair.app.ui.components.ErrorState
import com.tripfair.app.ui.components.ListCard
import com.tripfair.app.ui.components.LoadingState
import com.tripfair.app.ui.components.PrimaryButton
import com.tripfair.app.ui.components.TopBarTextAction
import com.tripfair.app.ui.components.TripFairChip
import com.tripfair.app.ui.components.TripFairTopBar
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

internal fun initialTravelDay(days: List<ItineraryDayDto>, today: LocalDate): Int =
    days.firstOrNull { it.date >= today.toString() }?.day ?: days.lastOrNull()?.day ?: 0

private fun ItineraryStopDto.visitKey(date: String): String = "${date}_${placeId}"

@Composable
internal fun TravelModeScreen(
    tripId: Int,
    memberId: Int,
    days: List<ItineraryDayDto>,
    visits: TripVisits,
    onBack: () -> Unit,
    onChecklist: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    var dayNumber by rememberSaveable(tripId) { mutableIntStateOf(0) }
    val day = days.firstOrNull { it.day == dayNumber }
        ?: days.firstOrNull { it.day == initialTravelDay(days, LocalDate.now()) }
    var completed by remember(tripId, memberId) { mutableStateOf<Set<String>?>(null) }
    var loadFailed by remember(tripId, memberId) { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<Int?>(null) }
    var retry by remember { mutableIntStateOf(0) }

    LaunchedEffect(tripId, memberId, retry) {
        loadFailed = false
        try {
            visits.visited(tripId, memberId).collect { completed = it }
        } catch (_: IOException) {
            loadFailed = true
        }
    }

    fun update(stop: ItineraryStopDto, date: String, visited: Boolean) {
        scope.launch {
            feedback = null
            try {
                visits.setVisited(tripId, memberId, stop.visitKey(date), visited)
            } catch (_: IOException) {
                feedback = R.string.travel_progress_error
            }
        }
    }

    Scaffold(topBar = {
        TripFairTopBar(title = stringResource(R.string.travel_mode_title), onBack = onBack) {
            TopBarTextAction(text = stringResource(R.string.trip_checklist_title), onClick = onChecklist)
        }
    }) { insets ->
        val checked = completed
        LazyColumn(
            modifier = Modifier.padding(insets).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    days.forEach { option ->
                        TripFairChip(
                            text = stringResource(R.string.itinerary_day_chip, option.day),
                            selected = option.day == day?.day,
                            onClick = { dayNumber = option.day },
                        )
                    }
                }
            }
            when {
                loadFailed -> item {
                    ErrorState(stringResource(R.string.travel_progress_error), onRetry = { retry++ })
                }
                checked == null -> item { LoadingState() }
                day == null -> item { EmptyState(stringResource(R.string.travel_no_stops)) }
                else -> {
                    val stops = day.stops.filter { it.myCost != null }.sortedBy { it.position }
                    val next = stops.firstOrNull { it.visitKey(day.date) !in checked }
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth()
                                .background(colors.primaryContainer, MaterialTheme.shapes.large)
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val title = when {
                                next != null -> R.string.travel_next_stop
                                stops.isNotEmpty() -> R.string.travel_day_complete
                                else -> R.string.travel_no_stops
                            }
                            Text(stringResource(title), style = MaterialTheme.typography.titleMedium, color = colors.onPrimaryContainer)
                            if (next != null) {
                                Text(
                                    text = stringResource(R.string.travel_stop_line, next.time, travelStopName(next)),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = colors.onPrimaryContainer,
                                )
                                next.area?.let { Text(it, color = colors.onPrimaryContainer) }
                                if (next.location != null || !next.name.isNullOrBlank()) {
                                    PrimaryButton(
                                        text = stringResource(R.string.travel_directions),
                                        onClick = {
                                            try {
                                                uriHandler.openUri(directionsUrl(next))
                                            } catch (_: IllegalArgumentException) {
                                                feedback = R.string.travel_directions_error
                                            }
                                        },
                                        height = 48.dp,
                                    )
                                }
                                TextButton(onClick = { update(next, day.date, true) }) {
                                    Text(stringResource(R.string.travel_mark_visited))
                                }
                            }
                        }
                    }
                    feedback?.let { message ->
                        item { Text(stringResource(message), color = colors.error) }
                    }
                    if (stops.isNotEmpty()) {
                        item {
                            Text(
                                text = stringResource(R.string.travel_day_progress, day.day, stops.count { it.visitKey(day.date) in checked }, stops.size),
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                    }
                    items(stops, key = { it.stopId }) { stop ->
                        val visited = stop.visitKey(day.date) in checked
                        ListCard(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = stringResource(R.string.travel_stop_line, stop.time, travelStopName(stop)),
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    Text(
                                        text = stringResource(
                                            when {
                                                visited -> R.string.travel_visited
                                                next?.stopId == stop.stopId -> R.string.travel_next_stop
                                                else -> R.string.travel_upcoming
                                            },
                                        ),
                                        color = colors.onSurfaceVariant,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                                if (visited) {
                                    TextButton(onClick = { update(stop, day.date, false) }) {
                                        Text(stringResource(R.string.travel_undo_visited))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun travelStopName(stop: ItineraryStopDto): String =
    stop.name ?: stringResource(R.string.itinerary_place_fallback)

private fun directionsUrl(stop: ItineraryStopDto): String {
    val destination = stop.location?.let { "${it.lat},${it.lng}" }
        ?: listOfNotNull(stop.name, stop.area).joinToString(", ")
    return Uri.parse("https://www.google.com/maps/dir/").buildUpon()
        .appendQueryParameter("api", "1")
        .appendQueryParameter("destination", destination)
        .appendQueryParameter("dir_action", "navigate")
        .build()
        .toString()
}

package com.tripfair.app.ui.screens.trip

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.annotation.StringRes
import com.tripfair.app.R
import com.tripfair.app.data.trips.ItineraryWarningDto
import com.tripfair.app.ui.AppViewModelProvider
import com.tripfair.app.ui.components.ConfirmDialog
import com.tripfair.app.ui.components.EmptyState
import com.tripfair.app.ui.components.TripFairTopBar
import androidx.compose.material3.TextButton
import com.tripfair.app.data.trips.TripVisits
import com.tripfair.app.ui.components.PrimaryButton

/** Connects [ItineraryViewModel] to the itinerary screen. */
@Composable
fun ItineraryRoute(
    tripId: Int,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onPlace: (placeId: String) -> Unit,
    onPlan: (group: Boolean) -> Unit,
    onChecklist: () -> Unit,
    onTravelMode: (() -> Unit)? = null,
    travelVisits: TripVisits? = null,
    onDeleted: () -> Unit,
    onSettings: () -> Unit,
    viewModel: ItineraryViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    // Again on each return, e.g. after the itinerary was edited.
    LaunchedEffect(tripId) { viewModel.start(tripId) }
    LaunchedEffect(viewModel.deleted) {
        if (viewModel.deleted) onDeleted()
    }
    val itinerary = viewModel.itinerary
    val trip = viewModel.trip
    if (itinerary == null || trip == null) {
        val error = viewModel.error
        TripLoadScaffold(
            title = stringResource(R.string.itinerary_title_short),
            loading = viewModel.loading,
            error = error?.let { tripErrorMessage(it) },
            onRetry = viewModel::load,
            onBack = onBack,
            onPlan = if (error?.code == "ITINERARY_NOT_READY") ({ onPlan(trip?.isGroup == true) }) else null,
        )
        return
    }
    val memberId = trip.me?.memberId
    if (travelVisits != null) {
        if (memberId == null) {
            TripLoadScaffold(
                title = stringResource(R.string.travel_mode_title),
                loading = false,
                error = R.string.travel_progress_error,
                onRetry = viewModel::load,
                onBack = onBack,
            )
            return
        }
        TravelModeScreen(
            tripId = tripId,
            memberId = memberId,
            days = itinerary.days,
            visits = travelVisits,
            onBack = onBack,
            onChecklist = onChecklist,
        )
        return
    }
    ItineraryScreen(
        title = stringResource(R.string.itinerary_title, trip.name ?: trip.city, trip.days),
        days = itineraryDays(itinerary, trip.constraints),
        budget = itinerary.me.budget,
        nights = itinerary.lodging?.nights ?: 0,
        warnings = itinerary.warnings,
        error = viewModel.saveError?.let { tripErrorMessage(it) },
        onBack = onBack,
        onEdit = onEdit,
        onTravelMode = onTravelMode.takeIf { memberId != null },
        onChecklist = onChecklist,
        participationSaving = viewModel.saving,
        onParticipationChange = viewModel::setStopParticipation,
        onPlace = onPlace,
        onSettings = onSettings,
        // Only the owner can delete a trip; members leave from the group screen.
        onDelete = if (trip.isOwner) viewModel::deleteTrip else null,
    )
}

/**
 * "Lộ trình theo ngày": day chips, the route map, your budget and the timeline of the day.
 * "⋮ → Sửa lộ trình" opens the editor; tapping a stop opens its place detail when there is one.
 */
@Composable
fun ItineraryScreen(
    title: String,
    days: List<ItineraryDay>,
    budget: Long,
    nights: Int,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onPlace: (placeId: String) -> Unit,
    warnings: List<ItineraryWarningDto> = emptyList(),
    @StringRes error: Int? = null,
    onDelete: (() -> Unit)? = null,
    onSettings: () -> Unit = {},
    onTravelMode: (() -> Unit)? = null,
    onChecklist: (() -> Unit)? = null,
    participationSaving: Boolean = false,
    onParticipationChange: ((Int, Boolean) -> Unit)? = null,
) {
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    if (confirmDelete && onDelete != null) {
        ConfirmDialog(
            title = stringResource(R.string.trip_delete_title),
            text = stringResource(R.string.trip_delete_text),
            confirmLabel = stringResource(R.string.trip_delete),
            dismissLabel = stringResource(R.string.action_cancel),
            onConfirm = {
                confirmDelete = false
                onDelete()
            },
            onDismiss = { confirmDelete = false },
            confirmColor = MaterialTheme.colorScheme.error,
        )
    }
    var selected by rememberSaveable { mutableIntStateOf(0) }
    val dayIndex = selected.coerceIn(0, days.lastIndex)
    val day = days[dayIndex]
    var mapExpanded by rememberSaveable(day.number) { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TripFairTopBar(title = title, onBack = onBack) {
                ItineraryMenu(onEdit = onEdit, onSettings = onSettings, onDelete = onDelete?.let { { confirmDelete = true } })
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (onTravelMode != null || onChecklist != null) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onTravelMode != null) {
                        PrimaryButton(
                            text = stringResource(R.string.travel_mode_title),
                            onClick = onTravelMode,
                            height = 48.dp,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (onChecklist != null) {
                        TextButton(onClick = onChecklist) {
                            Text(stringResource(R.string.trip_checklist_title))
                        }
                    }
                }
            }
            DayChips(days = days, selected = dayIndex, onSelect = { selected = it })
            DayHeader(day = day)
            TripBudgetCard(days = days, day = day, editing = false, budget = budget, nights = nights)
            if (day.markers.isNotEmpty()) {
                Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                    if (day.markers.isNotEmpty()) {
                        TextButton(onClick = { mapExpanded = !mapExpanded }) {
                            Text(
                                stringResource(
                                    if (mapExpanded) R.string.itinerary_hide_day_map else R.string.itinerary_show_day_map,
                                    day.number,
                                ),
                            )
                        }
                        if (mapExpanded) RouteMap(day = day, onPlace = onPlace)
                    }
                }
            }
            WarningsCard(
                warnings = warnings.filterNot { warning ->
                    warning.code == "PLACE_CLOSED" && warning.placeId != null &&
                        day.stops.any { it.placeId?.toIntOrNull() == warning.placeId }
                },
                day = day.number,
            )
            error?.let {
                Text(
                    text = stringResource(it),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
            Column(
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (day.stops.isEmpty()) EmptyState(text = stringResource(R.string.itinerary_day_empty))
                var total = days.costBefore(dayIndex)
                day.stops.forEach { stop ->
                    total += stop.cost
                    val colors = MaterialTheme.colorScheme
                    val stopId = stop.stopId
                    val placeId = stop.placeId?.toIntOrNull()
                    val mayBeClosed = placeId != null && warnings.any {
                        it.code == "PLACE_CLOSED" && (it.day == null || it.day == day.number) && it.placeId == placeId
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surfaceContainerLow, MaterialTheme.shapes.medium)
                            .padding(12.dp),
                    ) {
                        TimelineRow(
                            stop = stop,
                            runningTotal = stop.runningTotal ?: total,
                            onClick = stop.placeId?.let { id -> { onPlace(id) } },
                        )
                        if (mayBeClosed) {
                            Text(
                                text = stringResource(R.string.itinerary_warning_stop_closed),
                                color = colors.error,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                        if (stopId != null && onParticipationChange != null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = stringResource(
                                        if (stop.skipped) R.string.itinerary_participation_separate
                                        else R.string.itinerary_participation_together,
                                    ),
                                    modifier = Modifier.weight(1f),
                                    color = if (stop.skipped) colors.onSurfaceVariant else colors.primary,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                                TextButton(
                                    enabled = !participationSaving,
                                    onClick = { onParticipationChange(stopId, stop.skipped) },
                                ) {
                                    Text(
                                        stringResource(
                                            if (stop.skipped) R.string.itinerary_join_stop
                                            else R.string.itinerary_skip_stop,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** What the planner flagged for the whole trip or for [day]: closed places, long days, budgets. */
@Composable
private fun WarningsCard(warnings: List<ItineraryWarningDto>, day: Int) {
    val shown = warnings.filter { it.day == null || it.day == day }.distinctBy { it.code }
    if (shown.isEmpty()) return
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth()
            .background(colors.errorContainer, MaterialTheme.shapes.small)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        shown.forEach { warning ->
            val text = when (warning.code) {
                "DAY_TOO_LONG" -> stringResource(R.string.itinerary_warning_day_too_long)
                "PLACE_CLOSED" -> stringResource(R.string.itinerary_warning_place_closed)
                "OVER_BUDGET" -> stringResource(R.string.itinerary_warning_over_budget)
                "MEMBER_OVER_BUDGET" -> stringResource(R.string.itinerary_warning_member_over)
                else -> null
            }
            text?.let { Text(text = it, style = MaterialTheme.typography.bodySmall, color = colors.onErrorContainer) }
        }
    }
}

/** "⋮" button with "Sửa lộ trình" and, for the trip's owner, "Xóa chuyến đi". */
@Composable
private fun ItineraryMenu(onEdit: () -> Unit, onSettings: () -> Unit, onDelete: (() -> Unit)?) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }, modifier = Modifier.size(36.dp)) {
            Icon(
                painter = painterResource(R.drawable.ic_ellipsis),
                contentDescription = stringResource(R.string.cd_itinerary_menu),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .size(20.dp)
                    .rotate(90f),
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(text = stringResource(R.string.itinerary_edit), style = MaterialTheme.typography.bodyLarge) },
                onClick = {
                    expanded = false
                    onEdit()
                },
            )
            DropdownMenuItem(
                text = { Text(text = stringResource(R.string.itinerary_menu_settings), style = MaterialTheme.typography.bodyLarge) },
                onClick = {
                    expanded = false
                    onSettings()
                },
            )
            if (onDelete != null) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = stringResource(R.string.trip_delete),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error,
                        )
                    },
                    onClick = {
                        expanded = false
                        onDelete()
                    },
                )
            }
        }
    }
}

package com.tripfair.app.ui.screens.trip

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tripfair.app.R
import com.tripfair.app.data.trips.CompanionRequest
import com.tripfair.app.data.trips.TripCompanionDto
import com.tripfair.app.data.trips.TripDetailDto
import com.tripfair.app.ui.AppViewModelProvider
import com.tripfair.app.ui.components.ConfirmDialog
import com.tripfair.app.ui.components.ListCard
import com.tripfair.app.ui.components.ListDivider
import com.tripfair.app.ui.components.ListRow
import com.tripfair.app.ui.components.TripFairChip
import com.tripfair.app.ui.components.TripFairTopBar
import com.tripfair.app.ui.components.formatVnd
import com.tripfair.app.ui.sample.SampleTripPlan
import com.tripfair.app.ui.theme.ThemePreviews
import com.tripfair.app.ui.theme.TripFairTheme

private val TRANSPORTS = listOf(
    "MOTORBIKE" to R.string.trip_transport_motorbike,
    "CAR" to R.string.trip_transport_car,
    "WALK" to R.string.trip_transport_walk,
)
private val HUBS = listOf(
    "AIRPORT" to R.string.trip_hub_airport,
    "STATION" to R.string.trip_hub_station,
    "OTHER" to R.string.trip_hub_other,
)
private val AUDIENCES = listOf(
    "ADULT" to R.string.audience_adult,
    "STUDENT" to R.string.audience_student,
    "CHILD" to R.string.audience_child,
    "SENIOR" to R.string.audience_senior,
)
private val GAPS = listOf(0, 15, 30, 45, 60, 90)
private val HHMM = Regex("""^([01]\d|2[0-3]):[0-5]\d$""")

@StringRes
private fun labelOf(options: List<Pair<String, Int>>, value: String?): Int? = options.firstOrNull { it.first == value }?.second

@Composable
fun TripSettingsRoute(
    tripId: Int,
    onBack: () -> Unit,
    onNeeds: () -> Unit,
    onEditBudget: () -> Unit,
    onRemoved: () -> Unit,
    viewModel: TripSettingsViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    LaunchedEffect(tripId) { viewModel.start(tripId) }
    LaunchedEffect(viewModel.removed) {
        if (viewModel.removed) onRemoved()
    }
    val trip = viewModel.trip
    if (trip == null) {
        TripLoadScaffold(
            title = stringResource(R.string.trip_settings_title),
            loading = viewModel.loading,
            error = viewModel.error,
            onRetry = viewModel::load,
            onBack = onBack,
        )
        return
    }
    TripSettingsScreen(
        trip = trip,
        saving = viewModel.saving,
        error = viewModel.error,
        onBack = onBack,
        onNeeds = onNeeds,
        onEditBudget = onEditBudget,
        actions = SettingsActions(
            rename = viewModel::rename,
            transport = viewModel::setTransport,
            times = viewModel::setTimes,
            gap = viewModel::setGap,
            arrival = viewModel::setArrival,
            departure = viewModel::setDeparture,
            audience = viewModel::setAudience,
            saveCompanion = viewModel::saveCompanion,
            removeCompanion = viewModel::removeCompanion,
            remove = viewModel::remove,
        ),
    )
}

/** What the settings screen can change; grouped so the screen's signature stays readable. */
class SettingsActions(
    val rename: (String) -> Unit = {},
    val transport: (String) -> Unit = {},
    val times: (Int, Int) -> Unit = { _, _ -> },
    val gap: (Int) -> Unit = {},
    val arrival: (time: String?, place: String?) -> Unit = { _, _ -> },
    val departure: (time: String?, hub: String?, place: String?) -> Unit = { _, _, _ -> },
    val audience: (String) -> Unit = {},
    val saveCompanion: (id: Int?, CompanionRequest) -> Unit = { _, _ -> },
    val removeCompanion: (Int) -> Unit = {},
    val remove: () -> Unit = {},
)

private enum class SettingsDialog { Name, Transport, Times, Gap, Arrival, Departure, Audience, Remove }

/**
 * "Cài đặt chuyến đi". The owner edits the trip (name, transport, daily window, pause,
 * arrival, departure); everyone sets their ticket audience and companions, opens their
 * needs and budget, and the owner deletes the trip while a member leaves it.
 */
@Composable
fun TripSettingsScreen(
    trip: TripDetailDto,
    saving: Boolean,
    @StringRes error: Int?,
    onBack: () -> Unit,
    onNeeds: () -> Unit,
    onEditBudget: () -> Unit,
    actions: SettingsActions,
) {
    val colors = MaterialTheme.colorScheme
    var dialog by rememberSaveable { mutableStateOf<SettingsDialog?>(null) }
    // Companion being edited; id 0 is a new one.
    var companion by rememberSaveable { mutableStateOf<Int?>(null) }
    val owner = trip.isOwner
    val notSet = stringResource(R.string.settings_not_set)
    val me = trip.me
    val ownerEdit: (SettingsDialog) -> (() -> Unit)? = { which -> if (owner && !saving) ({ dialog = which }) else null }

    Scaffold(topBar = { TripFairTopBar(title = stringResource(R.string.trip_settings_title), onBack = onBack) }) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(if (owner) R.string.settings_owner_note else R.string.settings_member_note),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
            error?.let { Text(text = stringResource(it), style = MaterialTheme.typography.bodySmall, color = colors.error) }

            SectionTitle(R.string.settings_section_trip)
            ListCard {
                if (trip.isGroup) {
                    ListRow(icon = R.drawable.ic_users, title = stringResource(R.string.settings_name), subtitle = trip.name ?: notSet, onClick = ownerEdit(SettingsDialog.Name))
                    ListDivider()
                }
                ListRow(
                    icon = R.drawable.ic_map_pin,
                    title = stringResource(R.string.settings_transport),
                    subtitle = labelOf(TRANSPORTS, trip.transport)?.let { stringResource(it) },
                    onClick = ownerEdit(SettingsDialog.Transport),
                )
                ListDivider()
                ListRow(icon = R.drawable.ic_clock, title = stringResource(R.string.settings_day_window), subtitle = "${trip.dayStart} – ${trip.dayEnd}", onClick = ownerEdit(SettingsDialog.Times))
                ListDivider()
                ListRow(
                    icon = R.drawable.ic_clock,
                    title = stringResource(R.string.settings_gap),
                    subtitle = stringResource(R.string.settings_gap_value, trip.gapMinutes),
                    onClick = ownerEdit(SettingsDialog.Gap),
                )
                ListDivider()
                ListRow(
                    icon = R.drawable.ic_calendar,
                    title = stringResource(R.string.settings_arrival),
                    subtitle = trip.arrivalTime?.let { time ->
                        listOfNotNull(stringResource(R.string.settings_arrival_value, time), trip.arrivalPlace).joinToString(" · ")
                    } ?: notSet,
                    onClick = ownerEdit(SettingsDialog.Arrival),
                )
                ListDivider()
                ListRow(
                    icon = R.drawable.ic_log_out,
                    title = stringResource(R.string.settings_departure),
                    subtitle = trip.departureTime?.let { time ->
                        val hub = labelOf(HUBS, trip.departureHub)?.let { stringResource(it) } ?: ""
                        listOfNotNull(stringResource(R.string.settings_departure_value, time, hub), trip.departurePlace).joinToString(" · ")
                    } ?: notSet,
                    onClick = ownerEdit(SettingsDialog.Departure),
                )
            }

            SectionTitle(R.string.settings_section_plan)
            ListCard {
                ListRow(icon = R.drawable.ic_search, title = stringResource(R.string.needs_title), subtitle = stringResource(R.string.settings_needs_value), onClick = onNeeds)
            }

            SectionTitle(R.string.settings_section_mine)
            ListCard {
                ListRow(
                    icon = R.drawable.ic_wallet,
                    title = stringResource(R.string.settings_budget),
                    subtitle = me?.budget?.let { formatVnd(it) },
                    onClick = onEditBudget,
                )
                ListDivider()
                ListRow(
                    icon = R.drawable.ic_user,
                    title = stringResource(R.string.settings_audience),
                    subtitle = labelOf(AUDIENCES, me?.audience)?.let { stringResource(it) },
                    onClick = if (saving) null else ({ dialog = SettingsDialog.Audience }),
                )
            }
            SectionTitle(R.string.settings_companions)
            Text(text = stringResource(R.string.settings_companions_note), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            ListCard {
                trip.companions.forEach { c ->
                    val bringer = trip.members.firstOrNull { it.memberId == c.memberId }
                    val canEdit = bringer?.isMe == true || owner
                    val details = listOfNotNull(
                        labelOf(AUDIENCES, c.audience)?.let { stringResource(it) },
                        c.age?.toString(),
                        bringer?.takeIf { !it.isMe }?.let { stringResource(R.string.settings_companion_by, it.fullName) },
                    ).joinToString(" · ")
                    ListRow(
                        icon = R.drawable.ic_user_round,
                        title = c.name,
                        subtitle = details,
                        onClick = if (canEdit && !saving) ({ companion = c.id }) else null,
                        trailing = { if (canEdit) com.tripfair.app.ui.components.Chevron() },
                    )
                    ListDivider()
                }
                ListRow(
                    icon = R.drawable.ic_user_plus,
                    title = stringResource(R.string.settings_companion_add),
                    onClick = if (saving) null else ({ companion = 0 }),
                )
            }

            SectionTitle(R.string.settings_section_manage)
            ListCard {
                ListRow(
                    icon = if (owner) R.drawable.ic_x else R.drawable.ic_log_out,
                    title = stringResource(if (owner) R.string.settings_delete else R.string.settings_leave),
                    onClick = if (saving) null else ({ dialog = SettingsDialog.Remove }),
                    iconTint = colors.error,
                    iconBackground = colors.errorContainer,
                    trailing = {},
                )
            }
        }
    }

    when (dialog) {
        SettingsDialog.Name -> TextDialog(
            title = stringResource(R.string.settings_name),
            initial = trip.name.orEmpty(),
            onSave = { actions.rename(it) },
            onDismiss = { dialog = null },
        )
        SettingsDialog.Transport -> ChoiceDialog(R.string.settings_transport, TRANSPORTS, trip.transport, actions.transport) { dialog = null }
        SettingsDialog.Audience -> ChoiceDialog(R.string.settings_audience, AUDIENCES, me?.audience, actions.audience) { dialog = null }
        SettingsDialog.Gap -> ChoiceDialog(
            R.string.settings_gap,
            GAPS.map { it.toString() to 0 },
            trip.gapMinutes.toString(),
            { actions.gap(it.toInt()) },
            label = { stringResource(R.string.settings_gap_value, it.toInt()) },
        ) { dialog = null }
        SettingsDialog.Times -> TripTimesEditorDialog(
            initialStart = trip.dayStart,
            initialEnd = trip.dayEnd,
            onDismiss = { dialog = null },
            onConfirm = { start, end ->
                dialog = null
                actions.times(start, end)
            },
        )
        SettingsDialog.Arrival -> TimePlaceDialog(
            title = stringResource(R.string.settings_arrival),
            time = trip.arrivalTime,
            place = trip.arrivalPlace,
            hub = null,
            onSave = { time, place, _ -> actions.arrival(time, place) },
            onDismiss = { dialog = null },
        )
        SettingsDialog.Departure -> TimePlaceDialog(
            title = stringResource(R.string.settings_departure),
            time = trip.departureTime,
            place = trip.departurePlace,
            hub = trip.departureHub ?: "AIRPORT",
            onSave = { time, place, hub -> actions.departure(time, hub, place) },
            onDismiss = { dialog = null },
        )
        SettingsDialog.Remove -> ConfirmDialog(
            title = stringResource(if (owner) R.string.trip_delete_title else R.string.group_leave_title),
            text = stringResource(if (owner) R.string.trip_delete_text else R.string.group_leave_text),
            confirmLabel = stringResource(if (owner) R.string.settings_delete else R.string.group_leave),
            dismissLabel = stringResource(R.string.action_cancel),
            onConfirm = {
                dialog = null
                actions.remove()
            },
            onDismiss = { dialog = null },
            confirmColor = colors.error,
        )
        null -> Unit
    }
    companion?.let { id ->
        CompanionDialog(
            companion = trip.companions.firstOrNull { it.id == id },
            onSave = { request -> actions.saveCompanion(id.takeIf { it != 0 }, request) },
            onRemove = { actions.removeCompanion(id) },
            onDismiss = { companion = null },
        )
    }
}

@Composable
private fun SectionTitle(@StringRes text: Int) {
    Text(text = stringResource(text), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 6.dp))
}

@Composable
private fun SettingsDialogFrame(
    title: String,
    onDismiss: () -> Unit,
    confirm: (() -> Unit)?,
    extra: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title, style = MaterialTheme.typography.titleMedium) },
        text = content,
        confirmButton = {
            TextButton(onClick = { confirm?.invoke() }, enabled = confirm != null) { Text(stringResource(R.string.settings_save)) }
        },
        dismissButton = {
            extra?.invoke()
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
    )
}

@Composable
private fun ChoiceDialog(
    @StringRes title: Int,
    options: List<Pair<String, Int>>,
    selected: String?,
    onSave: (String) -> Unit,
    label: @Composable (String) -> String = { value -> stringResource(options.first { it.first == value }.second) },
    onDismiss: () -> Unit,
) {
    var choice by rememberSaveable { mutableStateOf(selected) }
    SettingsDialogFrame(
        title = stringResource(title),
        onDismiss = onDismiss,
        confirm = choice?.let { value ->
            {
                onDismiss()
                if (value != selected) onSave(value)
            }
        },
    ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { (value, _) ->
                TripFairChip(text = label(value), selected = choice == value, onClick = { choice = value })
            }
        }
    }
}

@Composable
private fun TextDialog(title: String, initial: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(initial) }
    SettingsDialogFrame(
        title = title,
        onDismiss = onDismiss,
        confirm = if (text.isNotBlank()) ({ onDismiss(); onSave(text) }) else null,
    ) {
        OutlinedTextField(value = text, onValueChange = { text = it.take(100) }, singleLine = true, modifier = Modifier.fillMaxWidth())
    }
}

/** A time ("HH:mm") and an optional place; departures also pick where they leave from. */
@Composable
private fun TimePlaceDialog(
    title: String,
    time: String?,
    place: String?,
    hub: String?,
    onSave: (time: String?, place: String?, hub: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var timeText by rememberSaveable { mutableStateOf(time.orEmpty()) }
    var placeText by rememberSaveable { mutableStateOf(place.orEmpty()) }
    var hubChoice by rememberSaveable { mutableStateOf(hub) }
    val valid = HHMM.matches(timeText)
    SettingsDialogFrame(
        title = title,
        onDismiss = onDismiss,
        confirm = if (valid) ({ onDismiss(); onSave(timeText, placeText, hubChoice) }) else null,
        extra = if (time != null) {
            { TextButton(onClick = { onDismiss(); onSave(null, null, null) }) { Text(stringResource(R.string.settings_clear)) } }
        } else {
            null
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = timeText,
                onValueChange = { new ->
                    val digits = new.filter { it.isDigit() }.take(4)
                    timeText = if (digits.length > 2) "${digits.take(2)}:${digits.drop(2)}" else digits
                },
                label = { Text(stringResource(R.string.settings_time)) },
                placeholder = { Text(stringResource(R.string.trip_time_hint)) },
                isError = timeText.isNotEmpty() && !valid,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = placeText,
                onValueChange = { placeText = it.take(200) },
                label = { Text(stringResource(R.string.settings_place)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (hub != null) {
                Text(text = stringResource(R.string.settings_hub), style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HUBS.forEach { (value, label) ->
                        TripFairChip(text = stringResource(label), selected = hubChoice == value, onClick = { hubChoice = value })
                    }
                }
            }
        }
    }
}

@Composable
private fun CompanionDialog(
    companion: TripCompanionDto?,
    onSave: (CompanionRequest) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(companion?.name.orEmpty()) }
    var audience by rememberSaveable { mutableStateOf(companion?.audience ?: "CHILD") }
    var age by rememberSaveable { mutableStateOf(companion?.age?.toString().orEmpty()) }
    val ageValue = age.toIntOrNull()
    val valid = name.isNotBlank() && (audience != "CHILD" || age.isEmpty() || ageValue in 0..17)
    SettingsDialogFrame(
        title = stringResource(if (companion == null) R.string.settings_companion_add else R.string.settings_companion_edit),
        onDismiss = onDismiss,
        confirm = if (valid) {
            {
                onDismiss()
                onSave(CompanionRequest(name.trim(), audience, ageValue.takeIf { audience == "CHILD" }))
            }
        } else {
            null
        },
        extra = companion?.let {
            { TextButton(onClick = { onDismiss(); onRemove() }) { Text(stringResource(R.string.settings_companion_remove), color = MaterialTheme.colorScheme.error) } }
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(50) },
                label = { Text(stringResource(R.string.settings_companion_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AUDIENCES.forEach { (value, label) ->
                    TripFairChip(text = stringResource(label), selected = audience == value, onClick = { audience = value })
                }
            }
            if (audience == "CHILD") {
                OutlinedTextField(
                    value = age,
                    onValueChange = { age = it.filter(Char::isDigit).take(2) },
                    label = { Text(stringResource(R.string.settings_companion_age)) },
                    isError = age.isNotEmpty() && ageValue !in 0..17,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@ThemePreviews
@Composable
private fun TripSettingsScreenPreview() {
    TripFairTheme {
        TripSettingsScreen(
            trip = SampleTripPlan.trip.copy(
                arrivalTime = "14:00",
                arrivalPlace = "Sân bay Đà Nẵng",
                departureTime = "18:30",
                departureHub = "AIRPORT",
                companions = listOf(TripCompanionDto(1, SampleTripPlan.trip.members.first().memberId, "Bé Na", "CHILD", 6)),
            ),
            saving = false,
            error = null,
            onBack = {},
            onNeeds = {},
            onEditBudget = {},
            actions = SettingsActions(),
        )
    }
}

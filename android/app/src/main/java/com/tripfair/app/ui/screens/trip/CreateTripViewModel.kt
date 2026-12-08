package com.tripfair.app.ui.screens.trip

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tripfair.app.R
import com.tripfair.app.data.network.ApiResult
import com.tripfair.app.data.trips.TripDraft
import com.tripfair.app.data.trips.TripsRepository
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.launch

/** The backend plans at most 14 days after the first one. */
const val MAX_TRIP_DAYS = 15

private val HHMM = Regex("""^([01]\d|2[0-3]):[0-5]\d$""")

/** What the "Tạo chuyến đi" form holds. */
data class CreateTripUiState(
    val group: Boolean = true,
    val city: String = "",
    val startDate: LocalDate? = null,
    val endDate: LocalDate? = null,
    /** Digits only; empty means 0đ. */
    val budget: String = "",
    val suggestLodging: Boolean = true,
    /** MOTORBIKE, CAR or WALK. */
    val transport: String = "MOTORBIKE",
    /** HH:mm as typed; empty means not given. */
    val arrivalTime: String = "",
    val departureTime: String = "",
    /** AIRPORT, STATION or OTHER. */
    val departureHub: String = "AIRPORT",
    /** Interest codes picked under "Sở thích du lịch"; none is fine. */
    val interests: Set<String> = emptySet(),
    @param:StringRes val cityError: Int? = null,
    @param:StringRes val timeError: Int? = null,
    @param:StringRes val datesError: Int? = null,
    @param:StringRes val error: Int? = null,
    val loading: Boolean = false,
)

/** Where "Tạo chuyến đi" goes after its button. */
sealed interface CreateTripNext {
    /** "Cùng nhóm": name the group next. */
    data class NameGroup(val draft: TripDraft) : CreateTripNext

    /** A solo trip was created and wants hotel suggestions. */
    data class ChooseLodging(val tripId: Int) : CreateTripNext

    /** A solo trip was created with "Tự lo chỗ ở": plan it now. */
    data class Plan(val tripId: Int) : CreateTripNext
}

/** "Tạo chuyến đi": checks the form, then names the group or creates a solo trip. */
class CreateTripViewModel(private val trips: TripsRepository) : ViewModel() {
    var state by mutableStateOf(CreateTripUiState())
        private set

    /** Set once the form is done; the screen navigates, then calls [onNavigated]. */
    var next by mutableStateOf<CreateTripNext?>(null)
        private set

    /** Switches between a solo and a group trip. */
    fun onGroupChange(group: Boolean) {
        state = state.copy(group = group, error = null)
    }

    /** Updates the destination city. */
    fun onCityChange(city: String) {
        state = state.copy(city = city, cityError = null, error = null)
    }

    /** Sets the first and last day of the trip. */
    fun onDatesChange(start: LocalDate, end: LocalDate) {
        state = state.copy(startDate = start, endDate = end, datesError = null, error = null)
    }

    /** Updates the budget digits. */
    fun onBudgetChange(digits: String) {
        state = state.copy(budget = digits, error = null)
    }

    /** True to get hotel suggestions, false for "Tự lo chỗ ở". */
    fun onLodgingChange(suggest: Boolean) {
        state = state.copy(suggestLodging = suggest)
    }

    /** Sets the transport mode (MOTORBIKE, CAR or WALK). */
    fun onTransportChange(transport: String) {
        state = state.copy(transport = transport)
    }

    /** Updates the arrival time on the first day (HH:mm as typed). */
    fun onArrivalChange(time: String) {
        state = state.copy(arrivalTime = time, timeError = null)
    }

    /** Updates the departure time on the last day (HH:mm as typed). */
    fun onDepartureChange(time: String) {
        state = state.copy(departureTime = time, timeError = null)
    }

    /** Sets where the user leaves from (AIRPORT, STATION or OTHER). */
    fun onDepartureHubChange(hub: String) {
        state = state.copy(departureHub = hub)
    }

    /** Adds or removes one interest. */
    fun toggleInterest(code: String) {
        val interests = state.interests
        state = state.copy(interests = if (code in interests) interests - code else interests + code)
    }

    /** Call after navigating so the event fires once. */
    fun onNavigated() {
        next = null
    }

    /** Validates the form. A group trip goes on to naming the group; a solo trip is created now. */
    fun submit() {
        if (state.loading) return
        val draft = validDraft() ?: return
        if (state.group) {
            next = CreateTripNext.NameGroup(draft)
            return
        }
        viewModelScope.launch {
            state = state.copy(loading = true, error = null)
            when (val result = trips.create(draft.request(group = false))) {
                is ApiResult.Success -> {
                    val id = result.value.id
                    next = if (draft.wantsHotel(group = false)) CreateTripNext.ChooseLodging(id) else CreateTripNext.Plan(id)
                    state = state.copy(loading = false)
                }
                is ApiResult.Failure -> state = state.copy(loading = false, error = tripErrorMessage(result.error))
            }
        }
    }

    private fun validDraft(): TripDraft? {
        val city = state.city.trim()
        val start = state.startDate
        val end = state.endDate
        val days = if (start != null && end != null) ChronoUnit.DAYS.between(start, end).toInt() + 1 else 0
        val datesError = when {
            start == null || end == null -> R.string.trip_error_dates_missing
            days > MAX_TRIP_DAYS -> R.string.trip_error_dates_too_long
            else -> null
        }
        val cityError = if (city.isEmpty()) R.string.trip_error_city_missing else null
        val arrival = state.arrivalTime.trim()
        val departure = state.departureTime.trim()
        val timeError = if (listOf(arrival, departure).any { it.isNotEmpty() && !HHMM.matches(it) }) {
            R.string.trip_error_time_format
        } else {
            null
        }
        if (cityError != null || datesError != null || timeError != null) {
            state = state.copy(cityError = cityError, datesError = datesError, timeError = timeError)
            return null
        }
        if (start == null || end == null) return null
        return TripDraft(
            city = city,
            startDate = start.toString(),
            endDate = end.toString(),
            days = days,
            budget = state.budget.toLongOrNull() ?: 0L,
            hotel = state.suggestLodging,
            transport = state.transport,
            arrivalTime = arrival.ifEmpty { null },
            departureTime = departure.ifEmpty { null },
            departureHub = state.departureHub,
            interests = state.interests.toList(),
        )
    }
}

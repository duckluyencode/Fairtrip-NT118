package com.tripfair.app.ui.screens.trip

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tripfair.app.data.network.ApiError
import com.tripfair.app.data.network.ApiResult
import com.tripfair.app.data.trips.CreateTripConstraintRequest
import com.tripfair.app.data.trips.DayPlacesDto
import com.tripfair.app.data.trips.ItineraryDto
import com.tripfair.app.data.trips.LodgingOptionDto
import com.tripfair.app.data.trips.PlanPreviewDto
import com.tripfair.app.data.trips.TripDetailDto
import com.tripfair.app.data.trips.TripsRepository
import com.tripfair.app.data.trips.UpdateTripConstraintRequest
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** "Tự lo chỗ ở" in [LodgingViewModel.selected]. */
const val SELF_LODGING = -1

/** "Chọn chỗ ở": the three suggested hotels of a trip, or "Tự lo chỗ ở". */
class LodgingViewModel(private val trips: TripsRepository) : ViewModel() {
    var trip by mutableStateOf<TripDetailDto?>(null)
        private set
    var options by mutableStateOf<List<LodgingOptionDto>>(emptyList())
        private set

    /** When the prices were read, "HH:mm". */
    var fetchedAt by mutableStateOf("")
        private set

    /** The chosen hotel's placeId, or [SELF_LODGING]. */
    var selected by mutableIntStateOf(SELF_LODGING)
        private set
    var loading by mutableStateOf(true)
        private set
    var saving by mutableStateOf(false)
        private set

    @get:StringRes
    var error by mutableStateOf<Int?>(null)
        private set
    var done by mutableStateOf(false)
        private set

    private var tripId = 0

    private var revisit = false

    /** Loads the suggestions the first time the screen shows for [tripId]. */
    fun start(tripId: Int, revisit: Boolean = false) {
        if (this.tripId == tripId) return
        this.tripId = tripId
        this.revisit = revisit
        load()
    }

    /** Fetches the three hotel suggestions. */
    fun load() {
        viewModelScope.launch {
            loading = true
            error = null
            val detail = async { trips.detail(tripId) }
            val hotels = trips.lodgingOptions(tripId, guestsPerRoom = null)
            (detail.await() as? ApiResult.Success)?.let { trip = it.value }
            when (hotels) {
                is ApiResult.Success -> {
                    options = hotels.value
                    fetchedAt = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
                    // Keep the hotel already chosen for the trip; otherwise the balanced one is
                    // the recommended one, as in the design.
                    val chosen = trip?.lodging?.placeId?.takeIf { id -> hotels.value.any { it.placeId == id } }
                    selected = chosen ?: if (revisit) {
                        SELF_LODGING
                    } else {
                        (hotels.value.firstOrNull { it.tag == "BALANCED" } ?: hotels.value.firstOrNull())?.placeId
                            ?: SELF_LODGING
                    }
                }
                // A one-day trip has no night to book: only "Tự lo chỗ ở" is offered.
                is ApiResult.Failure -> if (hotels.error.code != "LODGING_NOT_NEEDED") error = tripErrorMessage(hotels.error)
            }
            loading = false
        }
    }

    /** Picks a hotel, or [SELF_LODGING] for "Tự lo chỗ ở". */
    fun select(placeId: Int) {
        selected = placeId
        error = null
    }

    /** Saves the chosen hotel (none for "Tự lo chỗ ở") with its guests per room. */
    fun confirm() {
        if (saving) return
        viewModelScope.launch {
            saving = true
            error = null
            val hotel = options.firstOrNull { it.placeId == selected }
            when (val result = trips.chooseLodging(tripId, hotel?.placeId, hotel?.guestsPerRoom)) {
                is ApiResult.Success -> done = true
                is ApiResult.Failure -> error = tripErrorMessage(result.error)
            }
            saving = false
        }
    }

    /** Call after navigating so the event fires once. */
    fun onNavigated() {
        done = false
    }
}

/** Number of steps "Đang lập lộ trình" shows. */
const val PLANNING_STEPS = 4

/**
 * "Đang lập lộ trình": asks the backend to plan the trip. The steps on screen advance on a
 * timer while the request runs and wait at the last one until it answers.
 */
class OptimizingViewModel(private val trips: TripsRepository) : ViewModel() {
    var step by mutableIntStateOf(0)
        private set

    var error by mutableStateOf<ApiError?>(null)
        private set

    var done by mutableStateOf(false)
        private set

    var preview by mutableStateOf<PlanPreviewDto?>(null)
        private set

    private var tripId = 0
    private var busy = false
    private var selectedExtras: List<Int>? = null

    fun start(tripId: Int) {
        if (this.tripId == tripId) return
        this.tripId = tripId
        plan()
    }

    fun confirm(addSuggestions: Boolean) {
        val proposal = preview ?: return
        selectedExtras = if (addSuggestions) proposal.suggestions.map { it.placeId } else emptyList()
        preview = null
        plan()
    }

    fun plan() {
        if (busy) return
        busy = true
        error = null
        step = 0
        viewModelScope.launch {
            val ticker = launch {
                while (step < PLANNING_STEPS - 1) {
                    delay(STEP_MILLIS)
                    step++
                }
            }
            try {
                if (selectedExtras == null) {
                    when (val result = trips.previewPlan(tripId)) {
                        is ApiResult.Failure -> {
                            error = result.error
                            return@launch
                        }
                        is ApiResult.Success -> {
                            if (result.value.suggestions.isNotEmpty()) {
                                preview = result.value
                                return@launch
                            }
                            selectedExtras = emptyList()
                        }
                    }
                }
                val result = trips.plan(tripId, selectedExtras.orEmpty())
                ticker.cancel()
                when (result) {
                    is ApiResult.Success -> {
                        step = PLANNING_STEPS
                        delay(STEP_MILLIS / 2)
                        done = true
                    }
                    is ApiResult.Failure -> error = result.error
                }
            } finally {
                ticker.cancel()
                busy = false
            }
        }
    }

    private companion object {
        const val STEP_MILLIS = 600L
    }
}

/** The planned itinerary of a trip, with the trip itself for its title and members. */
class ItineraryViewModel(private val trips: TripsRepository) : ViewModel() {
    /** Saves the daily start and end times of the trip, in minutes after midnight. */
    fun updateTripTimes(dayStartMinute: Int, dayEndMinute: Int) {
        if (saving) return
        viewModelScope.launch {
            saving = true
            saveError = null
            when (val result = trips.updateTimes(tripId, dayStartMinute, dayEndMinute)) {
                is ApiResult.Success -> {
                    trip = result.value
                }
                is ApiResult.Failure -> saveError = result.error
            }
            saving = false
        }
    }
    var trip by mutableStateOf<TripDetailDto?>(null)
        private set
    var itinerary by mutableStateOf<ItineraryDto?>(null)
        private set
    var loading by mutableStateOf(true)
        private set
    var error by mutableStateOf<ApiError?>(null)
        private set

    /** A self-designed itinerary is being saved. */
    var saving by mutableStateOf(false)
        private set
    var saveError by mutableStateOf<ApiError?>(null)
        private set
    var saved by mutableStateOf(false)
        private set

    private var tripId = 0

    fun setStopParticipation(stopId: Int, participates: Boolean) {
        if (saving || tripId == 0) return

        viewModelScope.launch {
            saving = true
            saveError = null
            try {
                when (val result = trips.setStopParticipation(tripId, stopId, participates)) {
                    is ApiResult.Success -> itinerary = result.value
                    is ApiResult.Failure -> saveError = result.error
                }
            } finally {
                saving = false
            }
        }
    }

    /**
     * The days being edited in "Tự thiết kế lộ trình". Kept here, not in the screen, so the
     * draft is still there after picking a place on another screen.
     */
    var editorDays by mutableStateOf<List<ItineraryDay>?>(null)
        private set

    /** The day (index) a picked place goes to. */
    private var addingToDay = 0

    /** Starts the editor draft from [days], unless a draft is already open. */
    fun startEditing(days: List<ItineraryDay>) {
        if (editorDays == null) editorDays = days
    }

    /** Replaces the editor draft. */
    fun onEditorChange(days: List<ItineraryDay>) {
        editorDays = days
    }

    /** Remembers the day a place picked on the search screen will be added to. */
    fun onAddPlaceTo(dayIndex: Int) {
        addingToDay = dayIndex
    }



    /**
     * Adds the picked place at the end of the day chosen with [onAddPlaceTo]. A place can be
     * visited once per trip, so one already in the itinerary is not added again.
     */
    fun addPlace(placeId: Int, name: String, detail: String): Boolean {
        val days = editorDays ?: return false
        if (days.any { day -> day.stops.any { it.placeId == placeId.toString() } }) return false
        val index = addingToDay.coerceIn(0, days.lastIndex)
        val stop = ItineraryStop(
            id = "new-$placeId",
            time = "",
            name = name,
            detail = detail,
            cost = 0,
            placeId = placeId.toString(),
            isNew = true,
            pricePending = true,
        )
        editorDays = days.toMutableList().also { it[index] = it[index].copy(stops = it[index].stops + stop) }
        return true
    }

    /** The trip was deleted; the screen then goes back to the list. */
    var deleted by mutableStateOf(false)
        private set

    /** Deletes the trip; a success sets [deleted]. */
    fun deleteTrip() {
        viewModelScope.launch {
            when (val result = trips.delete(tripId)) {
                is ApiResult.Success -> deleted = true
                is ApiResult.Failure -> saveError = result.error
            }
        }
    }

    /** "Tự thiết kế lộ trình": saves the places of each day in the order given. */
    fun design(days: List<DayPlacesDto>) {
        if (saving) return
        viewModelScope.launch {
            saving = true
            saveError = null
            when (val result = trips.designItinerary(tripId, days)) {
                is ApiResult.Success -> {
                    itinerary = result.value
                    saved = true
                }
                is ApiResult.Failure -> saveError = result.error
            }
            saving = false
        }
    }

    /** Each time the screen shows; what is on screen stays while it reloads. */
    fun start(tripId: Int) {
        this.tripId = tripId
        load()
    }

    /** Fetches the itinerary and the trip together. */
    fun load() {
        viewModelScope.launch {
            loading = itinerary == null
            error = null
            val detail = async { trips.detail(tripId) }
            when (val result = trips.itinerary(tripId)) {
                is ApiResult.Success -> itinerary = result.value
                is ApiResult.Failure -> error = result.error
            }
            (detail.await() as? ApiResult.Success)?.let { trip = it.value }
            loading = false
        }
    }

    /** Adds a fixed activity ("Hoạt động cố định") and refreshes the trip. */
    fun addConstraint(request: CreateTripConstraintRequest) {
        if (saving) return
        viewModelScope.launch {
            saving = true
            saveError = null
            when (val result = trips.addConstraint(tripId, request)) {
                is ApiResult.Success -> {
                    trip = result.value
                }
                is ApiResult.Failure -> saveError = result.error
            }
            saving = false
        }
    }

    /** Changes a fixed activity and refreshes the trip. */
    fun updateConstraint(constraintId: Int, request: UpdateTripConstraintRequest) {
        if (saving) return
        viewModelScope.launch {
            saving = true
            saveError = null
            when (val result = trips.updateConstraint(tripId, constraintId, request)) {
                is ApiResult.Success -> {
                    trip = result.value
                }
                is ApiResult.Failure -> saveError = result.error
            }
            saving = false
        }
    }

    /** Deletes a fixed activity and refreshes the trip. */
    fun removeConstraint(constraintId: Int) {
        if (saving) return
        viewModelScope.launch {
            saving = true
            saveError = null
            when (val result = trips.deleteConstraint(tripId, constraintId)) {
                is ApiResult.Success -> {
                    val detail = trips.detail(tripId)
                    if (detail is ApiResult.Success) {
                        trip = detail.value
                    }
                }
                is ApiResult.Failure -> saveError = result.error
            }
            saving = false
        }
    }
}

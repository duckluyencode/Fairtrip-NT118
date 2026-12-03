package com.tripfair.app.ui.screens.trip

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tripfair.app.data.network.ApiResult
import com.tripfair.app.data.trips.CompanionRequest
import com.tripfair.app.data.trips.TripDetailDto
import com.tripfair.app.data.trips.TripPatch
import com.tripfair.app.data.trips.TripsRepository
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

/**
 * "Cài đặt chuyến đi": the owner changes the trip's setup (each change removes the planned
 * itinerary); every member sets their ticket audience and the people they bring along.
 */
class TripSettingsViewModel(private val trips: TripsRepository) : ViewModel() {
    var trip by mutableStateOf<TripDetailDto?>(null)
        private set
    var loading by mutableStateOf(true)
        private set
    var saving by mutableStateOf(false)
        private set

    @get:StringRes
    var error by mutableStateOf<Int?>(null)
        private set

    /** The trip was deleted, or the member left it. */
    var removed by mutableStateOf(false)
        private set

    private var tripId = 0

    /** Each time the screen shows: the owner may have changed the trip meanwhile. */
    fun start(tripId: Int) {
        this.tripId = tripId
        load()
    }

    fun load() {
        viewModelScope.launch {
            loading = trip == null
            show(trips.detail(tripId))
            loading = false
        }
    }

    fun rename(name: String) {
        val trimmed = name.trim()
        if (trimmed.isNotEmpty()) patch(TripPatch.name(trimmed))
    }

    fun setTransport(mode: String) = patch(TripPatch.transport(mode))

    fun setTimes(dayStartMinute: Int, dayEndMinute: Int) = patch(TripPatch.times(dayStartMinute, dayEndMinute))

    fun setGap(minutes: Int) = patch(TripPatch.gap(minutes))

    /** Null [time] removes the arrival. */
    fun setArrival(time: String?, place: String?) = patch(TripPatch.arrival(time, place))

    /** Null [time] removes the departure. */
    fun setDeparture(time: String?, hub: String?, place: String?) = patch(TripPatch.departure(time, hub, place))

    fun setAudience(audience: String) = save { trips.updateAudience(tripId, audience) }

    fun saveCompanion(id: Int?, request: CompanionRequest) = save {
        if (id == null) trips.addCompanion(tripId, request) else trips.updateCompanion(tripId, id, request)
    }

    fun removeCompanion(id: Int) = save {
        when (val result = trips.removeCompanion(tripId, id)) {
            is ApiResult.Success -> trips.detail(tripId)
            is ApiResult.Failure -> result
        }
    }

    /** The owner deletes the trip; a member leaves it. */
    fun remove() {
        val current = trip ?: return
        if (saving) return
        viewModelScope.launch {
            saving = true
            val result = if (current.isOwner) trips.delete(tripId) else trips.leave(tripId)
            when (result) {
                is ApiResult.Success -> removed = true
                is ApiResult.Failure -> error = tripErrorMessage(result.error)
            }
            saving = false
        }
    }

    private fun patch(body: JsonObject) = save { trips.updateTrip(tripId, body) }

    private fun save(request: suspend () -> ApiResult<TripDetailDto>) {
        if (saving) return
        viewModelScope.launch {
            saving = true
            show(request())
            saving = false
        }
    }

    private fun show(result: ApiResult<TripDetailDto>) {
        when (result) {
            is ApiResult.Success -> {
                trip = result.value
                error = null
            }
            is ApiResult.Failure -> error = tripErrorMessage(result.error)
        }
    }
}

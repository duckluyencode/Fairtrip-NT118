package com.tripfair.app.ui.screens.vote

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tripfair.app.data.network.ApiResult
import com.tripfair.app.data.places.PlaceSummaryDto
import com.tripfair.app.data.trips.NeedCategory
import com.tripfair.app.data.trips.NeedRequest
import com.tripfair.app.data.trips.TripNeedDto
import com.tripfair.app.data.trips.TripsRepository
import com.tripfair.app.ui.screens.trip.tripErrorMessage
import kotlinx.coroutines.launch

/**
 * "Mô tả nhu cầu": each member writes lines like FOOD "bún chả cá"; the app finds places
 * for a line and adds one only when its author taps "Bắt buộc" or "Muốn đi".
 */
class NeedsViewModel(private val trips: TripsRepository) : ViewModel() {
    var needs by mutableStateOf<List<TripNeedDto>?>(null)
        private set
    var loading by mutableStateOf(true)
        private set
    var busy by mutableStateOf(false)
        private set

    @get:StringRes
    var error by mutableStateOf<Int?>(null)
        private set

    var category by mutableStateOf(NeedCategory.SCENIC)
    var text by mutableStateOf("")
    var timeHint by mutableStateOf("")

    /** The need whose places are shown, and those places (null while searching). */
    var openNeedId by mutableStateOf<Int?>(null)
        private set
    var suggestions by mutableStateOf<List<PlaceSummaryDto>?>(null)
        private set

    /** Places confirmed or skipped on this screen; they leave the cards. */
    var handled by mutableStateOf<Set<Int>>(emptySet())
        private set

    private var tripId = 0

    fun start(tripId: Int) {
        this.tripId = tripId
        load()
    }

    fun load() {
        viewModelScope.launch {
            loading = needs == null
            show(trips.needs(tripId))
            loading = false
        }
    }

    val canAdd: Boolean get() = text.isNotBlank() && !busy

    fun add() {
        if (!canAdd) return
        run {
            val result = trips.addNeed(tripId, NeedRequest(category, text.trim(), timeHint.trim().ifEmpty { null }))
            if (result is ApiResult.Success) {
                text = ""
                timeHint = ""
            }
            show(result)
        }
    }

    fun delete(need: TripNeedDto) = run {
        when (val result = trips.deleteNeed(tripId, need.id)) {
            is ApiResult.Success -> {
                needs = needs?.filterNot { it.id == need.id }
                if (openNeedId == need.id) close()
            }
            is ApiResult.Failure -> error = tripErrorMessage(result.error)
        }
    }

    fun open(need: TripNeedDto) {
        if (openNeedId == need.id) return close()
        openNeedId = need.id
        suggestions = null
        run {
            when (val result = trips.needSuggestions(tripId, need.id)) {
                is ApiResult.Success -> suggestions = result.value
                is ApiResult.Failure -> error = tripErrorMessage(result.error)
            }
        }
    }

    fun close() {
        openNeedId = null
        suggestions = null
    }

    /** [priority] is MUST ("Bắt buộc") or WANT ("Muốn đi"). */
    fun pick(place: PlaceSummaryDto, priority: String) {
        val needId = openNeedId ?: return
        run {
            when (val result = trips.pickNeedPlace(tripId, needId, place.id, priority)) {
                is ApiResult.Success -> {
                    handled = handled + place.id
                    error = null
                }
                is ApiResult.Failure -> error = tripErrorMessage(result.error)
            }
        }
    }

    fun skip(place: PlaceSummaryDto) {
        handled = handled + place.id
    }

    private fun run(block: suspend () -> Unit) {
        if (busy) return
        viewModelScope.launch {
            busy = true
            block()
            busy = false
        }
    }

    private fun show(result: ApiResult<List<TripNeedDto>>) {
        when (result) {
            is ApiResult.Success -> {
                needs = result.value
                error = null
            }
            is ApiResult.Failure -> error = tripErrorMessage(result.error)
        }
    }
}

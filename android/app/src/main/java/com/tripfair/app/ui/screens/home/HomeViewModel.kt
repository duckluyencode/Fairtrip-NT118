package com.tripfair.app.ui.screens.home

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tripfair.app.data.network.ApiResult
import com.tripfair.app.data.places.HistoryEntryDto
import com.tripfair.app.data.places.PlaceSummaryDto
import com.tripfair.app.data.places.PlacesRepository
import com.tripfair.app.data.trips.TripSummaryDto
import com.tripfair.app.data.trips.TripsRepository
import com.tripfair.app.ui.screens.explore.loadErrorMessage
import com.tripfair.app.ui.screens.trip.upcoming
import kotlinx.coroutines.launch

/**
 * Places to suggest on the home screen, the user's next trip and last searches. A section
 * with nothing to show is hidden; one that failed to load sets [error].
 */
class HomeViewModel(private val places: PlacesRepository, private val trips: TripsRepository) : ViewModel() {
    var suggestions by mutableStateOf<List<PlaceSummaryDto>>(emptyList())
        private set

    var upcomingTrip by mutableStateOf<TripSummaryDto?>(null)
        private set

    /** The last searches, newest first; null until they are loaded. */
    var recentSearches by mutableStateOf<List<HistoryEntryDto>?>(null)
        private set

    @get:StringRes
    var error by mutableStateOf<Int?>(null)
        private set

    /** Called each time the home screen shows, so a search just made appears. */
    fun loadRecentSearches() {
        viewModelScope.launch {
            when (val result = places.history()) {
                is ApiResult.Success -> recentSearches = result.value.take(RECENT_SEARCHES)
                is ApiResult.Failure -> error = loadErrorMessage(result.error)
            }
        }
    }

    init {
        load()
    }

    fun retry() {
        error = null
        load()
        loadRecentSearches()
    }

    private fun load() {
        viewModelScope.launch {
            // Browsing without text: the catalog in development; Google needs the position.
            when (val result = places.search(query = null, category = null)) {
                is ApiResult.Success -> suggestions = result.value.items
                is ApiResult.Failure -> error = loadErrorMessage(result.error)
            }
        }
        viewModelScope.launch {
            when (val result = trips.list()) {
                is ApiResult.Success -> upcomingTrip = result.value.upcoming()
                is ApiResult.Failure -> error = loadErrorMessage(result.error)
            }
        }
    }
}

/** How many past searches the home screen lists. */
const val RECENT_SEARCHES = 5

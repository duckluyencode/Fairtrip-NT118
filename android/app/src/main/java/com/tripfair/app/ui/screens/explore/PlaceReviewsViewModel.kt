package com.tripfair.app.ui.screens.explore

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tripfair.app.R
import com.tripfair.app.data.network.ApiResult
import com.tripfair.app.data.places.PlaceReviewsDto
import com.tripfair.app.data.places.PlacesRepository
import kotlinx.coroutines.launch

/** What the reviews screen shows: loading, the reviews, or an error to retry. */
data class PlaceReviewsUiState(
    val reviews: PlaceReviewsDto? = null,
    val loading: Boolean = true,
    @param:StringRes val error: Int? = null,
)

/** Google reviews of one place (GET /places/:id/reviews). */
class PlaceReviewsViewModel(private val places: PlacesRepository) : ViewModel() {
    var state by mutableStateOf(PlaceReviewsUiState())
        private set

    private var id: Int? = null

    /** Loads once per screen; [placeId] comes from the route. */
    fun start(placeId: String) {
        if (id != null || state.error != null) return
        val parsed = placeId.toIntOrNull()
        if (parsed == null) {
            state = PlaceReviewsUiState(loading = false, error = R.string.error_place_not_found)
            return
        }
        id = parsed
        load()
    }

    /** Loads the reviews again after an error. */
    fun retry() {
        if (id != null) load()
    }

    private fun load() {
        val placeId = id ?: return
        state = state.copy(loading = true, error = null)
        viewModelScope.launch {
            state = when (val result = places.reviews(placeId)) {
                is ApiResult.Success -> PlaceReviewsUiState(reviews = result.value, loading = false)
                is ApiResult.Failure -> state.copy(loading = false, error = loadErrorMessage(result.error))
            }
        }
    }
}

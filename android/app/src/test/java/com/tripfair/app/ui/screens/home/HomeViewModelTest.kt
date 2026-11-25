package com.tripfair.app.ui.screens.home

import com.tripfair.app.R
import com.tripfair.app.data.network.ApiError
import com.tripfair.app.data.network.ApiResult
import com.tripfair.app.data.places.HistoryEntryDto
import com.tripfair.app.data.places.PageCursor
import com.tripfair.app.data.places.PlaceDetailDto
import com.tripfair.app.data.places.PlacePage
import com.tripfair.app.data.places.PlaceSummaryDto
import com.tripfair.app.data.places.PlacesRepository
import com.tripfair.app.data.places.SuggestionDto
import com.tripfair.app.data.trips.TripSummaryDto
import com.tripfair.app.ui.screens.trip.FakeTrips
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

private class HomePlaces : PlacesRepository {
    var failure: String? = null

    override suspend fun search(query: String?, category: String?, cursor: PageCursor?): ApiResult<PlacePage> =
        failure?.let { ApiResult.Failure(ApiError(it)) }
            ?: ApiResult.Success(PlacePage(listOf(PlaceSummaryDto(1, "GOOGLE", "Place 1", category = "SCENIC")), null))

    override suspend fun history(): ApiResult<List<HistoryEntryDto>> =
        failure?.let { ApiResult.Failure(ApiError(it)) }
            ?: ApiResult.Success(List(8) { HistoryEntryDto(it, "query $it", null, "2026-11-25T00:00:00Z") })

    override suspend fun suggestions(text: String, sessionToken: String?): ApiResult<List<SuggestionDto>> = TODO()
    override suspend fun detail(id: Int, sessionToken: String?): ApiResult<PlaceDetailDto> = TODO()
    override suspend fun deleteHistoryEntry(id: Int): ApiResult<Unit> = TODO()
    override suspend fun clearHistory(): ApiResult<Unit> = TODO()
    override suspend fun favorites(category: String?): ApiResult<List<PlaceSummaryDto>> = TODO()
    override suspend fun setFavorite(id: Int, favorite: Boolean): ApiResult<Unit> = TODO()
}

private class NoTrips : FakeTrips() {
    override suspend fun list(): ApiResult<List<TripSummaryDto>> = ApiResult.Success(emptyList())
}

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    private val places = HomePlaces()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `a failed load shows why, keeps history unknown, and a retry loads everything`() {
        places.failure = "GOOGLE_PLACES_UNAVAILABLE"
        val viewModel = HomeViewModel(places, NoTrips())
        viewModel.loadRecentSearches()
        assertEquals(R.string.error_google_unavailable, viewModel.error)
        // Not an empty list: the screen must not claim there were no searches.
        assertNull(viewModel.recentSearches)

        places.failure = null
        viewModel.retry()

        assertNull(viewModel.error)
        assertEquals(listOf(1), viewModel.suggestions.map { it.id })
        assertEquals(RECENT_SEARCHES, viewModel.recentSearches?.size)
    }
}

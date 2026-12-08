package com.tripfair.app.ui.screens.explore

import com.tripfair.app.R
import com.tripfair.app.data.network.ApiError
import com.tripfair.app.data.network.ApiResult
import com.tripfair.app.data.places.HistoryEntryDto
import com.tripfair.app.data.places.PageCursor
import com.tripfair.app.data.places.PlaceDetailDto
import com.tripfair.app.data.places.PlacePage
import com.tripfair.app.data.places.PlaceReviewDto
import com.tripfair.app.data.places.PlaceReviewsDto
import com.tripfair.app.data.places.PlaceSummaryDto
import com.tripfair.app.data.places.PlacesRepository
import com.tripfair.app.data.places.PriceFeedbackDto
import com.tripfair.app.data.places.SuggestionDto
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

/** Answers reviews for place 1 and fails the first [failures] calls. */
private class ReviewsPlaces(var failures: Int = 0) : PlacesRepository {
    val requested = mutableListOf<Int>()
    val reviews = PlaceReviewsDto(rating = 4.5, ratingCount = 10, items = listOf(PlaceReviewDto("An", rating = 5)))

    override suspend fun reviews(id: Int): ApiResult<PlaceReviewsDto> {
        requested += id
        if (failures > 0) {
            failures--
            return ApiResult.Failure(ApiError(ApiError.NETWORK))
        }
        return ApiResult.Success(reviews)
    }

    override suspend fun search(query: String?, category: String?, cursor: PageCursor?): ApiResult<PlacePage> = TODO()
    override suspend fun suggestions(text: String, sessionToken: String?): ApiResult<List<SuggestionDto>> = TODO()
    override suspend fun detail(id: Int, sessionToken: String?, searchQuery: String?): ApiResult<PlaceDetailDto> = TODO()
    override suspend fun contributePrice(id: Int, amountPerPerson: Long): ApiResult<PriceFeedbackDto> = TODO()
    override suspend fun reportPrice(id: Int, reason: String): ApiResult<PriceFeedbackDto> = TODO()
    override suspend fun history(): ApiResult<List<HistoryEntryDto>> = TODO()
    override suspend fun deleteHistoryEntry(id: Int): ApiResult<Unit> = TODO()
    override suspend fun clearHistory(): ApiResult<Unit> = TODO()
    override suspend fun favorites(category: String?): ApiResult<List<PlaceSummaryDto>> = TODO()
    override suspend fun setFavorite(id: Int, favorite: Boolean): ApiResult<Unit> = TODO()
}

@OptIn(ExperimentalCoroutinesApi::class)
class PlaceReviewsViewModelTest {
    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `loads the reviews once`() {
        val places = ReviewsPlaces()
        val viewModel = PlaceReviewsViewModel(places)
        viewModel.start("1")
        viewModel.start("1")
        assertEquals(places.reviews, viewModel.state.reviews)
        assertEquals(listOf(1), places.requested)
    }

    @Test
    fun `shows an error and loads again on retry`() {
        val places = ReviewsPlaces(failures = 1)
        val viewModel = PlaceReviewsViewModel(places)
        viewModel.start("1")
        assertNull(viewModel.state.reviews)
        assertEquals(R.string.error_network, viewModel.state.error)

        viewModel.retry()
        assertEquals(places.reviews, viewModel.state.reviews)
        assertNull(viewModel.state.error)
    }

    @Test
    fun `rejects an id that is not a number`() {
        val places = ReviewsPlaces()
        val viewModel = PlaceReviewsViewModel(places)
        viewModel.start("abc")
        assertEquals(R.string.error_place_not_found, viewModel.state.error)
        assertEquals(emptyList<Int>(), places.requested)
    }
}

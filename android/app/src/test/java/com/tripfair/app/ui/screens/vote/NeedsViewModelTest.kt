package com.tripfair.app.ui.screens.vote

import com.tripfair.app.data.network.ApiResult
import com.tripfair.app.data.places.PlaceSummaryDto
import com.tripfair.app.data.trips.NeedCategory
import com.tripfair.app.data.trips.NeedRequest
import com.tripfair.app.data.trips.TripNeedDto
import com.tripfair.app.data.trips.VoteOptionListDto
import com.tripfair.app.ui.screens.trip.FakeTrips
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private class NeedTrips : FakeTrips() {
    val list = mutableListOf<TripNeedDto>()
    val picks = mutableListOf<Triple<Int, Int, String>>()
    private val place = PlaceSummaryDto(id = 9, source = "CATALOG", name = "Mì Quảng Bà Mua", category = "FOOD")

    override suspend fun needs(tripId: Int) = ApiResult.Success(list.toList())

    override suspend fun addNeed(tripId: Int, request: NeedRequest): ApiResult<List<TripNeedDto>> {
        list += TripNeedDto(list.size + 1, 1, "Duy Đức", true, request.category, request.text, request.timeHint)
        return ApiResult.Success(list.toList())
    }

    override suspend fun needSuggestions(tripId: Int, needId: Int) = ApiResult.Success(listOf(place))

    override suspend fun pickNeedPlace(tripId: Int, needId: Int, placeId: Int, priority: String): ApiResult<VoteOptionListDto> {
        picks += Triple(needId, placeId, priority)
        return ApiResult.Success(VoteOptionListDto(items = emptyList(), memberCount = 1, ballotsSent = 0))
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class NeedsViewModelTest {
    private val trips = NeedTrips()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `a need is added, searched and a confirmed place leaves the cards`() {
        val viewModel = NeedsViewModel(trips)
        viewModel.start(7)
        viewModel.category = NeedCategory.FOOD
        viewModel.text = "  mì quảng "
        viewModel.timeHint = " "

        viewModel.add()

        val need = viewModel.needs!!.single()
        assertEquals("mì quảng", need.text)
        assertEquals(null, need.timeHint)
        assertEquals("", viewModel.text)

        viewModel.open(need)
        val place = viewModel.suggestions!!.single()
        viewModel.pick(place, "MUST")

        assertEquals(listOf(Triple(1, 9, "MUST")), trips.picks)
        assertTrue(place.id in viewModel.handled)
    }
}

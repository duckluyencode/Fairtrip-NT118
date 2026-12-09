package com.tripfair.app.ui.screens.trip

import com.tripfair.app.R
import com.tripfair.app.data.network.ApiError
import com.tripfair.app.data.network.ApiResult
import com.tripfair.app.data.places.PlaceSummaryDto
import com.tripfair.app.data.trips.CompanionRequest
import com.tripfair.app.data.trips.CreateTripConstraintRequest
import com.tripfair.app.data.trips.CreateTripRequest
import com.tripfair.app.data.trips.CreateExpenseRequest
import com.tripfair.app.data.trips.ExpenseDto
import com.tripfair.app.data.trips.SettlementDto
import com.tripfair.app.data.trips.SettlementTransferDto
import com.tripfair.app.data.trips.DayPlacesDto
import com.tripfair.app.data.trips.ItineraryDto
import com.tripfair.app.data.trips.PlanPreviewDto
import com.tripfair.app.data.trips.LodgingOptionDto
import com.tripfair.app.data.trips.NeedRequest
import com.tripfair.app.data.trips.TripDetailDto
import com.tripfair.app.data.trips.TripNeedDto
import com.tripfair.app.data.trips.TripSummaryDto
import com.tripfair.app.data.trips.TripsRepository
import com.tripfair.app.data.trips.UpdateTripConstraintRequest
import com.tripfair.app.data.trips.VoteCommentDto
import com.tripfair.app.data.trips.VoteOptionListDto
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.JsonObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Creates trips with id 7 and remembers what was asked; the other calls are not used here. */
open class FakeTrips : TripsRepository {
    override suspend fun setStopParticipation(tripId: Int, stopId: Int, participates: Boolean): ApiResult<ItineraryDto> = TODO()
    override suspend fun expenses(tripId: Int): ApiResult<List<ExpenseDto>> = TODO()
    override suspend fun createExpense(tripId: Int, request: CreateExpenseRequest): ApiResult<ExpenseDto> = TODO()
    override suspend fun settlements(tripId: Int): ApiResult<List<SettlementDto>> = TODO()
    override suspend fun settle(tripId: Int, cutoffAt: String): ApiResult<SettlementDto> = TODO()
    override suspend fun markTransferPaid(tripId: Int, settlementId: Int, transferId: Int): ApiResult<SettlementTransferDto> = TODO()

    val created = mutableListOf<CreateTripRequest>()
    var failure: String? = null

    override suspend fun create(request: CreateTripRequest): ApiResult<TripDetailDto> {
        created += request
        failure?.let { return ApiResult.Failure(ApiError(it)) }
        return ApiResult.Success(
            TripDetailDto(7, request.type, request.name, request.city, request.startDate, request.endDate, 3, "DRAFT", myRole = "OWNER", lodgingMode = request.lodging ?: "SELF"),
        )
    }

    override suspend fun list(): ApiResult<List<TripSummaryDto>> = TODO()
    override suspend fun join(inviteCode: String, budget: Long, interests: List<String>): ApiResult<TripDetailDto> = TODO()
    override suspend fun detail(tripId: Int): ApiResult<TripDetailDto> = TODO()
    override suspend fun updateMe(tripId: Int, budget: Long?, interests: List<String>?): ApiResult<TripDetailDto> = TODO()
    override suspend fun renewInviteCode(tripId: Int): ApiResult<TripDetailDto> = TODO()
    override suspend fun updateTimes(tripId: Int, dayStartMinute: Int, dayEndMinute: Int): ApiResult<TripDetailDto> = TODO()
    override suspend fun updateTrip(tripId: Int, patch: JsonObject): ApiResult<TripDetailDto> = TODO()
    override suspend fun updateAudience(tripId: Int, audience: String): ApiResult<TripDetailDto> = TODO()
    override suspend fun addCompanion(tripId: Int, request: CompanionRequest): ApiResult<TripDetailDto> = TODO()
    override suspend fun updateCompanion(tripId: Int, companionId: Int, request: CompanionRequest): ApiResult<TripDetailDto> = TODO()
    override suspend fun removeCompanion(tripId: Int, companionId: Int): ApiResult<Unit> = TODO()
    val removed = mutableListOf<String>()

    override suspend fun leave(tripId: Int): ApiResult<Unit> {
        removed += "leave $tripId"
        return ApiResult.Success(Unit)
    }

    override suspend fun delete(tripId: Int): ApiResult<Unit> {
        removed += "delete $tripId"
        return ApiResult.Success(Unit)
    }

    override suspend fun lodgingOptions(tripId: Int, guestsPerRoom: Int?): ApiResult<List<LodgingOptionDto>> = TODO()
    override suspend fun chooseLodging(tripId: Int, placeId: Int?, guestsPerRoom: Int?): ApiResult<TripDetailDto> = TODO()
    override suspend fun options(tripId: Int): ApiResult<VoteOptionListDto> = TODO()
    override suspend fun addOption(tripId: Int, placeId: Int): ApiResult<VoteOptionListDto> = TODO()
    override suspend fun setVote(tripId: Int, optionId: Int, choice: String): ApiResult<VoteOptionListDto> = TODO()
    override suspend fun openVoting(tripId: Int, deadline: String?): ApiResult<VoteOptionListDto> = TODO()
    override suspend fun comments(tripId: Int, optionId: Int): ApiResult<List<VoteCommentDto>> = TODO()
    override suspend fun addComment(tripId: Int, optionId: Int, text: String): ApiResult<List<VoteCommentDto>> = TODO()
    override suspend fun suggestOptions(tripId: Int): ApiResult<VoteOptionListDto> = TODO()
    override suspend fun needs(tripId: Int): ApiResult<List<TripNeedDto>> = TODO()
    override suspend fun addNeed(tripId: Int, request: NeedRequest): ApiResult<List<TripNeedDto>> = TODO()
    override suspend fun deleteNeed(tripId: Int, needId: Int): ApiResult<Unit> = TODO()
    override suspend fun needSuggestions(tripId: Int, needId: Int): ApiResult<List<PlaceSummaryDto>> = TODO()
    override suspend fun pickNeedPlace(tripId: Int, needId: Int, placeId: Int, priority: String): ApiResult<VoteOptionListDto> = TODO()
    override suspend fun sendBallot(tripId: Int): ApiResult<VoteOptionListDto> = TODO()
    override suspend fun plan(tripId: Int, extraPlaceIds: List<Int>): ApiResult<ItineraryDto> = TODO()
    override suspend fun previewPlan(tripId: Int): ApiResult<PlanPreviewDto> = TODO()
    override suspend fun itinerary(tripId: Int): ApiResult<ItineraryDto> = TODO()
    override suspend fun designItinerary(tripId: Int, days: List<DayPlacesDto>): ApiResult<ItineraryDto> = TODO()

    override suspend fun addConstraint(tripId: Int, request: CreateTripConstraintRequest): ApiResult<TripDetailDto> = TODO()
    override suspend fun updateConstraint(tripId: Int, constraintId: Int, request: UpdateTripConstraintRequest): ApiResult<TripDetailDto> = TODO()
    override suspend fun deleteConstraint(tripId: Int, constraintId: Int): ApiResult<Unit> = TODO()
}

@OptIn(ExperimentalCoroutinesApi::class)
class CreateTripViewModelTest {
    private val trips = FakeTrips()
    private val viewModel by lazy { CreateTripViewModel(trips) }
    private val start = LocalDate.of(2026, 12, 12)

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `the destination and the dates are required`() {
        viewModel.submit()

        assertEquals(R.string.trip_error_city_missing, viewModel.state.cityError)
        assertEquals(R.string.trip_error_dates_missing, viewModel.state.datesError)
        assertTrue(trips.created.isEmpty())
    }

    @Test
    fun `a trip longer than 15 days is refused before asking the backend`() {
        viewModel.onCityChange("Đà Nẵng")
        viewModel.onDatesChange(start, start.plusDays(15))

        viewModel.submit()

        assertEquals(R.string.trip_error_dates_too_long, viewModel.state.datesError)
    }

    @Test
    fun `arrival and departure times must be HH-mm and travel with the draft`() {
        viewModel.onCityChange("Đà Nẵng")
        viewModel.onDatesChange(start, start.plusDays(2))
        viewModel.onArrivalChange("25:00")
        viewModel.submit()
        assertEquals(R.string.trip_error_time_format, viewModel.state.timeError)

        viewModel.onArrivalChange("14:00")
        viewModel.onDepartureChange("18:30")
        viewModel.onDepartureHubChange("STATION")
        viewModel.onTransportChange("CAR")
        viewModel.submit()

        val request = (viewModel.next as CreateTripNext.NameGroup).draft.request(group = true, name = "Nhóm")
        assertEquals("14:00", request.arrivalTime)
        assertEquals("18:30", request.departureTime)
        assertEquals("STATION", request.departureHub)
        assertEquals("CAR", request.transport)
    }

    @Test
    fun `a group goes on to naming it without creating anything yet`() {
        viewModel.onCityChange(" Đà Nẵng ")
        viewModel.onDatesChange(start, start.plusDays(2))
        viewModel.onBudgetChange("2500000")

        viewModel.submit()

        val next = viewModel.next as CreateTripNext.NameGroup
        assertEquals("Đà Nẵng", next.draft.city)
        assertEquals(3, next.draft.days)
        assertTrue(trips.created.isEmpty())
    }

    @Test
    fun `a solo trip is created, then goes to lodging or straight to planning`() {
        viewModel.onGroupChange(false)
        viewModel.onCityChange("Đà Nẵng")
        viewModel.onDatesChange(start, start.plusDays(2))
        viewModel.onBudgetChange("2500000")
        viewModel.submit()
        assertEquals(CreateTripNext.ChooseLodging(7), viewModel.next)

        viewModel.onNavigated()
        viewModel.onBudgetChange("")
        viewModel.submit()

        assertEquals(CreateTripNext.Plan(7), viewModel.next)
        assertEquals(listOf("HOTEL", "SELF"), trips.created.map { it.lodging })
        assertEquals(0L, trips.created.last().budget)
    }

    @Test
    fun `picked interests are sent with the trip, and picking one again removes it`() {
        viewModel.onGroupChange(false)
        viewModel.onCityChange("Đà Nẵng")
        viewModel.onDatesChange(start, start)
        viewModel.toggleInterest("FUN")
        viewModel.toggleInterest("RELAX")
        viewModel.toggleInterest("FUN")

        viewModel.submit()

        assertEquals(listOf("RELAX"), trips.created.single().interests)
    }

    @Test
    fun `a refused trip shows why and stays on the form`() {
        trips.failure = ApiError.NETWORK
        viewModel.onGroupChange(false)
        viewModel.onCityChange("Đà Nẵng")
        viewModel.onDatesChange(start, start)

        viewModel.submit()

        assertNull(viewModel.next)
        assertEquals(R.string.error_network, viewModel.state.error)
    }

    @Test
    fun `home shows the next trip to start, else the latest one`() {
        fun trip(id: Int, start: String, end: String) = TripSummaryDto(id, "SOLO", null, "Huế", start, end, 1, "DRAFT", 1, "OWNER")
        val today = LocalDate.of(2026, 12, 10)
        val past = trip(1, "2026-11-01", "2026-11-02")
        val ongoing = trip(2, "2026-12-09", "2026-12-11")
        val later = trip(3, "2026-12-20", "2026-12-21")

        assertEquals(2, listOf(later, past, ongoing).upcoming(today)?.id)
        assertEquals(1, listOf(past).upcoming(today)?.id)
    }
}

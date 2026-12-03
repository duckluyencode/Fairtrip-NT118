package com.tripfair.app.ui.screens.trip

import com.tripfair.app.data.network.ApiResult
import com.tripfair.app.data.trips.CompanionRequest
import com.tripfair.app.data.trips.TripCompanionDto
import com.tripfair.app.data.trips.TripDetailDto
import com.tripfair.app.data.trips.TripMemberDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.JsonObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private class SettingsTrips(owner: Boolean) : FakeTrips() {
    var trip = TripDetailDto(
        7, "GROUP", "Nhóm Huế", "Huế", "2026-12-12", "2026-12-14", 3, "DRAFT",
        myRole = if (owner) "OWNER" else "MEMBER",
        lodgingMode = "SELF",
        members = listOf(TripMemberDto(3, "Duy Đức", if (owner) "OWNER" else "MEMBER", isMe = true)),
    )
    val patches = mutableListOf<JsonObject>()

    override suspend fun detail(tripId: Int): ApiResult<TripDetailDto> = ApiResult.Success(trip)

    override suspend fun updateTrip(tripId: Int, patch: JsonObject): ApiResult<TripDetailDto> {
        patches += patch
        return ApiResult.Success(trip)
    }

    override suspend fun addCompanion(tripId: Int, request: CompanionRequest): ApiResult<TripDetailDto> {
        trip = trip.copy(companions = trip.companions + TripCompanionDto(trip.companions.size + 1, 3, request.name, request.audience, request.age))
        return ApiResult.Success(trip)
    }

    override suspend fun removeCompanion(tripId: Int, companionId: Int): ApiResult<Unit> {
        trip = trip.copy(companions = trip.companions.filterNot { it.id == companionId })
        return ApiResult.Success(Unit)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class TripSettingsViewModelTest {
    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `changes are sent as patches of the trip`() {
        val trips = SettingsTrips(owner = true)
        val viewModel = TripSettingsViewModel(trips)
        viewModel.start(7)

        viewModel.setTimes(9 * 60, 20 * 60)
        viewModel.rename("  ")
        viewModel.setArrival(null, null)

        assertEquals(
            listOf("""{"dayStart":"09:00","dayEnd":"20:00"}""", """{"arrivalTime":null,"arrivalPlace":null}"""),
            trips.patches.map { it.toString() },
        )
    }

    @Test
    fun `a companion is added and removed`() {
        val trips = SettingsTrips(owner = false)
        val viewModel = TripSettingsViewModel(trips)
        viewModel.start(7)

        viewModel.saveCompanion(null, CompanionRequest("Bé Na", "CHILD", 6))
        assertEquals("Bé Na", viewModel.trip?.companions?.single()?.name)

        viewModel.removeCompanion(1)
        assertTrue(viewModel.trip!!.companions.isEmpty())
    }

    @Test
    fun `the owner deletes the trip and a member leaves it`() {
        val owner = SettingsTrips(owner = true)
        TripSettingsViewModel(owner).apply { start(7); remove() }.also { assertTrue(it.removed) }
        val member = SettingsTrips(owner = false)
        TripSettingsViewModel(member).apply { start(7); remove() }

        assertEquals(listOf("delete 7"), owner.removed)
        assertEquals(listOf("leave 7"), member.removed)
    }
}

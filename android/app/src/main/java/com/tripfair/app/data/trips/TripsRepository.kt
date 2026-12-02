package com.tripfair.app.data.trips

import com.tripfair.app.data.network.ApiClient
import com.tripfair.app.data.network.ApiResult
import com.tripfair.app.data.network.apiCall

/**
 * Solo and group trips, their lodging, votes and itinerary. Every call goes to the backend;
 * screens load what they show each time they open, so a change made by another member
 * appears the next time the screen is opened.
 */
interface TripsRepository {
    suspend fun list(): ApiResult<List<TripSummaryDto>>

    suspend fun create(request: CreateTripRequest): ApiResult<TripDetailDto>

    suspend fun join(inviteCode: String, budget: Long, interests: List<String>): ApiResult<TripDetailDto>

    suspend fun detail(tripId: Int): ApiResult<TripDetailDto>

    /** Your own budget and interests in the trip. */
    suspend fun updateMe(tripId: Int, budget: Long?, interests: List<String>?): ApiResult<TripDetailDto>

    suspend fun renewInviteCode(tripId: Int): ApiResult<TripDetailDto>

    /** A member leaves a group; the owner deletes the trip instead. */
    suspend fun leave(tripId: Int): ApiResult<Unit>

    /** Deletes the trip for everyone; only its owner can. */
    suspend fun delete(tripId: Int): ApiResult<Unit>

    suspend fun lodgingOptions(tripId: Int, guestsPerRoom: Int?): ApiResult<List<LodgingOptionDto>>

    /** A suggested hotel ([placeId]), or "Tự lo chỗ ở" when [placeId] is null. */
    suspend fun chooseLodging(tripId: Int, placeId: Int?, guestsPerRoom: Int?): ApiResult<TripDetailDto>

    suspend fun options(tripId: Int): ApiResult<VoteOptionListDto>

    suspend fun addOption(tripId: Int, placeId: Int): ApiResult<VoteOptionListDto>

    suspend fun setVote(tripId: Int, optionId: Int, voted: Boolean): ApiResult<VoteOptionListDto>

    suspend fun sendBallot(tripId: Int): ApiResult<VoteOptionListDto>

    /** Runs the planner (Greedy, local search, fairness check) and saves the itinerary. */
    suspend fun plan(tripId: Int): ApiResult<ItineraryDto>

    suspend fun itinerary(tripId: Int): ApiResult<ItineraryDto>

    /** "Tự thiết kế lộ trình": the places of each day, in visiting order. */
    suspend fun designItinerary(tripId: Int, days: List<DayPlacesDto>): ApiResult<ItineraryDto>

    suspend fun addConstraint(tripId: Int, request: CreateTripConstraintRequest): ApiResult<TripDetailDto>

    suspend fun updateTimes(
        tripId: Int,
        dayStartMinute: Int,
        dayEndMinute: Int,
    ): ApiResult<TripDetailDto>

    suspend fun updateConstraint(
        tripId: Int,
        constraintId: Int,
        request: UpdateTripConstraintRequest,
    ): ApiResult<TripDetailDto>

    suspend fun deleteConstraint(tripId: Int, constraintId: Int): ApiResult<Unit>
}

class RemoteTripsRepository(private val api: TripsApi) : TripsRepository {
    private val json = ApiClient.json

    override suspend fun list() = apiCall(json) { api.list() }

    override suspend fun create(request: CreateTripRequest) = apiCall(json) { api.create(request) }

    override suspend fun join(inviteCode: String, budget: Long, interests: List<String>) =
        apiCall(json) { api.join(JoinTripRequest(inviteCode.trim().uppercase(), budget, interests)) }

    override suspend fun detail(tripId: Int) = apiCall(json) { api.detail(tripId) }

    override suspend fun updateMe(tripId: Int, budget: Long?, interests: List<String>?) =
        apiCall(json) { api.updateMe(tripId, MembershipPatch(budget, interests)) }

    override suspend fun renewInviteCode(tripId: Int) = apiCall(json) { api.renewInviteCode(tripId) }

    override suspend fun leave(tripId: Int) = apiCall(json) { api.leave(tripId) }

    override suspend fun delete(tripId: Int) = apiCall(json) { api.delete(tripId) }

    override suspend fun lodgingOptions(tripId: Int, guestsPerRoom: Int?) =
        apiCall(json) { api.lodgingOptions(tripId, guestsPerRoom) }

    override suspend fun chooseLodging(tripId: Int, placeId: Int?, guestsPerRoom: Int?) = apiCall(json) {
        val request = if (placeId == null) {
            ChooseLodgingRequest(mode = "SELF")
        } else {
            ChooseLodgingRequest(mode = "HOTEL", placeId = placeId, guestsPerRoom = guestsPerRoom)
        }
        api.chooseLodging(tripId, request)
    }

    override suspend fun options(tripId: Int) = apiCall(json) { api.options(tripId) }

    override suspend fun addOption(tripId: Int, placeId: Int) = apiCall(json) { api.addOption(tripId, AddOptionRequest(placeId)) }

    override suspend fun setVote(tripId: Int, optionId: Int, voted: Boolean) = apiCall(json) {
        if (voted) api.vote(tripId, optionId) else api.unvote(tripId, optionId)
    }

    override suspend fun sendBallot(tripId: Int) = apiCall(json) { api.sendBallot(tripId) }

    override suspend fun plan(tripId: Int) = apiCall(json) { api.plan(tripId) }

    override suspend fun itinerary(tripId: Int) = apiCall(json) { api.itinerary(tripId) }

    override suspend fun designItinerary(tripId: Int, days: List<DayPlacesDto>) =
        apiCall(json) { api.designItinerary(tripId, DesignItineraryRequest(days)) }

    override suspend fun addConstraint(tripId: Int, request: CreateTripConstraintRequest) =
        apiCall(json) { api.addConstraint(tripId, request) }

    override suspend fun updateTimes(
        tripId: Int,
        dayStartMinute: Int,
        dayEndMinute: Int,
    ) = apiCall(json) {
        api.updateTimes(tripId, UpdateTripTimesRequest(dayStartMinute, dayEndMinute))
    }

    override suspend fun updateConstraint(
        tripId: Int,
        constraintId: Int,
        request: UpdateTripConstraintRequest,
    ) = apiCall(json) { api.updateConstraint(tripId, constraintId, request) }

    override suspend fun deleteConstraint(tripId: Int, constraintId: Int) =
        apiCall(json) { api.deleteConstraint(tripId, constraintId) }
}

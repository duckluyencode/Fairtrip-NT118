package com.tripfair.app.data.trips

import com.tripfair.app.data.network.ApiClient
import com.tripfair.app.data.network.ApiResult
import com.tripfair.app.data.network.apiCall
import com.tripfair.app.data.places.PlaceSummaryDto
import kotlinx.serialization.json.JsonObject

/**
 * Solo and group trips, their lodging, votes and itinerary. Every call goes to the backend;
 * screens load what they show each time they open, so a change made by another member
 * appears the next time the screen is opened.
 */
interface TripsRepository {
    suspend fun settlements(tripId: Int): ApiResult<List<SettlementDto>>
    suspend fun settle(tripId: Int, cutoffAt: String): ApiResult<SettlementDto>
    suspend fun markTransferPaid(tripId: Int, settlementId: Int, transferId: Int): ApiResult<SettlementTransferDto>

    /** The user's trips. */
    suspend fun list(): ApiResult<List<TripSummaryDto>>

    /** Creates a trip from the "Tạo chuyến đi" form. */
    suspend fun create(request: CreateTripRequest): ApiResult<TripDetailDto>

    /** Joins a group by invite code (trimmed and upper-cased first). */
    suspend fun join(inviteCode: String, budget: Long, interests: List<String>): ApiResult<TripDetailDto>

    /** One trip with members, lodging and setup. */
    suspend fun detail(tripId: Int): ApiResult<TripDetailDto>

    /** Your own budget and interests in the trip. */
    suspend fun updateMe(tripId: Int, budget: Long?, interests: List<String>?): ApiResult<TripDetailDto>

    /** Owner: a new invite code; the old one stops working. */
    suspend fun renewInviteCode(tripId: Int): ApiResult<TripDetailDto>

    /** A member leaves a group; the owner deletes the trip instead. */
    suspend fun leave(tripId: Int): ApiResult<Unit>

    /** Deletes the trip for everyone; only its owner can. */
    suspend fun delete(tripId: Int): ApiResult<Unit>

    /** Up to three hotels everyone can afford, for [guestsPerRoom] people per room. */
    suspend fun lodgingOptions(tripId: Int, guestsPerRoom: Int?): ApiResult<List<LodgingOptionDto>>

    /** A suggested hotel ([placeId]), or "Tự lo chỗ ở" when [placeId] is null. */
    suspend fun chooseLodging(tripId: Int, placeId: Int?, guestsPerRoom: Int?): ApiResult<TripDetailDto>

    /** The trip's ballot. */
    suspend fun options(tripId: Int): ApiResult<VoteOptionListDto>

    /** Proposes a place for the ballot. */
    suspend fun addOption(tripId: Int, placeId: Int): ApiResult<VoteOptionListDto>

    /** [choice] is one of [VoteChoice]. */
    suspend fun setVote(tripId: Int, optionId: Int, choice: String): ApiResult<VoteOptionListDto>

    /** Owner: opens voting again (after planning closed it) until [deadline] (ISO 8601, null for none); every ballot is unlocked. */
    suspend fun openVoting(tripId: Int, deadline: String?): ApiResult<VoteOptionListDto>

    /** Owner: adds up to five popular places of the city as app suggestions. */
    suspend fun suggestOptions(tripId: Int): ApiResult<VoteOptionListDto>

    /** Every member's needs. */
    suspend fun needs(tripId: Int): ApiResult<List<TripNeedDto>>

    /** Adds a need; returns the updated list. */
    suspend fun addNeed(tripId: Int, request: NeedRequest): ApiResult<List<TripNeedDto>>

    /** Removes a need. */
    suspend fun deleteNeed(tripId: Int, needId: Int): ApiResult<Unit>

    /** Places that match a need. */
    suspend fun needSuggestions(tripId: Int, needId: Int): ApiResult<List<PlaceSummaryDto>>

    /** Confirms a place for a need; [priority] is MUST or WANT. */
    suspend fun pickNeedPlace(tripId: Int, needId: Int, placeId: Int, priority: String): ApiResult<VoteOptionListDto>

    /** Sends the user's ballot; their votes are locked afterwards. */
    suspend fun sendBallot(tripId: Int): ApiResult<VoteOptionListDto>

    /** Runs the planner (Greedy, local search, fairness check) and saves the itinerary. */
    suspend fun plan(tripId: Int, extraPlaceIds: List<Int> = emptyList()): ApiResult<ItineraryDto>

    suspend fun previewPlan(tripId: Int): ApiResult<PlanPreviewDto>

    /** The saved itinerary; fails with ITINERARY_NOT_READY before planning. */
    suspend fun itinerary(tripId: Int): ApiResult<ItineraryDto>

    suspend fun setStopParticipation(
        tripId: Int,
        stopId: Int,
        participates: Boolean,
    ): ApiResult<ItineraryDto>

    suspend fun expenses(tripId: Int): ApiResult<List<ExpenseDto>>

    suspend fun createExpense(
        tripId: Int,
        request: CreateExpenseRequest,
    ): ApiResult<ExpenseDto>

    /** "Tự thiết kế lộ trình": the places of each day, in visiting order. */
    suspend fun designItinerary(tripId: Int, days: List<DayPlacesDto>): ApiResult<ItineraryDto>

    /** Owner: adds a fixed schedule item. */
    suspend fun addConstraint(tripId: Int, request: CreateTripConstraintRequest): ApiResult<TripDetailDto>

    /** Owner: the daily window, in minutes after midnight. */
    suspend fun updateTimes(
        tripId: Int,
        dayStartMinute: Int,
        dayEndMinute: Int,
    ): ApiResult<TripDetailDto>

    /** Owner: changes the fields in [patch] (see [TripPatch]); the itinerary has to be planned again. */
    suspend fun updateTrip(tripId: Int, patch: JsonObject): ApiResult<TripDetailDto>

    /** Your ticket audience: ADULT, STUDENT, CHILD or SENIOR. */
    suspend fun updateAudience(tripId: Int, audience: String): ApiResult<TripDetailDto>

    /** Adds someone the user brings along. */
    suspend fun addCompanion(tripId: Int, request: CompanionRequest): ApiResult<TripDetailDto>

    /** Edits a companion. */
    suspend fun updateCompanion(tripId: Int, companionId: Int, request: CompanionRequest): ApiResult<TripDetailDto>

    /** Removes a companion. */
    suspend fun removeCompanion(tripId: Int, companionId: Int): ApiResult<Unit>

    /** Comments on a ballot option. */
    suspend fun comments(tripId: Int, optionId: Int): ApiResult<List<VoteCommentDto>>

    /** Comments on a ballot option; returns all its comments. */
    suspend fun addComment(tripId: Int, optionId: Int, text: String): ApiResult<List<VoteCommentDto>>

    /** Owner: changes a fixed schedule item. */
    suspend fun updateConstraint(
        tripId: Int,
        constraintId: Int,
        request: UpdateTripConstraintRequest,
    ): ApiResult<TripDetailDto>

    /** Owner: removes a fixed schedule item. */
    suspend fun deleteConstraint(tripId: Int, constraintId: Int): ApiResult<Unit>
}

/** [TripsRepository] over the backend's /trips routes. */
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

    override suspend fun setVote(tripId: Int, optionId: Int, choice: String) =
        apiCall(json) { api.vote(tripId, optionId, VoteRequest(choice)) }

    override suspend fun openVoting(tripId: Int, deadline: String?) =
        apiCall(json) { api.openVoting(tripId, OpenVotingRequest(deadline)) }

    override suspend fun suggestOptions(tripId: Int) = apiCall(json) { api.suggestOptions(tripId) }

    override suspend fun needs(tripId: Int) = apiCall(json) { api.needs(tripId) }

    override suspend fun addNeed(tripId: Int, request: NeedRequest) = apiCall(json) { api.addNeed(tripId, request) }

    override suspend fun deleteNeed(tripId: Int, needId: Int) = apiCall(json) { api.deleteNeed(tripId, needId) }

    override suspend fun needSuggestions(tripId: Int, needId: Int) =
        apiCall(json) { api.needSuggestions(tripId, needId) }

    override suspend fun pickNeedPlace(tripId: Int, needId: Int, placeId: Int, priority: String) =
        apiCall(json) { api.pickNeedPlace(tripId, needId, PickNeedPlaceRequest(placeId, priority)) }

    override suspend fun sendBallot(tripId: Int) = apiCall(json) { api.sendBallot(tripId) }

    override suspend fun plan(tripId: Int, extraPlaceIds: List<Int>) =
        apiCall(json) { api.plan(tripId, PlanRequest(extraPlaceIds)) }

    override suspend fun previewPlan(tripId: Int) = apiCall(json) { api.previewPlan(tripId) }

    override suspend fun itinerary(tripId: Int) = apiCall(json) { api.itinerary(tripId) }

    override suspend fun setStopParticipation(
        tripId: Int,
        stopId: Int,
        participates: Boolean,
    ) = apiCall(json) {
        api.setStopParticipation(tripId, stopId, StopParticipationRequest(participates))
    }

    override suspend fun settlements(tripId: Int) = apiCall(json) { api.settlements(tripId) }

    override suspend fun settle(tripId: Int, cutoffAt: String) =
        apiCall(json) { api.settle(tripId, SettlementCutoffRequest(cutoffAt)) }

    override suspend fun markTransferPaid(tripId: Int, settlementId: Int, transferId: Int) =
        apiCall(json) { api.markTransferPaid(tripId, settlementId, transferId) }

    override suspend fun expenses(tripId: Int) =
        apiCall(json) { api.expenses(tripId) }

    override suspend fun createExpense(
        tripId: Int,
        request: CreateExpenseRequest,
    ) = apiCall(json) { api.createExpense(tripId, request) }

    override suspend fun designItinerary(tripId: Int, days: List<DayPlacesDto>) =
        apiCall(json) { api.designItinerary(tripId, DesignItineraryRequest(days)) }

    override suspend fun addConstraint(tripId: Int, request: CreateTripConstraintRequest) =
        apiCall(json) { api.addConstraint(tripId, request) }

    override suspend fun updateTimes(
        tripId: Int,
        dayStartMinute: Int,
        dayEndMinute: Int,
    ) = updateTrip(tripId, TripPatch.times(dayStartMinute, dayEndMinute))

    override suspend fun updateTrip(tripId: Int, patch: JsonObject) = apiCall(json) { api.updateTrip(tripId, patch) }

    override suspend fun updateAudience(tripId: Int, audience: String) =
        apiCall(json) { api.updateMe(tripId, MembershipPatch(audience = audience)) }

    override suspend fun addCompanion(tripId: Int, request: CompanionRequest) =
        apiCall(json) { api.addCompanion(tripId, request) }

    override suspend fun updateCompanion(tripId: Int, companionId: Int, request: CompanionRequest) =
        apiCall(json) { api.updateCompanion(tripId, companionId, request) }

    override suspend fun removeCompanion(tripId: Int, companionId: Int) =
        apiCall(json) { api.removeCompanion(tripId, companionId) }

    override suspend fun comments(tripId: Int, optionId: Int) = apiCall(json) { api.comments(tripId, optionId) }

    override suspend fun addComment(tripId: Int, optionId: Int, text: String) =
        apiCall(json) { api.addComment(tripId, optionId, VoteCommentRequest(text)) }

    override suspend fun updateConstraint(
        tripId: Int,
        constraintId: Int,
        request: UpdateTripConstraintRequest,
    ) = apiCall(json) { api.updateConstraint(tripId, constraintId, request) }

    override suspend fun deleteConstraint(tripId: Int, constraintId: Int) =
        apiCall(json) { api.deleteConstraint(tripId, constraintId) }
}

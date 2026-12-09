package com.tripfair.app.data.trips

import com.tripfair.app.data.places.LocationDto
import com.tripfair.app.data.places.PlaceSummaryDto
import com.tripfair.app.data.places.PriceDto
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/** Values of the backend's `Interest` enum, in the order the preference chips show them. */
object Interest {
    const val FOOD = "FOOD"
    const val BEACH = "BEACH"
    const val SCENERY = "SCENERY"
    const val RELAX = "RELAX"
    const val FUN = "FUN"
    const val PHOTO = "PHOTO"
    const val CULTURE = "CULTURE"
    const val EXPLORE = "EXPLORE"

    val all = listOf(FOOD, BEACH, SCENERY, RELAX, FUN, PHOTO, CULTURE, EXPLORE)
}

/** A trip in the "Chuyến đi" list (GET /trips). */
@Serializable
data class TripSummaryDto(
    val id: Int,
    /** SOLO or GROUP. */
    val type: String,
    val name: String? = null,
    val city: String,
    /** YYYY-MM-DD */
    val startDate: String,
    val endDate: String,
    val days: Int,
    /** DRAFT (no itinerary yet) or PLANNED. */
    val status: String,
    val memberCount: Int = 1,
    /** OWNER or MEMBER. */
    val myRole: String,
) {
    val isGroup: Boolean get() = type == "GROUP"
    val isPlanned: Boolean get() = status == "PLANNED"
}

/** One member of a trip, as the signed-in user may see them. */
@Serializable
data class TripMemberDto(
    val memberId: Int,
    val fullName: String,
    val role: String,
    val isMe: Boolean = false,
    val interests: List<String> = emptyList(),
    /** Only for yourself: nobody sees another member's budget. */
    val budget: Long? = null,
    /** Lodging plus places, once the trip is planned; the whole group sees it. */
    val spent: Long? = null,
    val satisfaction: Int? = null,
    val ballotSent: Boolean = false,
    /** ADULT, STUDENT, CHILD or SENIOR; ticket prices may depend on it. */
    val audience: String = "ADULT",
) {
    val isOwner: Boolean get() = role == "OWNER"
}

/** The hotel chosen for a trip, with the room cost and the user's share. */
@Serializable
data class LodgingDto(
    val placeId: Int,
    val name: String? = null,
    val address: String? = null,
    val location: LocationDto? = null,
    val checkIn: String,
    val checkOut: String,
    val nights: Int,
    val rooms: Int,
    val guestsPerRoom: Int,
    /** VND for one room and one night. */
    val pricePerNight: Long,
    val priceSource: String,
    val provider: String,
    val isEstimate: Boolean,
    /** Your part of the room cost for the whole stay. */
    val myShare: Long,
    val attribution: String? = null,
)

/** A whole trip with its setup, members, lodging and fixed schedule items (GET /trips/:id). */
@Serializable
data class TripDetailDto(
    val id: Int,
    val type: String,
    val name: String? = null,
    val city: String,
    val startDate: String,
    val endDate: String,
    val days: Int,
    val status: String,
    val memberCount: Int = 1,
    val myRole: String,
    val dayStart: String = "08:00",
    val dayEnd: String = "21:00",
    val gapMinutes: Int = 30,
    /** HOTEL or SELF ("Tự lo chỗ ở"). */
    val lodgingMode: String,
    /** Group trips: the code friends type to join. */
    val inviteCode: String? = null,
    /** ISO 8601. */
    val voteDeadline: String? = null,
    /** OPEN, or CLOSED once the trip is planned (the owner can open it again). */
    val votingStatus: String = "OPEN",
    /** MOTORBIKE, CAR or WALK. */
    val transport: String = "MOTORBIKE",
    /** HH:mm on the first day; null when not given. */
    val arrivalTime: String? = null,
    val arrivalPlace: String? = null,
    /** HH:mm on the last day. */
    val departureTime: String? = null,
    /** AIRPORT, STATION or OTHER: how early the last day ends. */
    val departureHub: String? = null,
    val departurePlace: String? = null,
    val companions: List<TripCompanionDto> = emptyList(),
    val members: List<TripMemberDto> = emptyList(),
    val lodging: LodgingDto? = null,
    val constraints: List<TripConstraintDto> = emptyList(),
) {
    val isGroup: Boolean get() = type == "GROUP"
    val isPlanned: Boolean get() = status == "PLANNED"
    val isOwner: Boolean get() = myRole == "OWNER"
    val me: TripMemberDto? get() = members.firstOrNull { it.isMe }
}

/** Someone a member brings along without an account (a child, a parent). */
@Serializable
data class TripCompanionDto(
    val id: Int,
    val memberId: Int,
    val name: String,
    val audience: String,
    val age: Int? = null,
)

/** One of the three suggested hotels; prices are per room and night, estimated until a partner API exists. */
@Serializable
data class LodgingOptionDto(
    /** CHEAPEST, BALANCED or NEAREST. */
    val tag: String,
    val placeId: Int,
    val name: String,
    val address: String? = null,
    val location: LocationDto? = null,
    val rating: Double? = null,
    /** km from the middle of the trip's places. */
    val distanceKm: Double? = null,
    val pricePerNight: Long,
    val priceSource: String,
    val provider: String,
    val isEstimate: Boolean,
    val nights: Int,
    val rooms: Int,
    val guestsPerRoom: Int,
    val myShare: Long,
    /** Your budget left for places after the room. */
    val leftForPlaces: Long,
    val attribution: String = "",
)

/** A place on the group's ballot, with its votes and ranking. */
@Serializable
data class VoteOptionDto(
    val id: Int,
    val placeId: Int,
    val name: String? = null,
    val area: String? = null,
    val category: String? = null,
    val imageUrl: String? = null,
    val price: PriceDto? = null,
    val attribution: String? = null,
    val votes: Int = 0,
    val votedByMe: Boolean = false,
    val wants: Int = votes,
    val noes: Int = 0,
    /** wants − noes. */
    val score: Int = wants - noes,
    /** 1-based place in the ranking. */
    val rank: Int = 0,
    /** WANT, NEUTRAL or NO. */
    val myChoice: String = if (votedByMe) VoteChoice.WANT else VoteChoice.NEUTRAL,
    /** Names of who proposed it; empty for places the app suggested. */
    val proposedBy: List<String> = emptyList(),
    /** MEMBER, NEED or APP. */
    val source: String = "MEMBER",
    /** Picked as "Bắt buộc" from a need. */
    val mustVisit: Boolean = false,
    val commentCount: Int = 0,
)

/** The three answers of a ballot. */
object VoteChoice {
    const val WANT = "WANT"
    const val NEUTRAL = "NEUTRAL"
    const val NO = "NO"

    val all = listOf(WANT, NEUTRAL, NO)
}

/** The ballot of a trip: every option plus how many members have sent their ballot. */
@Serializable
data class VoteOptionListDto(
    /** OPEN or CLOSED. */
    val votingStatus: String = "OPEN",
    val items: List<VoteOptionDto>,
    val memberCount: Int,
    val ballotsSent: Int,
    /** When you sent your ballot (ISO 8601); null while you can still change your votes. */
    val mySentAt: String? = null,
)

/** Price of one itinerary stop for one person, with where the price comes from. */
@Serializable
data class StopPriceDto(
    val perPerson: Long,
    val source: String,
    val provider: String,
    val isEstimate: Boolean,
)

/** A member who goes to a stop. */
@Serializable
data class StopParticipantDto(val memberId: Int, val fullName: String)

/** One place in the itinerary, with its time, cost and the user's running total. */
@Serializable
data class ItineraryStopDto(
    val stopId: Int,
    val position: Int,
    /** "HH:mm" */
    val time: String,
    val travelMinutes: Int = 0,
    val visitMinutes: Int,
    val placeId: Int,
    val name: String? = null,
    val area: String? = null,
    val category: String? = null,
    val location: LocationDto? = null,
    val attribution: String? = null,
    val price: StopPriceDto,
    /** What you pay here; null when you skip this stop. */
    val myCost: Long? = null,
    val participants: List<StopParticipantDto> = emptyList(),
    /** Your spending so far, lodging included, after this stop. */
    val runningTotal: Long,
    /** Your budget minus [runningTotal]. */
    val remaining: Long,
)

/** The stops of one trip day. */
@Serializable
data class ItineraryDayDto(
    val day: Int,
    /** YYYY-MM-DD */
    val date: String,
    val stops: List<ItineraryStopDto>,
)

/** The signed-in member's budget and spending on the itinerary. */
@Serializable
data class MyCostsDto(
    val budget: Long,
    val lodgingShare: Long,
    val spentOnPlaces: Long,
    val total: Long,
    val remaining: Long,
)

/** What one member spends, visible to the whole group (never their budget). */
@Serializable
data class MemberCostDto(
    val memberId: Int,
    val fullName: String,
    val spent: Long,
    val satisfaction: Int? = null,
)

/** A rule the itinerary breaks, e.g. a day that runs too long. */
@Serializable
data class ItineraryWarningDto(
    /** DAY_TOO_LONG, PLACE_CLOSED, OVER_BUDGET or MEMBER_OVER_BUDGET. */
    val code: String,
    val day: Int? = null,
    val placeId: Int? = null,
)

/** A planned itinerary as one member sees it (GET /trips/:id/itinerary). */
@Serializable
data class PlanRequest(val extraPlaceIds: List<Int>)

@Serializable
data class PlanSuggestionDto(
    val placeId: Int,
    val name: String,
    val day: Int,
    val time: String,
    val myCost: Long? = null,
)

@Serializable
data class PlanPreviewDto(
    val remainingBefore: Long,
    val remainingAfter: Long,
    val suggestions: List<PlanSuggestionDto> = emptyList(),
)

@Serializable
data class ItineraryDto(
    val tripId: Int,
    val status: String,
    val lodging: LodgingDto? = null,
    val days: List<ItineraryDayDto>,
    val me: MyCostsDto,
    val members: List<MemberCostDto> = emptyList(),
    /** Jain's fairness index of the members' satisfaction, 0–1. */
    val fairness: Double? = null,
    val warnings: List<ItineraryWarningDto> = emptyList(),
)

/** Body of POST /trips ("Tạo chuyến đi"). */
@Serializable
data class CreateTripRequest(
    val type: String,
    val name: String? = null,
    val city: String,
    val startDate: String,
    val endDate: String,
    val budget: Long,
    val interests: List<String>,
    val lodging: String? = null,
    val placeIds: List<Int>? = null,
    /** MOTORBIKE, CAR or WALK. */
    val transport: String? = null,
    /** HH:mm on the first day: places start 15 minutes later. */
    val arrivalTime: String? = null,
    /** HH:mm on the last day. */
    val departureTime: String? = null,
    /** AIRPORT (stop 2 hours before), STATION (30 minutes) or OTHER. */
    val departureHub: String? = null,
)

/** Body of POST /trips/join: the invite code plus the joiner's own budget and interests. */
@Serializable
data class JoinTripRequest(val inviteCode: String, val budget: Long, val interests: List<String>)

/** Body of PATCH /trips/:id/me; null fields stay as they are. */
@Serializable
data class MembershipPatch(val budget: Long? = null, val interests: List<String>? = null, val audience: String? = null)

/** Body of PUT /trips/:id/lodging: HOTEL with a place, or SELF. */
@Serializable
data class ChooseLodgingRequest(val mode: String, val placeId: Int? = null, val guestsPerRoom: Int? = null)

/** Body of POST /trips/:id/options: a place to put on the ballot. */
@Serializable
data class AddOptionRequest(val placeId: Int)

/** Body of PUT .../vote: one of [VoteChoice]. */
@Serializable
data class VoteRequest(val choice: String)

/** Body of POST /trips/:id/voting/open, with an optional new deadline (ISO 8601). */
@Serializable
data class OpenVotingRequest(val deadline: String? = null)

/** Kinds of "Mô tả nhu cầu", in the order the chips show them. */
object NeedCategory {
    const val SCENIC = "SCENIC"
    const val FOOD = "FOOD"
    const val FUN = "FUN"
    const val CULTURE = "CULTURE"
    const val SHOPPING = "SHOPPING"
    const val RELAX = "RELAX"
    const val EXPERIENCE = "EXPERIENCE"
    const val OTHER = "OTHER"

    val all = listOf(SCENIC, FOOD, FUN, CULTURE, SHOPPING, RELAX, EXPERIENCE, OTHER)
}

/** One line of "Mô tả nhu cầu" written by a member. */
@Serializable
data class TripNeedDto(
    val id: Int,
    val memberId: Int,
    val author: String,
    val isMine: Boolean,
    val category: String,
    val text: String,
    val timeHint: String? = null,
)

/** Body for adding a need: a [NeedCategory], free text and an optional time hint. */
@Serializable
data class NeedRequest(val category: String, val text: String, val timeHint: String? = null)

/** Body of POST .../picks: a suggested place the author confirms for their need. */
@Serializable
data class PickNeedPlaceRequest(
    val placeId: Int,
    /** MUST ("Bắt buộc") or WANT ("Muốn đi"). */
    val priority: String,
)

/** The places of one day of a self-designed itinerary, in visiting order. */
@Serializable
data class DayPlacesDto(val day: Int, val placeIds: List<Int>)

/** Body of PUT /trips/:id/itinerary: the owner's own order of places. */
@Serializable
data class DesignItineraryRequest(val days: List<DayPlacesDto>)

/** Body for adding or editing a companion without an account. */
@Serializable
data class CompanionRequest(
    val name: String,
    /** ADULT, STUDENT, CHILD or SENIOR. */
    val audience: String,
    /** 0–17, children only. */
    val age: Int? = null,
)

/** A comment on a ballot option. */
@Serializable
data class VoteCommentDto(
    val id: Int,
    val author: String,
    val isMine: Boolean,
    val text: String,
    /** ISO 8601. */
    val createdAt: String,
)

/** Body of POST .../comments. */
@Serializable
data class VoteCommentRequest(val text: String)
/** Routes under `trips`, all with the access token. */

@Serializable
data class StopParticipationRequest(val participates: Boolean)

@Serializable
data class ExpenseShareDto(
    val memberId: Int,
    val amount: Long,
)

@Serializable
data class CreateExpenseRequest(
    val title: String,
    val payerMemberId: Int,
    val amount: Long,
    val occurredAt: String,
    val category: String,
    val source: String,
    val splitMode: String,
    val placeId: Int? = null,
    val memberIds: List<Int>? = null,
    val shares: List<ExpenseShareDto>? = null,
)

@Serializable
data class ExpenseDto(
    val id: Int,
    val tripId: Int,
    val title: String,
    val payerMemberId: Int,
    val amount: Long,
    val occurredAt: String,
    val category: String,
    val source: String,
    val placeId: Int? = null,
    val shares: List<ExpenseShareDto>,
    val settlementId: Int? = null,
)

@Serializable
data class SettlementCutoffRequest(val cutoffAt: String)

@Serializable
data class SettlementTransferDto(
    val id: Int,
    val fromMemberId: Int,
    val toMemberId: Int,
    val amount: Long,
    val paidAt: String? = null,
)

@Serializable
data class SettlementDto(
    val id: Int,
    val cutoffAt: String,
    val transfers: List<SettlementTransferDto>,
)

interface TripsApi {
    @GET("trips/{id}/settlements")
    suspend fun settlements(@Path("id") id: Int): List<SettlementDto>

    @POST("trips/{id}/settlements")
    suspend fun settle(@Path("id") id: Int, @Body request: SettlementCutoffRequest): SettlementDto

    @PATCH("trips/{id}/settlements/{settlementId}/transfers/{transferId}/paid")
    suspend fun markTransferPaid(
        @Path("id") id: Int,
        @Path("settlementId") settlementId: Int,
        @Path("transferId") transferId: Int,
    ): SettlementTransferDto

    /** The user's trips, newest first. */
    @GET("trips")
    suspend fun list(): List<TripSummaryDto>

    /** Creates a solo or group trip; the creator becomes its owner. */
    @POST("trips")
    suspend fun create(@Body body: CreateTripRequest): TripDetailDto

    /** Joins a group trip by its invite code. */
    @POST("trips/join")
    suspend fun join(@Body body: JoinTripRequest): TripDetailDto

    /** One trip the user belongs to. */
    @GET("trips/{id}")
    suspend fun detail(@Path("id") id: Int): TripDetailDto

    /**
     * Changes the user's own budget, interests or audience in a trip; the itinerary must be planned
     * again.
     */
    @PATCH("trips/{id}/me")
    suspend fun updateMe(@Path("id") id: Int, @Body body: MembershipPatch): TripDetailDto

    /** Leaves a group trip. */
    @DELETE("trips/{id}/me")
    suspend fun leave(@Path("id") id: Int)

    /** Owner: deletes the trip for everyone. */
    @DELETE("trips/{id}")
    suspend fun delete(@Path("id") id: Int)

    /** Owner: replaces the invite code; the old one stops working. */
    @POST("trips/{id}/invite-code")
    suspend fun renewInviteCode(@Path("id") id: Int): TripDetailDto

    /** Up to three hotels everyone can afford, for [guestsPerRoom] people per room. */
    @GET("trips/{id}/lodging/options")
    suspend fun lodgingOptions(@Path("id") id: Int, @Query("guestsPerRoom") guestsPerRoom: Int?): List<LodgingOptionDto>

    /** Picks a hotel or "Tự lo chỗ ở". */
    @PUT("trips/{id}/lodging")
    suspend fun chooseLodging(@Path("id") id: Int, @Body body: ChooseLodgingRequest): TripDetailDto

    /** The ballot. */
    @GET("trips/{id}/options")
    suspend fun options(@Path("id") id: Int): VoteOptionListDto

    /** Proposes a place for the ballot; proposing it again adds the user as a proposer. */
    @POST("trips/{id}/options")
    suspend fun addOption(@Path("id") id: Int, @Body body: AddOptionRequest): VoteOptionListDto

    /** Sets the user's choice on one option. */
    @PUT("trips/{id}/options/{optionId}/vote")
    suspend fun vote(
        @Path("id") id: Int,
        @Path("optionId") optionId: Int,
        @Body body: VoteRequest,
    ): VoteOptionListDto

    /** Owner: opens voting again after planning closed it. */
    @POST("trips/{id}/voting/open")
    suspend fun openVoting(@Path("id") id: Int, @Body body: OpenVotingRequest): VoteOptionListDto

    /** Owner: lets the app add popular places of the city to the ballot. */
    @POST("trips/{id}/options/suggest")
    suspend fun suggestOptions(@Path("id") id: Int): VoteOptionListDto

    /** Every member's needs for the trip. */
    @GET("trips/{id}/needs")
    suspend fun needs(@Path("id") id: Int): List<TripNeedDto>

    /** Adds a need and returns the updated list. */
    @POST("trips/{id}/needs")
    suspend fun addNeed(@Path("id") id: Int, @Body body: NeedRequest): List<TripNeedDto>

    /** Removes a need (its author or the owner). */
    @DELETE("trips/{id}/needs/{needId}")
    suspend fun deleteNeed(@Path("id") id: Int, @Path("needId") needId: Int)

    /** Places that match a need, found on Google in the trip's city. */
    @GET("trips/{id}/needs/{needId}/suggestions")
    suspend fun needSuggestions(@Path("id") id: Int, @Path("needId") needId: Int): List<PlaceSummaryDto>

    /** Adds a suggested place to the ballot for a need. */
    @POST("trips/{id}/needs/{needId}/picks")
    suspend fun pickNeedPlace(
        @Path("id") id: Int,
        @Path("needId") needId: Int,
        @Body body: PickNeedPlaceRequest,
    ): VoteOptionListDto

    /** Sends the user's ballot; votes are locked afterwards. */
    @POST("trips/{id}/ballot")
    suspend fun sendBallot(@Path("id") id: Int): VoteOptionListDto

    /** Owner: runs the planner and returns the new itinerary. */
    @POST("trips/{id}/plan")
    suspend fun plan(@Path("id") id: Int, @Body request: PlanRequest): ItineraryDto

    @POST("trips/{id}/plan/preview")
    suspend fun previewPlan(@Path("id") id: Int): PlanPreviewDto

    /** The planned itinerary; 409 ITINERARY_NOT_READY before planning. */
    @GET("trips/{id}/itinerary")
    suspend fun itinerary(@Path("id") id: Int): ItineraryDto

    @PATCH("trips/{id}/stops/{stopId}/me")
    suspend fun setStopParticipation(
        @Path("id") id: Int,
        @Path("stopId") stopId: Int,
        @Body request: StopParticipationRequest,
    ): ItineraryDto

    @GET("trips/{id}/expenses")
    suspend fun expenses(@Path("id") id: Int): List<ExpenseDto>

    @POST("trips/{id}/expenses")
    suspend fun createExpense(
        @Path("id") id: Int,
        @Body request: CreateExpenseRequest,
    ): ExpenseDto

    /** Owner: saves an itinerary in the given order; broken rules come back as warnings. */
    @PUT("trips/{id}/itinerary")
    suspend fun designItinerary(@Path("id") id: Int, @Body body: DesignItineraryRequest): ItineraryDto

    /** Owner: adds a fixed schedule item (e.g. a show at 19:00). */
    @POST("trips/{id}/constraints")
    suspend fun addConstraint(@Path("id") id: Int, @Body body: CreateTripConstraintRequest): TripDetailDto

    /** Owner: changes a fixed schedule item. */
    @PATCH("trips/{id}/constraints/{constraintId}")
    suspend fun updateConstraint(
        @Path("id") id: Int,
        @Path("constraintId") constraintId: Int,
        @Body body: UpdateTripConstraintRequest,
    ): TripDetailDto

    /** Owner: name and setup. Only the fields in [body] change; a JSON null clears a time or place. */
    @PATCH("trips/{id}")
    suspend fun updateTrip(@Path("id") id: Int, @Body body: JsonObject): TripDetailDto

    /** Adds someone the user brings along. */
    @POST("trips/{id}/companions")
    suspend fun addCompanion(@Path("id") id: Int, @Body body: CompanionRequest): TripDetailDto

    /** Edits a companion. */
    @PATCH("trips/{id}/companions/{companionId}")
    suspend fun updateCompanion(
        @Path("id") id: Int,
        @Path("companionId") companionId: Int,
        @Body body: CompanionRequest,
    ): TripDetailDto

    /** Removes a companion. */
    @DELETE("trips/{id}/companions/{companionId}")
    suspend fun removeCompanion(@Path("id") id: Int, @Path("companionId") companionId: Int)

    /** Comments on one ballot option, oldest first. */
    @GET("trips/{id}/options/{optionId}/comments")
    suspend fun comments(@Path("id") id: Int, @Path("optionId") optionId: Int): List<VoteCommentDto>

    /** Comments on a ballot option and returns all its comments. */
    @POST("trips/{id}/options/{optionId}/comments")
    suspend fun addComment(
        @Path("id") id: Int,
        @Path("optionId") optionId: Int,
        @Body body: VoteCommentRequest,
    ): List<VoteCommentDto>

    /** Owner: removes a fixed schedule item. */
    @DELETE("trips/{id}/constraints/{constraintId}")
    suspend fun deleteConstraint(
        @Path("id") id: Int,
        @Path("constraintId") constraintId: Int,
    )
}

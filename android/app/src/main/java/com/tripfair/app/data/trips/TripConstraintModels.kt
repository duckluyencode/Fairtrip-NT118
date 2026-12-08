package com.tripfair.app.data.trips

import kotlinx.serialization.Serializable

/** A fixed schedule item the planner must keep, e.g. a show from 19:00 to 21:00 on day 2. */
@Serializable
data class TripConstraintDto(
    val id: Int,
    val title: String,
    /** 1-based trip day. */
    val dayIndex: Int,
    /** Minutes after midnight, e.g. 840 for 14:00. */
    val startMinute: Int,
    val endMinute: Int,
    /** The place it happens at, if it is one of TripFair's places. */
    val placeId: Int? = null,
)

/** Body of POST /trips/:id/constraints. */
@Serializable
data class CreateTripConstraintRequest(
    val title: String,
    val dayIndex: Int,
    val startMinute: Int,
    val endMinute: Int,
    val placeId: Int? = null,
)

/** Body of PATCH /trips/:id/constraints/:constraintId; null fields stay as they are. */
@Serializable
data class UpdateTripConstraintRequest(
    val title: String? = null,
    val dayIndex: Int? = null,
    val startMinute: Int? = null,
    val endMinute: Int? = null,
    val placeId: Int? = null,
)

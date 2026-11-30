package com.tripfair.app.data.trips

import kotlinx.serialization.Serializable // hoặc dùng @SerializedName nếu dự án dùng Gson

@Serializable
data class TripConstraintDto(
    val id: Int,
    val title: String,
    val dayIndex: Int,      // 1-based (Ngày 1, Ngày 2...)
    val startMinute: Int,   // Phút tính từ 00:00 (VD: 14:00 -> 840)
    val endMinute: Int,
    val placeId: Int? = null
)

@Serializable
data class CreateTripConstraintRequest(
    val title: String,
    val dayIndex: Int,
    val startMinute: Int,
    val endMinute: Int,
    val placeId: Int? = null
)

@Serializable
data class UpdateTripConstraintRequest(
    val title: String? = null,
    val dayIndex: Int? = null,
    val startMinute: Int? = null,
    val endMinute: Int? = null,
    val placeId: Int? = null
)
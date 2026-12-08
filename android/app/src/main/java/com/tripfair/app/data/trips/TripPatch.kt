package com.tripfair.app.data.trips

import java.util.Locale
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Bodies for `PATCH /trips/:id`. The backend changes only the fields that are sent, and a
 * JSON null clears an optional time or place, so the body is built field by field instead
 * of from a data class (whose nulls the app's Json leaves out).
 */
object TripPatch {
    /** The daily window, from minutes after midnight. */
    fun times(dayStartMinute: Int, dayEndMinute: Int): JsonObject = buildJsonObject {
        put("dayStart", hhmm(dayStartMinute))
        put("dayEnd", hhmm(dayEndMinute))
    }

    /** MOTORBIKE, CAR or WALK. */
    fun transport(mode: String): JsonObject = buildJsonObject { put("transport", mode) }

    /** Minimum pause between two places, in minutes. */
    fun gap(minutes: Int): JsonObject = buildJsonObject { put("gapMinutes", minutes) }

    /** The trip's name. */
    fun name(name: String): JsonObject = buildJsonObject { put("name", name) }

    /** Null [time] clears the arrival; the place goes with it. */
    fun arrival(time: String?, place: String?): JsonObject = buildJsonObject {
        put("arrivalTime", text(time))
        put("arrivalPlace", text(place?.trim()?.takeIf { time != null && it.isNotEmpty() }))
    }

    /** Null [time] clears the departure, its hub and place. */
    fun departure(time: String?, hub: String?, place: String?): JsonObject = buildJsonObject {
        put("departureTime", text(time))
        put("departureHub", text(hub?.takeIf { time != null }))
        put("departurePlace", text(place?.trim()?.takeIf { time != null && it.isNotEmpty() }))
    }

    private fun text(value: String?): JsonElement = value?.let(::JsonPrimitive) ?: JsonNull

    private fun hhmm(minutes: Int) = String.format(Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60)
}

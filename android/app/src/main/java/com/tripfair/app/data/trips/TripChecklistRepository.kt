package com.tripfair.app.data.trips

import com.tripfair.app.data.network.ApiClient
import com.tripfair.app.data.network.apiCall
import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path

@Serializable
data class TripChecklistItem(val id: Int, val title: String, val checked: Boolean)

@Serializable
data class AddChecklistItem(val title: String)

@Serializable
data class CheckChecklistItem(val checked: Boolean)

interface TripChecklistApi {
    @GET("trips/{id}/checklist")
    suspend fun list(@Path("id") tripId: Int): List<TripChecklistItem>

    @POST("trips/{id}/checklist")
    suspend fun add(@Path("id") tripId: Int, @Body body: AddChecklistItem): TripChecklistItem

    @PATCH("trips/{id}/checklist/{itemId}")
    suspend fun check(@Path("id") tripId: Int, @Path("itemId") itemId: Int, @Body body: CheckChecklistItem)

    @DELETE("trips/{id}/checklist/{itemId}")
    suspend fun remove(@Path("id") tripId: Int, @Path("itemId") itemId: Int)
}

class TripChecklistRepository(private val api: TripChecklistApi) {
    suspend fun list(tripId: Int) = apiCall(ApiClient.json) { api.list(tripId) }

    suspend fun add(tripId: Int, title: String) =
        apiCall(ApiClient.json) { api.add(tripId, AddChecklistItem(title)) }

    suspend fun check(tripId: Int, itemId: Int, checked: Boolean) =
        apiCall(ApiClient.json) { api.check(tripId, itemId, CheckChecklistItem(checked)) }

    suspend fun remove(tripId: Int, itemId: Int) =
        apiCall(ApiClient.json) { api.remove(tripId, itemId) }
}

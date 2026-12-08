package com.tripfair.app.data.places

import kotlinx.serialization.Serializable
import retrofit2.http.DELETE
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.GET
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

// Responses of backend/src/places, search-history and favorites (field names match the API).

/** A point on the map. */
@Serializable
data class LocationDto(val lat: Double, val lng: Double)

/** A place in a list. Lists never carry prices. */
@Serializable
data class PlaceSummaryDto(
    val id: Int,
    val source: String,
    val name: String,
    val area: String? = null,
    val city: String? = null,
    /** FOOD, FUN or SCENIC. */
    val category: String,
    val categories: List<String> = emptyList(),
    val rating: Double? = null,
    val ratingCount: Int? = null,
    val imageUrl: String? = null,
    val location: LocationDto? = null,
    val distanceKm: Double? = null,
    val isFavorite: Boolean = false,
    /** "Google Maps" when the data comes from Google and must be credited. */
    val attribution: String? = null,
)

/** Opening hours of a place today; [allDay] means open around the clock. */
@Serializable
data class OpeningHoursDto(
    val allDay: Boolean,
    val opensAt: String? = null,
    val closesAt: String? = null,
    val closedToday: Boolean = false,
)

/** Price per person in VND, always with its source so the app can credit it and mark estimates with "~". */
@Serializable
data class PriceDto(
    val min: Int,
    val max: Int,
    val currency: String = "VND",
    /** PARTNER_API, GOOGLE_API or ESTIMATED. */
    val source: String,
    val provider: String,
    val isEstimate: Boolean,
)

/**
 * One place with price, hours and visit time (GET /places/:id); prices are shown only on screens like
 * this.
 */
@Serializable
data class PlaceDetailDto(
    val id: Int,
    val source: String,
    val name: String,
    val area: String? = null,
    val category: String,
    val categories: List<String> = emptyList(),
    val rating: Double? = null,
    val ratingCount: Int? = null,
    val imageUrl: String? = null,
    val location: LocationDto? = null,
    val distanceKm: Double? = null,
    val isFavorite: Boolean = false,
    val attribution: String? = null,
    val description: String? = null,
    val visitMinutes: Int,
    val openingHours: OpeningHoursDto? = null,
    val price: PriceDto,
    val mapsUri: String? = null,
)

/** One Google review; the author must be credited, with a link to [authorUri]. */
@Serializable
data class PlaceReviewDto(
    val authorName: String,
    val authorUri: String? = null,
    val authorPhotoUri: String? = null,
    /** 1–5 stars. */
    val rating: Int? = null,
    val text: String? = null,
    /** Worded by Google, e.g. "2 tuần trước". */
    val relativeTime: String? = null,
)

/** Up to five reviews Google picks as most relevant, with the overall rating. */
@Serializable
data class PlaceReviewsDto(
    val rating: Double? = null,
    val ratingCount: Int? = null,
    val items: List<PlaceReviewDto> = emptyList(),
    val attribution: String = "Google Maps",
)

/** One page of search results (GET /places). */
@Serializable
data class PlacePageDto(
    val items: List<PlaceSummaryDto>,
    /** Null on the last page. */
    val nextPageToken: String? = null,
)

/** Favorites (GET /me/favorites). */
@Serializable
data class PlaceListDto(val items: List<PlaceSummaryDto>)

/** A place name suggested while typing. */
@Serializable
data class SuggestionDto(val id: Int, val name: String, val area: String? = null)

/** One saved search; [searchedAt] is ISO 8601. */
@Serializable
data class HistoryEntryDto(val id: Int, val query: String, val category: String? = null, val searchedAt: String)

/** The user's search history, newest first. */
@Serializable
data class HistoryListDto(val items: List<HistoryEntryDto>)

@Serializable
data class ContributePriceRequest(val amountPerPerson: Long)

@Serializable
data class ReportPriceRequest(val reason: String)

@Serializable
data class PriceFeedbackDto(val id: Int)

/** Routes for places, search history and favorites; all need the access token. */
interface PlacesApi {
    @POST("places/{id}/price-contributions")
    suspend fun contributePrice(@Path("id") id: Int, @Body request: ContributePriceRequest): PriceFeedbackDto

    @POST("places/{id}/price-reports")
    suspend fun reportPrice(@Path("id") id: Int, @Body request: ReportPriceRequest): PriceFeedbackDto

    /** Search (saved to the history when [q] is set), or browse around [lat]/[lng]. */
    @GET("places")
    suspend fun search(
        @Query("q") q: String?,
        @Query("category") category: String?,
        @Query("lat") lat: Double?,
        @Query("lng") lng: Double?,
        @Query("pageToken") pageToken: String?,
        @Query("limit") limit: Int? = null,
    ): PlacePageDto

    /** Google Autocomplete through the backend; not saved to the history. */
    @GET("places/suggestions")
    suspend fun suggestions(
        @Query("q") q: String,
        @Query("sessionToken") sessionToken: String?,
        @Query("lat") lat: Double? = null,
        @Query("lng") lng: Double? = null,
    ): List<SuggestionDto>

    /** One place. Send the Autocomplete [sessionToken] that found it, if any. */
    @GET("places/{id}")
    suspend fun detail(
        @Path("id") id: Int,
        @Query("sessionToken") sessionToken: String? = null,
        @Query("lat") lat: Double? = null,
        @Query("lng") lng: Double? = null,
        @Query("searchQuery") searchQuery: String? = null,
    ): PlaceDetailDto

    /** Up to five Google reviews with the overall rating. */
    @GET("places/{id}/reviews")
    suspend fun reviews(@Path("id") id: Int): PlaceReviewsDto

    /** The latest searches, newest first. */
    @GET("me/search-history")
    suspend fun history(@Query("limit") limit: Int? = null): HistoryListDto

    /** Deletes one saved search. */
    @DELETE("me/search-history/{id}")
    suspend fun deleteHistoryEntry(@Path("id") id: Int)

    /** Deletes the whole search history. */
    @DELETE("me/search-history")
    suspend fun clearHistory()

    /** Saved places, optionally of one category. */
    @GET("me/favorites")
    suspend fun favorites(@Query("category") category: String? = null): PlaceListDto

    /** Saves a place; saving twice is fine. */
    @PUT("me/favorites/{placeId}")
    suspend fun addFavorite(@Path("placeId") placeId: Int)

    /** Removes a saved place; removing twice is fine. */
    @DELETE("me/favorites/{placeId}")
    suspend fun removeFavorite(@Path("placeId") placeId: Int)
}

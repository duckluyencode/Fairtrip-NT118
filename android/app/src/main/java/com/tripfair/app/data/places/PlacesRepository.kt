package com.tripfair.app.data.places

import com.tripfair.app.data.location.LocationProvider
import com.tripfair.app.data.network.ApiClient
import com.tripfair.app.data.network.ApiResult
import com.tripfair.app.data.network.apiCall

/** Where the next page of results starts: Google's page token. Callers pass back what they got. */
sealed interface PageCursor {
    /** Google's nextPageToken, valid only with the search that produced it. */
    data class Token(val token: String) : PageCursor
}

/** One page of places and where the next one starts (null on the last page). */
data class PlacePage(val items: List<PlaceSummaryDto>, val next: PageCursor?)

/** Places, search history and favorites on the TripFair backend. */
interface PlacesRepository {
    suspend fun contributePrice(id: Int, amountPerPerson: Long): ApiResult<PriceFeedbackDto>
    suspend fun reportPrice(id: Int, reason: String): ApiResult<PriceFeedbackDto>

    /** [category] is FOOD, FUN or SCENIC. A search with [query] is saved to the history. */
    suspend fun search(query: String?, category: String?, cursor: PageCursor? = null): ApiResult<PlacePage>

    /** Pass the same [sessionToken] until a place is opened, then pass it to [detail]. */
    suspend fun suggestions(text: String, sessionToken: String?): ApiResult<List<SuggestionDto>>

    /**
     * One place with its price; [sessionToken] closes the Autocomplete session that found it, and
     * [searchQuery] (the text typed before picking it) is saved to the search history.
     */
    suspend fun detail(id: Int, sessionToken: String? = null, searchQuery: String? = null): ApiResult<PlaceDetailDto>

    /** Google reviews of a stored place (empty for a place that is not from Google). */
    suspend fun reviews(id: Int): ApiResult<PlaceReviewsDto>

    /** The latest 50 searches. */
    suspend fun history(): ApiResult<List<HistoryEntryDto>>

    /** Deletes one saved search. */
    suspend fun deleteHistoryEntry(id: Int): ApiResult<Unit>

    /** Deletes every saved search. */
    suspend fun clearHistory(): ApiResult<Unit>

    /** Saved places, optionally of one [category]. */
    suspend fun favorites(category: String? = null): ApiResult<List<PlaceSummaryDto>>

    /** Saving twice or removing twice is fine (the backend ignores repeats). */
    suspend fun setFavorite(id: Int, favorite: Boolean): ApiResult<Unit>
}

/**
 * With a [location] provider, searches and suggestions are sent with the user's position
 * (when they allowed it), so results come back nearest first and with distances.
 */
class RemotePlacesRepository(
    private val api: PlacesApi,
    private val location: LocationProvider? = null,
) : PlacesRepository {
    private val json = ApiClient.json

    override suspend fun search(query: String?, category: String?, cursor: PageCursor?): ApiResult<PlacePage> {
        val near = location?.current()
        val result = apiCall(json) {
            api.search(
                q = query?.trim()?.takeIf { it.isNotEmpty() },
                category = category,
                lat = near?.lat,
                lng = near?.lng,
                pageToken = (cursor as? PageCursor.Token)?.token,
            )
        }
        return when (result) {
            is ApiResult.Failure -> result
            is ApiResult.Success -> ApiResult.Success(PlacePage(result.value.items, nextCursor(result.value)))
        }
    }

    private fun nextCursor(page: PlacePageDto): PageCursor? = page.nextPageToken?.let(PageCursor::Token)

    override suspend fun suggestions(text: String, sessionToken: String?) =
        apiCall(json) {
            val near = location?.current()
            api.suggestions(text, sessionToken, near?.lat, near?.lng)
        }

    override suspend fun contributePrice(id: Int, amountPerPerson: Long) =
        apiCall(json) { api.contributePrice(id, ContributePriceRequest(amountPerPerson)) }

    override suspend fun reportPrice(id: Int, reason: String) =
        apiCall(json) { api.reportPrice(id, ReportPriceRequest(reason)) }

    override suspend fun detail(id: Int, sessionToken: String?, searchQuery: String?): ApiResult<PlaceDetailDto> {
        val result = apiCall(json) { api.detail(id, sessionToken, searchQuery = searchQuery) }
        if (searchQuery != null && result is ApiResult.Failure && result.error.code == "VALIDATION_FAILED") {
            // Older servers reject the extra query field. Keep the place detail accessible during rollout.
            return apiCall(json) { api.detail(id, sessionToken) }
        }
        return result
    }

    override suspend fun reviews(id: Int) = apiCall(json) { api.reviews(id) }

    override suspend fun history(): ApiResult<List<HistoryEntryDto>> =
        when (val result = apiCall(json) { api.history(limit = 50) }) {
            is ApiResult.Failure -> result
            is ApiResult.Success -> ApiResult.Success(result.value.items)
        }

    override suspend fun deleteHistoryEntry(id: Int) = apiCall(json) { api.deleteHistoryEntry(id) }

    override suspend fun clearHistory() = apiCall(json) { api.clearHistory() }

    override suspend fun favorites(category: String?): ApiResult<List<PlaceSummaryDto>> =
        when (val result = apiCall(json) { api.favorites(category) }) {
            is ApiResult.Failure -> result
            is ApiResult.Success -> ApiResult.Success(result.value.items)
        }

    override suspend fun setFavorite(id: Int, favorite: Boolean) =
        apiCall(json) { if (favorite) api.addFavorite(id) else api.removeFavorite(id) }
}

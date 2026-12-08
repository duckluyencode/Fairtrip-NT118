package com.tripfair.app.ui.screens.vote

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tripfair.app.data.network.ApiResult
import com.tripfair.app.data.places.PlaceDetailDto
import com.tripfair.app.data.places.PlacesRepository
import com.tripfair.app.data.trips.TripDetailDto
import com.tripfair.app.data.trips.TripSummaryDto
import com.tripfair.app.data.trips.TripsRepository
import com.tripfair.app.data.trips.VoteCommentDto
import com.tripfair.app.data.trips.VoteOptionDto
import com.tripfair.app.data.trips.VoteOptionListDto
import com.tripfair.app.ui.screens.explore.loadErrorMessage
import com.tripfair.app.ui.screens.trip.tripErrorMessage
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

/**
 * A group's vote: the places ranked by wants minus noes, and your own ballot. Each choice
 * ("Muốn đi", "Sao cũng được", "Không muốn") is saved at once; sending the ballot locks it,
 * and planning closes voting until the owner opens it again.
 */
class VotesViewModel(private val trips: TripsRepository) : ViewModel() {
    var trip by mutableStateOf<TripDetailDto?>(null)
        private set
    var votes by mutableStateOf<VoteOptionListDto?>(null)
        private set
    var loading by mutableStateOf(true)
        private set

    /** A vote or the ballot is being saved. */
    var busy by mutableStateOf(false)
        private set

    @get:StringRes
    var error by mutableStateOf<Int?>(null)
        private set

    private var tripId = 0

    /** Each time the screen shows: other members vote meanwhile. */
    fun start(tripId: Int) {
        this.tripId = tripId
        load()
    }

    /** Fetches the vote list and the trip; what is on screen stays while it reloads. */
    fun load() {
        viewModelScope.launch {
            loading = votes == null
            val detail = async { trips.detail(tripId) }
            show(trips.options(tripId))
            (detail.await() as? ApiResult.Success)?.let { trip = it.value }
            loading = false
        }
    }

    /** Sets your vote on [option]; [choice] is a backend vote value. */
    fun choose(option: VoteOptionDto, choice: String) {
        if (option.myChoice == choice) return
        change { trips.setVote(tripId, option.id, choice) }
    }

    /** Sends your ballot so the owner sees you are done voting. */
    fun send() = change { trips.sendBallot(tripId) }

    /**
     * Owner: opens voting again until [deadline] (ISO 8601, null for none). After planning
     * closed it, the itinerary must be planned again.
     */
    fun reopen(deadline: String?) = change {
        trips.openVoting(tripId, deadline).also { result ->
            // The trip header shows the deadline.
            if (result is ApiResult.Success) (trips.detail(tripId) as? ApiResult.Success)?.let { trip = it.value }
        }
    }

    /** The option whose "Góp ý" are open, and its comments (null while loading). */
    var commentsFor by mutableStateOf<VoteOptionDto?>(null)
        private set
    var comments by mutableStateOf<List<VoteCommentDto>?>(null)
        private set
    var commentDraft by mutableStateOf("")

    /** Opens the comments of [option] and loads them. */
    fun openComments(option: VoteOptionDto) {
        commentsFor = option
        comments = null
        commentDraft = ""
        viewModelScope.launch {
            when (val result = trips.comments(tripId, option.id)) {
                is ApiResult.Success -> comments = result.value
                is ApiResult.Failure -> {
                    error = tripErrorMessage(result.error)
                    commentsFor = null
                }
            }
        }
    }

    /** Closes the comments sheet. */
    fun closeComments() {
        commentsFor = null
        comments = null
    }

    /** Comments are allowed even after voting closed. */
    fun sendComment() {
        val option = commentsFor ?: return
        val text = commentDraft.trim()
        if (text.isEmpty() || busy) return
        viewModelScope.launch {
            busy = true
            when (val result = trips.addComment(tripId, option.id, text)) {
                is ApiResult.Success -> {
                    comments = result.value
                    commentDraft = ""
                    // The card's count follows.
                    votes = votes?.let { list ->
                        list.copy(items = list.items.map { if (it.id == option.id) it.copy(commentCount = result.value.size) else it })
                    }
                }
                is ApiResult.Failure -> error = tripErrorMessage(result.error)
            }
            busy = false
        }
    }

    /** Owner: adds a few popular places of the city to the list. */
    fun suggest() = change { trips.suggestOptions(tripId) }

    private fun change(request: suspend () -> ApiResult<VoteOptionListDto>) {
        if (busy) return
        viewModelScope.launch {
            busy = true
            show(request())
            busy = false
        }
    }

    private fun show(result: ApiResult<VoteOptionListDto>) {
        when (result) {
            is ApiResult.Success -> {
                votes = result.value
                error = null
            }
            is ApiResult.Failure -> error = tripErrorMessage(result.error)
        }
    }
}

/** "Thêm vào bình chọn": puts a place on the vote list of one of the user's groups. */
class AddToVoteViewModel(private val places: PlacesRepository, private val trips: TripsRepository) : ViewModel() {
    var place by mutableStateOf<PlaceDetailDto?>(null)
        private set

    /** The user's group trips; a place can be added to any of them. */
    var groups by mutableStateOf<List<TripSummaryDto>>(emptyList())
        private set
    var selectedTripId by mutableStateOf<Int?>(null)
        private set
    var loading by mutableStateOf(true)
        private set
    var saving by mutableStateOf(false)
        private set

    @get:StringRes
    var error by mutableStateOf<Int?>(null)
        private set

    /** The trip the place was added to; the screen then shows that trip's vote list. */
    var addedTo by mutableStateOf<Int?>(null)
        private set

    private var placeId: Int? = null

    /** Remembers the place and loads it with the user's groups. */
    fun start(placeId: Int) {
        if (this.placeId == placeId) return
        this.placeId = placeId
        load()
    }

    /** Fetches the place and the groups it can be added to. */
    fun load() {
        val id = placeId ?: return
        viewModelScope.launch {
            loading = true
            error = null
            val list = async { trips.list() }
            when (val detail = places.detail(id, sessionToken = null)) {
                is ApiResult.Success -> place = detail.value
                is ApiResult.Failure -> error = loadErrorMessage(detail.error)
            }
            when (val result = list.await()) {
                is ApiResult.Success -> {
                    groups = result.value.filter { it.isGroup }
                    selectedTripId = selectedTripId ?: groups.firstOrNull()?.id
                }
                is ApiResult.Failure -> error = tripErrorMessage(result.error)
            }
            loading = false
        }
    }

    /** Picks the group the place goes to. */
    fun select(tripId: Int) {
        selectedTripId = tripId
        error = null
    }

    /** Adds the place to the vote list of the selected group. */
    fun add() {
        val trip = selectedTripId ?: return
        val id = placeId ?: return
        if (saving) return
        viewModelScope.launch {
            saving = true
            when (val result = trips.addOption(trip, id)) {
                is ApiResult.Success -> addedTo = trip
                is ApiResult.Failure -> error = tripErrorMessage(result.error)
            }
            saving = false
        }
    }

    /** Call after navigating so the event fires once. */
    fun onNavigated() {
        addedTo = null
    }
}

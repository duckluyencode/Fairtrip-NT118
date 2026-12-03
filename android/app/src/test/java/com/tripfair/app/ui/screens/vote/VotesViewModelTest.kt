package com.tripfair.app.ui.screens.vote

import com.tripfair.app.R
import com.tripfair.app.data.network.ApiError
import com.tripfair.app.data.network.ApiResult
import com.tripfair.app.data.trips.TripDetailDto
import com.tripfair.app.data.trips.VoteChoice
import com.tripfair.app.data.trips.VoteCommentDto
import com.tripfair.app.data.trips.VoteOptionDto
import com.tripfair.app.data.trips.VoteOptionListDto
import com.tripfair.app.ui.screens.trip.FakeTrips
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Keeps the votes of one member in memory, like the backend does for the caller. */
private class VotingTrips : FakeTrips() {
    var refusal: String? = null
    val added = mutableListOf<Pair<Int, Int>>()
    private var list = VoteOptionListDto(
        items = listOf(VoteOptionDto(1, 101, "Cầu Vàng", votes = 1), VoteOptionDto(2, 102, "Mỹ Khê", votes = 2, votedByMe = true)),
        memberCount = 3,
        ballotsSent = 1,
    )

    private fun answer(): ApiResult<VoteOptionListDto> = refusal?.let { ApiResult.Failure(ApiError(it)) } ?: ApiResult.Success(list)

    override suspend fun detail(tripId: Int): ApiResult<TripDetailDto> = ApiResult.Success(
        TripDetailDto(7, "GROUP", "Nhóm Huế", "Huế", "2026-12-12", "2026-12-13", 2, "DRAFT", 3, "OWNER", lodgingMode = "SELF"),
    )

    override suspend fun options(tripId: Int) = answer()

    override suspend fun setVote(tripId: Int, optionId: Int, choice: String): ApiResult<VoteOptionListDto> {
        if (refusal == null) {
            list = list.copy(
                items = list.items.map {
                    if (it.id != optionId) return@map it
                    val wants = it.wants - (if (it.myChoice == VoteChoice.WANT) 1 else 0) + (if (choice == VoteChoice.WANT) 1 else 0)
                    val noes = it.noes - (if (it.myChoice == VoteChoice.NO) 1 else 0) + (if (choice == VoteChoice.NO) 1 else 0)
                    it.copy(myChoice = choice, votedByMe = choice == VoteChoice.WANT, wants = wants, votes = wants, noes = noes, score = wants - noes)
                },
            )
        }
        return answer()
    }

    var deadline: String? = null

    override suspend fun openVoting(tripId: Int, deadline: String?): ApiResult<VoteOptionListDto> {
        this.deadline = deadline
        list = list.copy(votingStatus = "OPEN", mySentAt = null, ballotsSent = 0)
        return answer()
    }

    override suspend fun sendBallot(tripId: Int): ApiResult<VoteOptionListDto> {
        if (refusal == null) list = list.copy(ballotsSent = list.ballotsSent + 1, mySentAt = "2026-12-01T10:00:00.000Z")
        return answer()
    }

    val posted = mutableListOf<VoteCommentDto>()

    override suspend fun comments(tripId: Int, optionId: Int): ApiResult<List<VoteCommentDto>> = ApiResult.Success(posted.toList())

    override suspend fun addComment(tripId: Int, optionId: Int, text: String): ApiResult<List<VoteCommentDto>> {
        posted += VoteCommentDto(posted.size + 1, "Duy Đức", true, text, "2026-12-01T10:00:00.000Z")
        return ApiResult.Success(posted.toList())
    }

    override suspend fun addOption(tripId: Int, placeId: Int): ApiResult<VoteOptionListDto> {
        added += tripId to placeId
        return answer()
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class VotesViewModelTest {
    private val trips = VotingTrips()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `a choice is saved at once and the counts follow the backend`() {
        val viewModel = VotesViewModel(trips)
        viewModel.start(7)

        viewModel.choose(viewModel.votes!!.items.first(), VoteChoice.WANT)

        val first = viewModel.votes!!.items.first()
        assertTrue(first.votedByMe)
        assertEquals(2, first.wants)
        assertEquals("Nhóm Huế", viewModel.trip?.name)

        viewModel.choose(first, VoteChoice.NO)
        viewModel.votes!!.items.first().let {
            assertEquals(VoteChoice.NO, it.myChoice)
            assertEquals(1, it.wants)
            assertEquals(1, it.noes)
        }
    }

    @Test
    fun `choosing the current answer again sends nothing`() {
        val viewModel = VotesViewModel(trips)
        viewModel.start(7)
        trips.refusal = "VOTING_CLOSED"

        viewModel.choose(viewModel.votes!!.items[1], VoteChoice.WANT)

        assertEquals(null, viewModel.error)
    }

    @Test
    fun `the owner opens voting again`() {
        val viewModel = VotesViewModel(trips)
        viewModel.start(7)
        viewModel.send()

        viewModel.reopen("2026-12-10T00:00:00Z")

        assertEquals("2026-12-10T00:00:00Z", trips.deadline)
        assertEquals(null, viewModel.votes?.mySentAt)
        assertEquals("OPEN", viewModel.votes?.votingStatus)
    }

    @Test
    fun `a comment is posted and the option's count follows`() {
        val viewModel = VotesViewModel(trips)
        viewModel.start(7)
        val option = viewModel.votes!!.items.first()

        viewModel.openComments(option)
        assertEquals(emptyList<VoteCommentDto>(), viewModel.comments)

        viewModel.commentDraft = "  "
        viewModel.sendComment()
        assertTrue(trips.posted.isEmpty())

        viewModel.commentDraft = " Nên đi sáng sớm "
        viewModel.sendComment()

        assertEquals("Nên đi sáng sớm", viewModel.comments?.single()?.text)
        assertEquals("", viewModel.commentDraft)
        assertEquals(1, viewModel.votes!!.items.first { it.id == option.id }.commentCount)
    }

    @Test
    fun `sending the ballot marks it sent`() {
        val viewModel = VotesViewModel(trips)
        viewModel.start(7)

        viewModel.send()

        assertNotNull(viewModel.votes?.mySentAt)
        assertEquals(2, viewModel.votes?.ballotsSent)
    }

    @Test
    fun `a refused vote keeps the list and says why`() {
        val viewModel = VotesViewModel(trips)
        viewModel.start(7)
        trips.refusal = "BALLOT_ALREADY_SENT"

        viewModel.choose(viewModel.votes!!.items.first(), VoteChoice.WANT)

        assertFalse(viewModel.votes!!.items.first().votedByMe)
        assertEquals(R.string.trip_error_ballot_sent, viewModel.error)
    }
}

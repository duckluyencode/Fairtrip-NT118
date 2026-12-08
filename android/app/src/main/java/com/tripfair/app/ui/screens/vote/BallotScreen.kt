package com.tripfair.app.ui.screens.vote

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tripfair.app.R
import com.tripfair.app.data.trips.TripDetailDto
import com.tripfair.app.data.trips.VoteChoice
import com.tripfair.app.data.trips.VoteOptionDto
import com.tripfair.app.data.trips.VoteOptionListDto
import com.tripfair.app.ui.AppViewModelProvider
import com.tripfair.app.ui.components.EmptyState
import com.tripfair.app.ui.components.OutlineButton
import com.tripfair.app.ui.components.PrimaryButton
import com.tripfair.app.ui.components.TripFairTopBar
import com.tripfair.app.ui.sample.SampleTripPlan
import com.tripfair.app.ui.sample.SampleVote
import com.tripfair.app.ui.screens.trip.TripLoadScaffold
import com.tripfair.app.ui.screens.trip.voteDeadlineText
import com.tripfair.app.ui.theme.ThemePreviews
import com.tripfair.app.ui.theme.TripFairTheme

@Composable
fun BallotRoute(
    tripId: Int,
    onBack: () -> Unit,
    onAddPlace: () -> Unit,
    viewModel: VotesViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    LaunchedEffect(tripId) { viewModel.start(tripId) }
    val trip = viewModel.trip
    val votes = viewModel.votes
    if (trip == null || votes == null) {
        TripLoadScaffold(
            title = stringResource(R.string.ballot_title),
            loading = viewModel.loading,
            error = viewModel.error,
            onRetry = viewModel::load,
            onBack = onBack,
        )
        return
    }
    BallotScreen(
        trip = trip,
        votes = votes,
        busy = viewModel.busy,
        error = viewModel.error,
        onBack = onBack,
        onAddPlace = onAddPlace,
        onChoose = viewModel::choose,
        onSend = viewModel::send,
        onReopen = viewModel::reopen,
        onSuggest = viewModel::suggest,
        onComments = viewModel::openComments,
    )
    viewModel.commentsFor?.let { option ->
        CommentsDialog(
            placeName = option.name.orEmpty(),
            comments = viewModel.comments,
            draft = viewModel.commentDraft,
            busy = viewModel.busy,
            onDraft = { viewModel.commentDraft = it },
            onSend = viewModel::sendComment,
            onDismiss = viewModel::closeComments,
        )
    }
}

/**
 * "Bình chọn": a member answers "Muốn đi", "Sao cũng được" or "Không muốn" for each place
 * (each answer is saved), then sends the ballot. Places are ranked by wants minus noes;
 * nobody sees who chose what. Planning closes voting; the owner can open it again.
 */
@Composable
fun BallotScreen(
    trip: TripDetailDto,
    votes: VoteOptionListDto,
    busy: Boolean,
    @StringRes error: Int?,
    onBack: () -> Unit,
    onAddPlace: () -> Unit,
    onChoose: (VoteOptionDto, String) -> Unit,
    onSend: () -> Unit,
    onReopen: (deadline: String?) -> Unit,
    onSuggest: () -> Unit,
    onComments: (VoteOptionDto) -> Unit,
) {
    var reopening by rememberSaveable { mutableStateOf(false) }
    if (reopening) {
        ReopenVotingDialog(
            onConfirm = {
                reopening = false
                onReopen(it)
            },
            onDismiss = { reopening = false },
        )
    }
    val closed = votes.votingStatus == "CLOSED"
    val sent = votes.mySentAt != null
    val locked = closed || sent
    val picked = votes.items.count { it.myChoice == VoteChoice.WANT }

    Scaffold(
        topBar = { TripFairTopBar(title = stringResource(R.string.ballot_title), onBack = onBack) },
        bottomBar = {
            VoteActions(note = null) {
                error?.let { Text(text = stringResource(it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                if (closed) {
                    if (trip.isOwner) {
                        PrimaryButton(text = stringResource(R.string.ballot_reopen), onClick = { reopening = true }, height = 52.dp, enabled = !busy)
                    }
                } else {
                    if (!sent) {
                        PrimaryButton(
                            text = pluralStringResource(R.plurals.ballot_send, picked, picked),
                            onClick = onSend,
                            height = 52.dp,
                            enabled = !busy,
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            VoteTripHeader(trip = trip)
            when {
                closed -> VoteStatusBox(
                    icon = R.drawable.ic_circle_check,
                    title = stringResource(R.string.ballot_closed_title),
                    text = stringResource(R.string.ballot_closed_text),
                )
                sent -> VoteStatusBox(
                    icon = R.drawable.ic_circle_check,
                    title = stringResource(R.string.ballot_sent_title),
                    text = stringResource(R.string.ballot_sent_text),
                )
                else -> VoteStatusBox(
                    icon = R.drawable.ic_circle_check,
                    title = stringResource(R.string.ballot_open_title),
                    text = trip.voteDeadline?.let { stringResource(R.string.ballot_open_text, voteDeadlineText(it)) }
                        ?: stringResource(R.string.ballot_open_text_none),
                )
            }
            VoteProgress(sent = votes.ballotsSent, memberCount = votes.memberCount, deadline = trip.voteDeadline)
            if (!closed) {
                OutlineButton(
                    text = stringResource(R.string.ballot_add_place),
                    onClick = onAddPlace,
                    trailingIcon = R.drawable.ic_arrow_right,
                )
                if (trip.isOwner) {
                    OutlineButton(text = stringResource(R.string.ballot_suggest), onClick = { if (!busy) onSuggest() })
                }
            }
            Text(text = stringResource(R.string.ballot_options), style = MaterialTheme.typography.titleMedium)
            if (votes.items.isEmpty()) EmptyState(text = stringResource(R.string.vote_empty))
            votes.items.forEach { option ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.shapes.medium)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    VoteOptionCard(option = option) {
                        Text(
                            text = stringResource(R.string.ballot_rank_line, option.rank, option.wants, option.noes),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Text(
                            text = proposalLine(option),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    ChoiceRow(
                        option = option,
                        // A sent ballot or closed voting is read-only.
                        enabled = !locked && !busy,
                        onChoose = { onChoose(option, it) },
                    )
                    TextButton(onClick = { onComments(option) }, modifier = Modifier.align(Alignment.End)) {
                        Text(text = pluralStringResource(R.plurals.ballot_comments, option.commentCount, option.commentCount))
                    }
                }
            }
        }
    }
}

/** Who proposed the place, or that the app suggested it; "Bắt buộc" when a need made it a must. */
@Composable
private fun proposalLine(option: VoteOptionDto): String {
    val who = if (option.source == "APP" || option.proposedBy.isEmpty()) {
        stringResource(R.string.ballot_source_app)
    } else {
        stringResource(R.string.ballot_source_by, option.proposedBy.distinct().joinToString())
    }
    return if (option.mustVisit) "${stringResource(R.string.ballot_must_visit)} · $who" else who
}

@Composable
private fun ChoiceRow(option: VoteOptionDto, enabled: Boolean, onChoose: (String) -> Unit) {
    val labels = mapOf(
        VoteChoice.WANT to stringResource(R.string.ballot_choice_want),
        VoteChoice.NEUTRAL to stringResource(R.string.ballot_choice_neutral),
        VoteChoice.NO to stringResource(R.string.ballot_choice_no),
    )
    val place = stringResource(R.string.cd_vote_pick, option.name.orEmpty())
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        VoteChoice.all.forEachIndexed { index, choice ->
            val label = labels.getValue(choice)
            SegmentedButton(
                selected = option.myChoice == choice,
                onClick = { onChoose(choice) },
                enabled = enabled,
                shape = SegmentedButtonDefaults.itemShape(index = index, count = VoteChoice.all.size),
                modifier = Modifier.semantics { contentDescription = "$place: $label" },
                label = { Text(text = label, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            )
        }
    }
}

@ThemePreviews
@Composable
private fun BallotScreenPreview() {
    TripFairTheme {
        BallotScreen(
            trip = SampleTripPlan.trip, votes = SampleVote.votes, busy = false, error = null,
            onBack = {}, onAddPlace = {}, onChoose = { _, _ -> }, onSend = {}, onReopen = {}, onSuggest = {}, onComments = {},
        )
    }
}

@ThemePreviews
@Composable
private fun BallotClosedPreview() {
    TripFairTheme {
        BallotScreen(
            trip = SampleTripPlan.trip, votes = SampleVote.votes.copy(votingStatus = "CLOSED", ballotsSent = 3),
            busy = false, error = null, onBack = {}, onAddPlace = {}, onChoose = { _, _ -> }, onSend = {}, onReopen = {}, onSuggest = {}, onComments = {},
        )
    }
}

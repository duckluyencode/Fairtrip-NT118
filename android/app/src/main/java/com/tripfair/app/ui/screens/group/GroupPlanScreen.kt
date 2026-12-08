package com.tripfair.app.ui.screens.group

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tripfair.app.R
import com.tripfair.app.data.trips.TripDetailDto
import com.tripfair.app.ui.AppViewModelProvider
import com.tripfair.app.ui.components.ConfirmDialog
import com.tripfair.app.ui.components.OutlineButton
import com.tripfair.app.ui.components.PrimaryButton
import com.tripfair.app.ui.components.TopBarTextAction
import com.tripfair.app.ui.components.TripFairTopBar
import com.tripfair.app.ui.components.formatVnd
import com.tripfair.app.ui.sample.SampleTripPlan
import com.tripfair.app.ui.screens.trip.TripLoadScaffold
import com.tripfair.app.ui.screens.trip.voteDeadlineText
import com.tripfair.app.ui.theme.ThemePreviews
import com.tripfair.app.ui.theme.TripFairTheme

@Composable
fun GroupPlanRoute(
    tripId: Int,
    onBack: () -> Unit,
    onInvite: () -> Unit,
    onEditBudget: () -> Unit,
    onStartVote: () -> Unit,
    onNeeds: () -> Unit,
    onViewResult: () -> Unit,
    onRemoved: () -> Unit,
    onSettings: () -> Unit,
    viewModel: TripDetailViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    LaunchedEffect(tripId) { viewModel.start(tripId) }
    LaunchedEffect(viewModel.removed) {
        if (viewModel.removed) onRemoved()
    }
    val trip = viewModel.trip
    if (trip == null) {
        TripLoadScaffold(
            title = stringResource(R.string.groups_title),
            loading = viewModel.loading,
            error = viewModel.error,
            onRetry = viewModel::load,
            onBack = onBack,
        )
        return
    }
    GroupPlanScreen(
        trip = trip,
        error = viewModel.error,
        onRemove = viewModel::remove,
        onBack = onBack,
        onInvite = onInvite,
        onEditBudget = onEditBudget,
        onStartVote = onStartVote,
        onNeeds = onNeeds,
        onViewResult = onViewResult,
        onSettings = onSettings,
    )
}

/** "Lập kế hoạch nhóm": the members, their interests, your own budget and the vote kickoff. */
@Composable
fun GroupPlanScreen(
    trip: TripDetailDto,
    @StringRes error: Int?,
    onRemove: () -> Unit,
    onBack: () -> Unit,
    onInvite: () -> Unit,
    onEditBudget: () -> Unit,
    onStartVote: () -> Unit,
    onNeeds: () -> Unit,
    onViewResult: () -> Unit,
    onSettings: () -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    var confirmRemove by rememberSaveable { mutableStateOf(false) }
    if (confirmRemove) {
        ConfirmDialog(
            title = stringResource(if (trip.isOwner) R.string.trip_delete_title else R.string.group_leave_title),
            text = stringResource(if (trip.isOwner) R.string.trip_delete_text else R.string.group_leave_text),
            confirmLabel = stringResource(if (trip.isOwner) R.string.group_delete else R.string.group_leave),
            dismissLabel = stringResource(R.string.action_cancel),
            onConfirm = {
                confirmRemove = false
                onRemove()
            },
            onDismiss = { confirmRemove = false },
            confirmColor = colors.error,
        )
    }
    Scaffold(
        topBar = {
            TripFairTopBar(title = trip.name ?: trip.city, onBack = onBack) {
                TopBarTextAction(text = stringResource(R.string.create_group_invite), onClick = onInvite)
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.primaryContainer, MaterialTheme.shapes.small)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(painter = painterResource(R.drawable.ic_person_tick), contentDescription = null, tint = colors.primary, modifier = Modifier.size(18.dp))
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    if (trip.memberCount > 1) {
                        Text(
                            text = pluralStringResource(R.plurals.plan_members_title, trip.memberCount, trip.memberCount),
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.primary,
                        )
                        Text(text = stringResource(R.string.plan_members_text), style = MaterialTheme.typography.bodySmall, color = colors.primary)
                    } else {
                        Text(text = stringResource(R.string.plan_alone_title), style = MaterialTheme.typography.bodyLarge, color = colors.primary)
                        Text(
                            text = stringResource(R.string.plan_alone_text, trip.inviteCode.orEmpty()),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.primary,
                        )
                    }
                }
            }
            val nextAction = when {
                trip.isPlanned -> R.string.plan_view_result to onViewResult
                trip.memberCount <= 1 -> R.string.plan_invite_members to onInvite
                else -> R.string.plan_start_vote to onStartVote
            }
            PrimaryButton(text = stringResource(nextAction.first), onClick = nextAction.second, height = 52.dp)
            if (!trip.isPlanned && trip.memberCount <= 1) {
                TextButton(onClick = onStartVote) { Text(stringResource(R.string.plan_start_vote)) }
            }
            Text(
                text = stringResource(R.string.groups_budgets),
                style = MaterialTheme.typography.headlineSmall.copy(fontSize = 20.sp, letterSpacing = 0.sp),
            )
            trip.members.forEachIndexed { index, member ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surfaceContainerLow, MaterialTheme.shapes.small)
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    MemberAvatar(index = index, size = 44.dp, initial = member.fullName.trim().split(" ").lastOrNull()?.take(1))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (member.isMe) stringResource(R.string.member_you, member.fullName) else member.fullName,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Text(
                            text = if (member.isOwner) {
                                "${stringResource(R.string.member_leader)} · ${interestsText(member.interests)}"
                            } else {
                                interestsText(member.interests)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    // Only your own budget is shown; everyone set one when joining, but it stays private.
                    MemberBadge(text = member.budget?.let { formatVnd(it) } ?: stringResource(R.string.plan_budget_set), large = true)
                }
            }
            FairnessNote(text = stringResource(R.string.plan_fairness_note))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surfaceContainerLow, MaterialTheme.shapes.small)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = stringResource(R.string.plan_vote_deadline), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Text(
                    text = trip.voteDeadline?.let { voteDeadlineText(it) } ?: stringResource(R.string.plan_vote_deadline_none),
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                    color = colors.primary,
                )
            }
            OutlineButton(text = stringResource(R.string.plan_edit_budget), onClick = onEditBudget, trailingIcon = R.drawable.ic_arrow_right)
            OutlineButton(text = stringResource(R.string.plan_needs), onClick = onNeeds, trailingIcon = R.drawable.ic_arrow_right)
            OutlineButton(text = stringResource(R.string.plan_settings), onClick = onSettings, trailingIcon = R.drawable.ic_arrow_right)
            error?.let { Text(text = stringResource(it), style = MaterialTheme.typography.bodySmall, color = colors.error) }
            Text(
                text = stringResource(if (trip.isOwner) R.string.group_delete else R.string.group_leave),
                style = MaterialTheme.typography.labelLarge,
                color = colors.error,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .clickable(role = Role.Button) { confirmRemove = true }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}

@ThemePreviews
@Composable
private fun GroupPlanScreenPreview() {
    TripFairTheme {
        GroupPlanScreen(trip = SampleTripPlan.trip, error = null, onRemove = {}, onBack = {}, onInvite = {}, onEditBudget = {}, onStartVote = {}, onNeeds = {}, onViewResult = {})
    }
}

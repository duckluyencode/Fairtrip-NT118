package com.tripfair.app.ui.screens.vote

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.tripfair.app.R
import com.tripfair.app.data.trips.VoteCommentDto
import com.tripfair.app.ui.components.TripFairChip
import com.tripfair.app.ui.screens.trip.voteDeadlineText
import com.tripfair.app.ui.theme.ThemePreviews
import com.tripfair.app.ui.theme.TripFairTheme
import java.time.Instant
import java.time.temporal.ChronoUnit

/** Deadline choices when the owner reopens voting, in days; null is "Không giới hạn". */
private val DEADLINE_DAYS = listOf<Int?>(null, 1, 3, 7)

/** Owner: confirms reopening voting and picks a new deadline. */
@Composable
fun ReopenVotingDialog(onConfirm: (deadline: String?) -> Unit, onDismiss: () -> Unit) {
    var days by rememberSaveable { mutableStateOf<Int?>(1) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.ballot_reopen_title), style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(text = stringResource(R.string.ballot_reopen_text), style = MaterialTheme.typography.bodyMedium)
                Text(text = stringResource(R.string.ballot_reopen_deadline), style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DEADLINE_DAYS.forEach { choice ->
                        TripFairChip(
                            text = choice?.let { stringResource(R.string.ballot_deadline_days, it) }
                                ?: stringResource(R.string.plan_vote_deadline_none),
                            selected = days == choice,
                            onClick = { days = choice },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(days?.let { Instant.now().plus(it.toLong(), ChronoUnit.DAYS).toString() }) }) {
                Text(text = stringResource(R.string.ballot_reopen_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(text = stringResource(R.string.action_cancel)) }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
    )
}

/** "Góp ý" of one place, oldest first, with a field to add one. */
@Composable
fun CommentsDialog(
    placeName: String,
    comments: List<VoteCommentDto>?,
    draft: String,
    busy: Boolean,
    onDraft: (String) -> Unit,
    onSend: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.ballot_comments_title, placeName), style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    when {
                        comments == null -> CircularProgressIndicator(modifier = Modifier.size(24.dp).align(Alignment.CenterHorizontally))
                        comments.isEmpty() -> Text(
                            text = stringResource(R.string.ballot_comments_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                        else -> comments.forEach { comment ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "${if (comment.isMine) stringResource(R.string.ballot_comment_you) else comment.author} · ${voteDeadlineText(comment.createdAt)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurfaceVariant,
                                )
                                Text(text = comment.text, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { onDraft(it.take(500)) },
                        placeholder = { Text(text = stringResource(R.string.ballot_comment_placeholder)) },
                        modifier = Modifier.weight(1f),
                        maxLines = 3,
                    )
                    TextButton(onClick = onSend, enabled = draft.isNotBlank() && !busy) {
                        Text(text = stringResource(R.string.ballot_comment_send))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(text = stringResource(R.string.action_close)) }
        },
        containerColor = colors.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
    )
}

@ThemePreviews
@Composable
private fun CommentsDialogPreview() {
    TripFairTheme {
        CommentsDialog(
            placeName = "Cầu Vàng",
            comments = listOf(
                VoteCommentDto(1, "Minh", false, "Đi buổi sáng cho đỡ đông nhé", "2026-12-01T03:00:00.000Z"),
                VoteCommentDto(2, "Duy Đức", true, "Ok, mình đặt vé trước", "2026-12-01T04:00:00.000Z"),
            ),
            draft = "",
            busy = false,
            onDraft = {},
            onSend = {},
            onDismiss = {},
        )
    }
}

package com.tripfair.app.ui.screens.expenses

import androidx.compose.ui.res.stringResource
import com.tripfair.app.R
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.tripfair.app.data.trips.TripMemberDto
import com.tripfair.app.ui.components.ListCard
import com.tripfair.app.ui.components.ListDivider
import com.tripfair.app.ui.components.TripFairTopBar
import com.tripfair.app.ui.components.formatVnd
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

private val expenseTimeFormat = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")

internal fun formatExpenseTime(iso: String): String =
    Instant.parse(iso).atZone(ZoneId.systemDefault()).format(expenseTimeFormat)

@Composable
fun ExpenseTimePicker(
    label: String,
    iso: String?,
    enabled: Boolean,
    onSelected: (String) -> Unit,
) {
    val context = LocalContext.current
    TextButton(
        enabled = enabled,
        onClick = {
            val zone = ZoneId.systemDefault()
            val initial = iso?.let { Instant.parse(it).atZone(zone) } ?: ZonedDateTime.now(zone)
            DatePickerDialog(context, { _, year, month, day ->
                val date = LocalDate.of(year, month + 1, day)
                TimePickerDialog(context, { _, hour, minute ->
                    val selected = date.atTime(hour, minute).atZone(zone).toInstant()
                    onSelected(selected.toString())
                }, initial.hour, initial.minute, true).show()
            }, initial.year, initial.monthValue - 1, initial.dayOfMonth).apply {
                datePicker.maxDate = System.currentTimeMillis()
            }.show()
        },
    ) {
        val time = iso?.let(::formatExpenseTime) ?: stringResource(R.string.settlement_now)
        Text(stringResource(R.string.expense_time_value, label, time))
    }
}

@Composable
fun SettlementScreen(
    tripId: Int,
    members: List<TripMemberDto>,
    onBack: () -> Unit,
    viewModel: ExpensesViewModel,
) {
    var cutoff by rememberSaveable(tripId) { mutableStateOf<String?>(null) }
    val busy = viewModel.settlementBusy
    val legalCutoff = cutoff?.let { !Instant.parse(it).isAfter(Instant.now()) } ?: true
    val me = members.firstOrNull { it.isMe }?.memberId
    val names = members.associate { it.memberId to it.fullName }
    fun name(id: Int) = names[id] ?: "Thành viên #$id"

    BackHandler(onBack = onBack)
    LaunchedEffect(tripId) { viewModel.loadSettlements(tripId) }
    Scaffold(
        topBar = { TripFairTopBar(title = stringResource(R.string.settlement_title), onBack = onBack) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                ExpenseTimePicker(stringResource(R.string.settlement_cutoff), cutoff, !busy) { cutoff = it }
                Button(
                    enabled = !busy && legalCutoff,
                    onClick = { viewModel.settle(tripId, cutoff ?: Instant.now().toString()) },
                ) { Text(stringResource(R.string.settlement_create)) }
                if (!legalCutoff) Text(stringResource(R.string.settlement_future))
                if (busy) CircularProgressIndicator()
                viewModel.settlementError?.let {
                    Text(stringResource(it), color = MaterialTheme.colorScheme.error)
                    TextButton(enabled = !busy, onClick = { viewModel.loadSettlements(tripId) }) {
                        Text(stringResource(R.string.settlement_reload))
                    }
                }
                if (!busy && viewModel.settlements.isEmpty()) Text(stringResource(R.string.settlement_empty))
            }
            items(viewModel.settlements, key = { it.id }) { settlement ->
                ListCard(contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            stringResource(R.string.settlement_cutoff_value, formatExpenseTime(settlement.cutoffAt)),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        if (settlement.transfers.isEmpty()) Text(stringResource(R.string.settlement_no_transfers))
                        settlement.transfers.forEachIndexed { index, transfer ->
                            if (index > 0) ListDivider()
                            Text(
                                stringResource(
                                    R.string.settlement_transfer_value,
                                    name(transfer.fromMemberId),
                                    name(transfer.toMemberId),
                                    formatVnd(transfer.amount),
                                ),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            when {
                                transfer.paidAt != null -> Text(
                                    stringResource(R.string.settlement_paid),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                transfer.fromMemberId == me -> TextButton(
                                    enabled = !busy,
                                    onClick = { viewModel.markPaid(tripId, settlement.id, transfer.id) },
                                ) { Text(stringResource(R.string.settlement_mark_paid)) }
                                else -> Text(
                                    stringResource(R.string.settlement_unpaid),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

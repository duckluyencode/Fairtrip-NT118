package com.tripfair.app.ui.screens.expenses

import androidx.compose.ui.res.stringResource
import com.tripfair.app.R
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tripfair.app.data.trips.TripMemberDto
import com.tripfair.app.ui.AppViewModelProvider
import com.tripfair.app.ui.components.ListCard
import com.tripfair.app.ui.components.TripFairTopBar
import com.tripfair.app.ui.components.formatVnd
import com.tripfair.app.ui.components.PriceFeedbackDialog
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

@Composable
fun ExpensesRoute(
    tripId: Int,
    members: List<TripMemberDto>,
    places: Map<Int, String>,
    onBack: () -> Unit,
    viewModel: ExpensesViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    BackHandler(onBack = onBack)
    LaunchedEffect(tripId) {
        viewModel.load(tripId)
    }
    var showSettlements by rememberSaveable(tripId) { mutableStateOf(false) }
    var sharingPlaceId by rememberSaveable(tripId) { mutableStateOf<Int?>(null) }
    var addingExpense by rememberSaveable(tripId) { mutableStateOf(false) }

    LaunchedEffect(viewModel.saved) {
        if (viewModel.saved) {
            addingExpense = false
            viewModel.clearSaveResult()
        }
    }

    if (addingExpense) {
        AddExpenseScreen(
            members = members,
            places = places,
            saving = viewModel.saving,
            saveFailed = viewModel.saveFailed,
            onBack = { addingExpense = false },
            onSave = { request -> viewModel.createExpense(tripId, request) },
        )
        return
    }
    if (showSettlements) {
        SettlementScreen(tripId, members, onBack = { showSettlements = false }, viewModel = viewModel)
        return
    }

    sharingPlaceId?.let { placeId ->
        PriceFeedbackDialog(
            title = stringResource(R.string.expense_share_price_title),
            onDismiss = { sharingPlaceId = null },
            onSubmit = { viewModel.sharePrice(placeId, it.toLong()) },
        )
    }
    val namesById = members.associate { it.memberId to it.fullName }

    Scaffold(
        topBar = { TripFairTopBar(title = stringResource(R.string.expenses_title), onBack = onBack) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    modifier = Modifier.weight(1f),
                    enabled = !viewModel.loading,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
                    onClick = {
                        viewModel.clearSaveResult()
                        addingExpense = true
                    },
                ) {
                    Text(stringResource(R.string.expenses_add))
                }
                OutlinedButton(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
                    onClick = { showSettlements = true },
                ) {
                    Text(stringResource(R.string.settlement_title))
                }
            }
            when {
                viewModel.loading -> CircularProgressIndicator()
                viewModel.loadFailed -> {
                    Text(stringResource(R.string.expenses_load_failed))
                    TextButton(onClick = { viewModel.load(tripId) }) {
                        Text(stringResource(R.string.action_retry))
                    }
                }
                viewModel.expenses.isEmpty() -> Text(stringResource(R.string.expenses_empty))
                else -> LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(viewModel.expenses, key = { it.id }) { expense ->
                        val payer = namesById[expense.payerMemberId]
                            ?: stringResource(R.string.expenses_member_number, expense.payerMemberId)

                        ListCard(contentPadding = PaddingValues(14.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(
                                    text = expense.title,
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = formatVnd(expense.amount),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = stringResource(
                                        R.string.expenses_payer_and_date, payer, formatExpenseTime(expense.occurredAt),
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (expense.source == "ESTIMATED") {
                                    Text(
                                        stringResource(R.string.expenses_estimated),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (expense.settlementId != null) {
                                    Text(
                                        stringResource(R.string.expense_settled),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                val placeId = expense.placeId
                                if (placeId != null && expense.source == "MANUAL") {
                                    TextButton(onClick = { sharingPlaceId = placeId }) {
                                        Text(stringResource(R.string.expense_share_price))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
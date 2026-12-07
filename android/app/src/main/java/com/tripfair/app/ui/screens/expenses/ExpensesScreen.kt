package com.tripfair.app.ui.screens.expenses

import androidx.compose.ui.res.stringResource
import com.tripfair.app.R
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
        topBar = { TripFairTopBar(title = "Sổ chi tiêu", onBack = onBack) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TextButton(
                enabled = !viewModel.loading,
                onClick = {
                    viewModel.clearSaveResult()
                    addingExpense = true
                },
            ) {
                Text("Thêm khoản chi")
            }
            TextButton(onClick = { showSettlements = true }) { Text(stringResource(R.string.settlement_title)) }
            when {
                viewModel.loading -> CircularProgressIndicator()
                viewModel.loadFailed -> {
                    Text("Không tải được sổ chi tiêu.")
                    TextButton(onClick = { viewModel.load(tripId) }) {
                        Text("Thử lại")
                    }
                }
                viewModel.expenses.isEmpty() -> Text("Chưa có khoản chi.")
                else -> LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(viewModel.expenses, key = { it.id }) { expense ->
                        val payer = namesById[expense.payerMemberId]
                            ?: "Thành viên #${expense.payerMemberId}"

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = expense.title,
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(formatVnd(expense.amount))
                            Text("Người ứng: $payer")
                            Text(formatExpenseTime(expense.occurredAt))
                            if (expense.source == "ESTIMATED") {
                                Text("Chi phí ước tính")
                            }
                            if (expense.settlementId != null) Text(stringResource(R.string.expense_settled))
                            val placeId = expense.placeId
                            if (placeId != null && expense.source == "MANUAL") {
                                TextButton(onClick = { sharingPlaceId = placeId }) {
                                    Text(stringResource(R.string.expense_share_price))
                                }
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }
        }
    }
}
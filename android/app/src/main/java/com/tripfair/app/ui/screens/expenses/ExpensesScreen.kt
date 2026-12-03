package com.tripfair.app.ui.screens.expenses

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

@Composable
fun ExpensesRoute(
    tripId: Int,
    members: List<TripMemberDto>,
    onBack: () -> Unit,
    viewModel: ExpensesViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    BackHandler(onBack = onBack)
    LaunchedEffect(tripId) {
        viewModel.load(tripId)
    }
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
            saving = viewModel.saving,
            saveFailed = viewModel.saveFailed,
            onBack = { addingExpense = false },
            onSave = { request -> viewModel.createExpense(tripId, request) },
        )
        return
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
                            if (expense.source == "ESTIMATED") {
                                Text("Chi phí ước tính")
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }
        }
    }
}
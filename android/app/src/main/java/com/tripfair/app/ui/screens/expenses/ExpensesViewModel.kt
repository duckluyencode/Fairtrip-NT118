package com.tripfair.app.ui.screens.expenses

import androidx.compose.runtime.getValue
import com.tripfair.app.R
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tripfair.app.data.network.ApiResult
import com.tripfair.app.data.places.PlacesRepository
import com.tripfair.app.data.trips.SettlementDto
import com.tripfair.app.data.trips.ExpenseDto
import com.tripfair.app.data.trips.TripsRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import com.tripfair.app.data.trips.CreateExpenseRequest

class ExpensesViewModel(
    private val trips: TripsRepository,
    private val places: PlacesRepository,
) : ViewModel() {
    var settlements by mutableStateOf<List<SettlementDto>>(emptyList())
        private set

    var settlementBusy by mutableStateOf(false)
        private set

    var settlementError by mutableStateOf<Int?>(null)
        private set

    fun loadSettlements(tripId: Int) = changeSettlements {
        when (val result = trips.settlements(tripId)) {
            is ApiResult.Success -> settlements = result.value
            is ApiResult.Failure -> settlementError = R.string.settlement_load_failed
        }
    }

    fun settle(tripId: Int, cutoffAt: String) = changeSettlements {
        when (val result = trips.settle(tripId, cutoffAt)) {
            is ApiResult.Success -> {
                settlements = listOf(result.value) + settlements
                load(tripId)
            }
            is ApiResult.Failure -> settlementError = R.string.settlement_create_failed
        }
    }

    fun markPaid(tripId: Int, settlementId: Int, transferId: Int) = changeSettlements {
        when (val result = trips.markTransferPaid(tripId, settlementId, transferId)) {
            is ApiResult.Success -> settlements = settlements.map { settlement ->
                if (settlement.id != settlementId) settlement else settlement.copy(
                    transfers = settlement.transfers.map {
                        if (it.id == transferId) result.value else it
                    },
                )
            }
            is ApiResult.Failure -> settlementError = R.string.settlement_paid_failed
        }
    }

    private fun changeSettlements(action: suspend () -> Unit) {
        if (settlementBusy) return
        settlementBusy = true
        settlementError = null
        viewModelScope.launch {
            try {
                action()
            } finally {
                settlementBusy = false
            }
        }
    }

    suspend fun sharePrice(placeId: Int, amount: Long): Boolean =
        places.contributePrice(placeId, amount) is ApiResult.Success

    var expenses by mutableStateOf<List<ExpenseDto>>(emptyList())
        private set

    var loading by mutableStateOf(true)
        private set

    var loadFailed by mutableStateOf(false)
        private set

    private var loadJob: Job? = null
    var saving by mutableStateOf(false)
        private set

    var saveFailed by mutableStateOf(false)
        private set

    var saved by mutableStateOf(false)
        private set

    fun clearSaveResult() {
        saved = false
        saveFailed = false
    }

    fun createExpense(tripId: Int, request: CreateExpenseRequest) {
        if (saving) return

        saving = true
        clearSaveResult()

        viewModelScope.launch {
            try {
                when (val result = trips.createExpense(tripId, request)) {
                    is ApiResult.Success -> {
                        expenses = listOf(result.value) + expenses
                        saved = true
                    }
                    is ApiResult.Failure -> saveFailed = true
                }
            } finally {
                saving = false
            }
        }
    }
    fun load(tripId: Int) {
        loadJob?.cancel()
        loading = true
        loadFailed = false

        loadJob = viewModelScope.launch {
            when (val result = trips.expenses(tripId)) {
                is ApiResult.Success -> expenses = result.value
                is ApiResult.Failure -> loadFailed = true
            }
            loading = false
        }
    }
}
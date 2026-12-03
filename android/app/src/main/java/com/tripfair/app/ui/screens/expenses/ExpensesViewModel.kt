package com.tripfair.app.ui.screens.expenses

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tripfair.app.data.network.ApiResult
import com.tripfair.app.data.trips.ExpenseDto
import com.tripfair.app.data.trips.TripsRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import com.tripfair.app.data.trips.CreateExpenseRequest

class ExpensesViewModel(private val trips: TripsRepository) : ViewModel() {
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
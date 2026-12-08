package com.tripfair.app.ui.screens.trip

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tripfair.app.R
import com.tripfair.app.data.network.ApiResult
import com.tripfair.app.data.trips.TripChecklistItem
import com.tripfair.app.data.trips.TripChecklistRepository
import com.tripfair.app.ui.AppViewModelProvider
import com.tripfair.app.ui.components.ConfirmDialog
import com.tripfair.app.ui.components.EmptyState
import com.tripfair.app.ui.components.ErrorState
import com.tripfair.app.ui.components.ListCard
import com.tripfair.app.ui.components.LoadingState
import com.tripfair.app.ui.components.TopBarTextAction
import com.tripfair.app.ui.components.TripFairTopBar
import kotlinx.coroutines.launch

class TripChecklistViewModel(private val repository: TripChecklistRepository) : ViewModel() {
    var entries by mutableStateOf<List<TripChecklistItem>?>(null)
        private set
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf(false)
        private set

    fun load(tripId: Int) = runRequest {
        when (val result = repository.list(tripId)) {
            is ApiResult.Success -> entries = result.value
            is ApiResult.Failure -> error = true
        }
    }

    fun add(tripId: Int, title: String, onAdded: () -> Unit) = runRequest {
        when (val result = repository.add(tripId, title)) {
            is ApiResult.Success -> {
                entries = entries.orEmpty() + result.value
                onAdded()
            }
            is ApiResult.Failure -> error = true
        }
    }

    fun check(tripId: Int, item: TripChecklistItem, checked: Boolean) = runRequest {
        when (repository.check(tripId, item.id, checked)) {
            is ApiResult.Success -> entries = entries.orEmpty().map {
                if (it.id == item.id) it.copy(checked = checked) else it
            }
            is ApiResult.Failure -> error = true
        }
    }

    fun remove(tripId: Int, item: TripChecklistItem) = runRequest {
        when (repository.remove(tripId, item.id)) {
            is ApiResult.Success -> entries = entries.orEmpty().filterNot { it.id == item.id }
            is ApiResult.Failure -> error = true
        }
    }

    private fun runRequest(request: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = false
        viewModelScope.launch {
            try {
                request()
            } finally {
                busy = false
            }
        }
    }
}

@Composable
fun TripChecklistRoute(
    tripId: Int,
    onBack: () -> Unit,
    viewModel: TripChecklistViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    LaunchedEffect(tripId) { viewModel.load(tripId) }
    var draft by rememberSaveable(tripId) { mutableStateOf("") }
    var deleteId by rememberSaveable(tripId) { mutableStateOf<Int?>(null) }
    val items = viewModel.entries
    items?.firstOrNull { it.id == deleteId }?.let { item ->
        ConfirmDialog(
            title = stringResource(R.string.trip_checklist_remove_title),
            text = item.title,
            confirmLabel = stringResource(R.string.trip_checklist_remove),
            dismissLabel = stringResource(R.string.action_cancel),
            onConfirm = {
                deleteId = null
                viewModel.remove(tripId, item)
            },
            onDismiss = { deleteId = null },
            confirmColor = MaterialTheme.colorScheme.error,
        )
    }

    Scaffold(topBar = {
        TripFairTopBar(title = stringResource(R.string.trip_checklist_title), onBack = onBack) {
            if (!viewModel.busy) {
                TopBarTextAction(text = stringResource(R.string.trip_checklist_reload), onClick = { viewModel.load(tripId) })
            }
        }
    }) { insets ->
        LazyColumn(
            modifier = Modifier
                .padding(insets)
                .fillMaxSize()
                .imePadding()
                .padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (items == null) {
                item {
                    if (viewModel.error) {
                        ErrorState(stringResource(R.string.trip_checklist_error), onRetry = { viewModel.load(tripId) })
                    } else {
                        LoadingState()
                    }
                }
            } else {
                item {
                    Text(
                        text = stringResource(R.string.trip_checklist_progress, items.count { it.checked }, items.size),
                        modifier = Modifier.padding(top = 10.dp),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = draft,
                            onValueChange = { if (it.length <= 120) draft = it },
                            label = { Text(stringResource(R.string.trip_checklist_item)) },
                            modifier = Modifier.weight(1f),
                            enabled = !viewModel.busy,
                            singleLine = true,
                        )
                        TextButton(
                            onClick = { viewModel.add(tripId, draft.trim()) { draft = "" } },
                            enabled = draft.isNotBlank() && !viewModel.busy,
                        ) {
                            Text(stringResource(R.string.trip_checklist_add))
                        }
                    }
                }
                if (viewModel.error) {
                    item {
                        Text(
                            text = stringResource(R.string.trip_checklist_error),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                if (items.isEmpty()) {
                    item { EmptyState(stringResource(R.string.trip_checklist_empty)) }
                }
                items(items, key = { it.id }) { entry ->
                    ListCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Row(
                                modifier = Modifier.weight(1f).toggleable(
                                    value = entry.checked,
                                    enabled = !viewModel.busy,
                                    role = Role.Checkbox,
                                    onValueChange = { viewModel.check(tripId, entry, it) },
                                ).padding(vertical = 12.dp, horizontal = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(checked = entry.checked, onCheckedChange = null, enabled = !viewModel.busy)
                                Text(
                                    text = entry.title,
                                    textDecoration = if (entry.checked) TextDecoration.LineThrough else null,
                                )
                            }
                            TextButton(onClick = { deleteId = entry.id }, enabled = !viewModel.busy) {
                                Text(stringResource(R.string.trip_checklist_remove))
                            }
                        }
                    }
                }
            }
        }
    }
}

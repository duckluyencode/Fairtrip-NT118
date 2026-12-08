package com.tripfair.app.ui.screens.vote

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tripfair.app.R
import com.tripfair.app.data.places.PlaceSummaryDto
import com.tripfair.app.data.trips.NeedCategory
import com.tripfair.app.data.trips.TripNeedDto
import com.tripfair.app.ui.AppViewModelProvider
import com.tripfair.app.ui.components.EmptyState
import com.tripfair.app.ui.components.LabeledTextField
import com.tripfair.app.ui.components.OutlineButton
import com.tripfair.app.ui.components.PlacePlaceholder
import com.tripfair.app.ui.components.PrimaryButton
import com.tripfair.app.ui.components.TripFairChip
import com.tripfair.app.ui.components.TripFairTopBar
import com.tripfair.app.ui.screens.trip.TripLoadScaffold
import com.tripfair.app.ui.theme.ThemePreviews
import com.tripfair.app.ui.theme.TripFairTheme

@StringRes
fun needCategoryLabel(category: String): Int = when (category) {
    NeedCategory.SCENIC -> R.string.need_category_scenic
    NeedCategory.FOOD -> R.string.need_category_food
    NeedCategory.FUN -> R.string.need_category_fun
    NeedCategory.CULTURE -> R.string.need_category_culture
    NeedCategory.SHOPPING -> R.string.need_category_shopping
    NeedCategory.RELAX -> R.string.need_category_relax
    NeedCategory.EXPERIENCE -> R.string.need_category_experience
    else -> R.string.need_category_other
}

@Composable
fun NeedsRoute(
    tripId: Int,
    onBack: () -> Unit,
    viewModel: NeedsViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    LaunchedEffect(tripId) { viewModel.start(tripId) }
    val needs = viewModel.needs
    if (needs == null) {
        TripLoadScaffold(
            title = stringResource(R.string.needs_title),
            loading = viewModel.loading,
            error = viewModel.error,
            onRetry = viewModel::load,
            onBack = onBack,
        )
        return
    }
    NeedsScreen(
        needs = needs,
        category = viewModel.category,
        text = viewModel.text,
        timeHint = viewModel.timeHint,
        canAdd = viewModel.canAdd,
        busy = viewModel.busy,
        error = viewModel.error,
        openNeedId = viewModel.openNeedId,
        suggestions = viewModel.suggestions?.filterNot { it.id in viewModel.handled },
        onBack = onBack,
        onCategory = { viewModel.category = it },
        onText = { viewModel.text = it },
        onTimeHint = { viewModel.timeHint = it },
        onAdd = viewModel::add,
        onDelete = viewModel::delete,
        onOpen = viewModel::open,
        onPick = viewModel::pick,
        onSkip = viewModel::skip,
    )
}

/**
 * "Mô tả nhu cầu": the form for a new line, then every member's lines. Under your own lines,
 * "Tìm điểm" shows up to five places with "Bắt buộc", "Muốn đi" and "Bỏ qua".
 */
@Composable
fun NeedsScreen(
    needs: List<TripNeedDto>,
    category: String,
    text: String,
    timeHint: String,
    canAdd: Boolean,
    busy: Boolean,
    @StringRes error: Int?,
    openNeedId: Int?,
    suggestions: List<PlaceSummaryDto>?,
    onBack: () -> Unit,
    onCategory: (String) -> Unit,
    onText: (String) -> Unit,
    onTimeHint: (String) -> Unit,
    onAdd: () -> Unit,
    onDelete: (TripNeedDto) -> Unit,
    onOpen: (TripNeedDto) -> Unit,
    onPick: (PlaceSummaryDto, String) -> Unit,
    onSkip: (PlaceSummaryDto) -> Unit,
) {
    var showForm by rememberSaveable { mutableStateOf(false) }
    Scaffold(
        topBar = { TripFairTopBar(title = stringResource(R.string.needs_title), onBack = onBack) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (showForm) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TextButton(onClick = { showForm = false }) {
                        Text(stringResource(R.string.needs_hide_form))
                    }
                    Text(
                        text = stringResource(R.string.needs_intro),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(text = stringResource(R.string.needs_category), style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        NeedCategory.all.forEach {
                            TripFairChip(text = stringResource(needCategoryLabel(it)), selected = it == category, onClick = { onCategory(it) })
                        }
                    }
                    LabeledTextField(
                        value = text,
                        onValueChange = onText,
                        label = stringResource(R.string.needs_text_label),
                        leadingIcon = R.drawable.ic_search,
                        placeholder = stringResource(R.string.needs_text_placeholder),
                    )
                    LabeledTextField(
                        value = timeHint,
                        onValueChange = onTimeHint,
                        label = stringResource(R.string.needs_time_label),
                        leadingIcon = R.drawable.ic_clock,
                        placeholder = stringResource(R.string.needs_time_placeholder),
                    )
                    PrimaryButton(text = stringResource(R.string.needs_add), onClick = onAdd, height = 48.dp, enabled = canAdd)
                }
            } else {
                PrimaryButton(
                    text = stringResource(R.string.needs_open_form),
                    onClick = { showForm = true },
                    height = 48.dp,
                )
            }
            error?.let { Text(text = stringResource(it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }

            if (needs.isEmpty()) EmptyState(text = stringResource(R.string.needs_empty))
            needs.forEach { need ->
                NeedRow(
                    need = need,
                    open = need.id == openNeedId,
                    busy = busy,
                    suggestions = suggestions,
                    onDelete = { onDelete(need) },
                    onOpen = { onOpen(need) },
                    onPick = onPick,
                    onSkip = onSkip,
                )
            }
        }
    }
}

@Composable
private fun NeedRow(
    need: TripNeedDto,
    open: Boolean,
    busy: Boolean,
    suggestions: List<PlaceSummaryDto>?,
    onDelete: () -> Unit,
    onOpen: () -> Unit,
    onPick: (PlaceSummaryDto, String) -> Unit,
    onSkip: (PlaceSummaryDto) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surfaceContainerLow, MaterialTheme.shapes.small)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(text = need.text, style = MaterialTheme.typography.bodyLarge)
        val meta = listOfNotNull(stringResource(needCategoryLabel(need.category)), need.timeHint).joinToString(" · ")
        Text(
            text = stringResource(R.string.needs_by, need.author, meta),
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
        )
        if (need.isMine) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onOpen, enabled = !busy || open) {
                    Text(stringResource(if (open) R.string.needs_hide else R.string.needs_find))
                }
                TextButton(onClick = onDelete, enabled = !busy) {
                    Text(stringResource(R.string.needs_delete), color = colors.error)
                }
            }
        }
        if (open) {
            when {
                suggestions == null -> CircularProgressIndicator(modifier = Modifier.size(24.dp).align(Alignment.CenterHorizontally))
                suggestions.isEmpty() -> Text(text = stringResource(R.string.needs_no_results), style = MaterialTheme.typography.bodySmall)
                else -> suggestions.forEach { place ->
                    SuggestionCard(place = place, busy = busy, onPick = { onPick(place, it) }, onSkip = { onSkip(place) })
                }
            }
        }
    }
}

@Composable
private fun SuggestionCard(place: PlaceSummaryDto, busy: Boolean, onPick: (String) -> Unit, onSkip: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.small)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            PlacePlaceholder(
                category = place.category,
                imageUrl = place.imageUrl,
                modifier = Modifier.size(56.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(text = place.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                place.area?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryButton(
                text = stringResource(R.string.needs_must),
                onClick = { onPick("MUST") },
                modifier = Modifier.weight(1f),
                height = 40.dp,
                enabled = !busy,
            )
            OutlineButton(
                text = stringResource(R.string.needs_want),
                onClick = { if (!busy) onPick("WANT") },
                modifier = Modifier.weight(1f),
                height = 40.dp,
            )
            TextButton(onClick = onSkip) { Text(stringResource(R.string.needs_skip)) }
        }
    }
}

@ThemePreviews
@Composable
private fun NeedsScreenPreview() {
    val needs = listOf(
        TripNeedDto(1, 1, "Duy Đức", isMine = true, category = NeedCategory.FOOD, text = "mì Quảng", timeHint = "buổi trưa"),
        TripNeedDto(2, 2, "Minh", isMine = false, category = NeedCategory.CULTURE, text = "Bảo tàng Chăm"),
    )
    val places = listOf(PlaceSummaryDto(id = 9, source = "CATALOG", name = "Mì Quảng Bà Mua", area = "Hải Châu", category = "FOOD"))
    TripFairTheme {
        NeedsScreen(
            needs = needs, category = NeedCategory.FOOD, text = "", timeHint = "", canAdd = false, busy = false,
            error = null, openNeedId = 1, suggestions = places, onBack = {}, onCategory = {}, onText = {},
            onTimeHint = {}, onAdd = {}, onDelete = {}, onOpen = {}, onPick = { _, _ -> }, onSkip = {},
        )
    }
}

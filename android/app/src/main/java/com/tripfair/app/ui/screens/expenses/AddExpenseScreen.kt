package com.tripfair.app.ui.screens.expenses

import androidx.compose.ui.res.stringResource
import com.tripfair.app.R
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.tripfair.app.data.trips.CreateExpenseRequest
import com.tripfair.app.data.trips.ExpenseShareDto
import com.tripfair.app.data.trips.TripMemberDto
import com.tripfair.app.ui.components.BudgetField
import com.tripfair.app.ui.components.TripFairTopBar
import com.tripfair.app.ui.components.formatVnd
import java.math.RoundingMode
import java.time.Instant

@Composable
fun AddExpenseScreen(
    members: List<TripMemberDto>,
    places: Map<Int, String>,
    saving: Boolean,
    saveFailed: Boolean,
    onBack: () -> Unit,
    onSave: (CreateExpenseRequest) -> Unit,
) {
    var placeId by rememberSaveable { mutableStateOf<Int?>(null) }
    var pickingPlace by rememberSaveable { mutableStateOf(false) }
    var occurredAt by rememberSaveable { mutableStateOf<String?>(null) }
    var title by rememberSaveable { mutableStateOf("") }
    var amountInput by rememberSaveable { mutableStateOf("") }
    var payerId by rememberSaveable {
        mutableStateOf(members.firstOrNull { it.isMe }?.memberId ?: members.firstOrNull()?.memberId)
    }
    var selectedIds by rememberSaveable {
        mutableStateOf(ArrayList(members.map { it.memberId }))
    }
    var customSplit by rememberSaveable { mutableStateOf(false) }
    var transport by rememberSaveable { mutableStateOf(false) }
    var estimate by rememberSaveable { mutableStateOf(false) }
    var distance by rememberSaveable { mutableStateOf("") }
    var pricePerKm by rememberSaveable { mutableStateOf("") }

    val estimated = transport && estimate
    val kilometers = distance.trim().replace(',', '.')
        .takeIf { it.matches(Regex("[0-9]+(\\.[0-9]+)?")) }
        ?.toBigDecimalOrNull()
    val unitPrice = pricePerKm.toLongOrNull()
    val estimatedAmount = if (
        kilometers != null && kilometers.signum() > 0 && unitPrice != null && unitPrice > 0
    ) {
        val rounded = kilometers.multiply(unitPrice.toBigDecimal())
            .setScale(0, RoundingMode.HALF_UP)
        if (rounded <= Int.MAX_VALUE.toBigDecimal()) rounded.toLong() else null
    } else {
        null
    }

    val amount = if (estimated) estimatedAmount else amountInput.toLongOrNull()
    val validAmount = amount?.takeIf { it in 1L..Int.MAX_VALUE.toLong() }
    val shares = ArrayList<ExpenseShareDto>()

    BackHandler(onBack = { if (!saving) onBack() })

    Scaffold(
        topBar = {
            TripFairTopBar(
                title = "Thêm khoản chi",
                onBack = { if (!saving) onBack() },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(120) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Tên khoản chi") },
                singleLine = true,
                enabled = !saving,
            )

            if (places.isNotEmpty() && !transport) {
                androidx.compose.foundation.layout.Box {
                    TextButton(enabled = !saving, onClick = { pickingPlace = true }) {
                        Text(placeId?.let(places::get) ?: stringResource(R.string.expense_pick_place))
                    }
                    DropdownMenu(expanded = pickingPlace, onDismissRequest = { pickingPlace = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.expense_no_place)) },
                            onClick = { placeId = null; pickingPlace = false },
                        )
                        places.forEach { (id, name) ->
                            DropdownMenuItem(text = { Text(name) }, onClick = {
                                placeId = id
                                pickingPlace = false
                            })
                        }
                    }
                }
            }

            FilterChip(
                selected = transport,
                onClick = { transport = !transport },
                enabled = !saving,
                label = { Text("Chi phí di chuyển") },
            )

            if (transport) {
                FilterChip(
                    selected = estimate,
                    onClick = { estimate = !estimate },
                    enabled = !saving,
                    label = { Text("Ước tính theo quãng đường") },
                )
            }

            if (estimated) {
                OutlinedTextField(
                    value = distance,
                    onValueChange = { distance = it.take(12) },
                    label = { Text("Quãng đường (km)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    enabled = !saving,
                )
                Text("Đơn giá mỗi km")
                BudgetField(digits = pricePerKm, onDigitsChange = { pricePerKm = it })
                estimatedAmount?.let { Text("Chi phí ước tính ${formatVnd(it)}") }
            } else {
                Text("Số tiền thực tế")
                BudgetField(digits = amountInput, onDigitsChange = { amountInput = it })
            }

            ExpenseTimePicker(stringResource(R.string.expense_occurred_label), occurredAt, !saving) { occurredAt = it }

            Text("Người đã ứng tiền", style = MaterialTheme.typography.titleMedium)
            members.forEach { member ->
                FilterChip(
                    selected = payerId == member.memberId,
                    onClick = { payerId = member.memberId },
                    enabled = !saving,
                    label = { Text(member.fullName) },
                )
            }

            Text("Người cùng chịu phí", style = MaterialTheme.typography.titleMedium)
            FilterChip(
                selected = customSplit,
                onClick = { customSplit = !customSplit },
                enabled = !saving,
                label = { Text("Nhập số tiền từng người") },
            )
            if (!customSplit) Text("Chia đều cho những người được chọn")

            members.forEach { member ->
                val selected = member.memberId in selectedIds
                FilterChip(
                    selected = selected,
                    onClick = {
                        selectedIds = ArrayList(
                            if (selected) selectedIds - member.memberId
                            else selectedIds + member.memberId,
                        )
                    },
                    enabled = !saving,
                    label = { Text(member.fullName) },
                )

                if (customSplit && selected) {
                    var shareInput by rememberSaveable(member.memberId) { mutableStateOf("") }
                    Text("Phần của ${member.fullName}")
                    BudgetField(digits = shareInput, onDigitsChange = { shareInput = it })
                    val shareAmount = shareInput.ifEmpty { "0" }.toLongOrNull()
                    if (shareAmount != null && shareAmount in 0L..Int.MAX_VALUE.toLong()) {
                        shares.add(ExpenseShareDto(member.memberId, shareAmount))
                    }
                }
            }

            val customValid = !customSplit || (
                    shares.size == selectedIds.size && shares.sumOf { it.amount } == validAmount
                    )
            if (!customValid && validAmount != null && selectedIds.isNotEmpty()) {
                Text("Nhập đủ phần của từng người sao cho tổng bằng số tiền của khoản chi.")
            }
            if (saveFailed) {
                Text("Không lưu được khoản chi.", color = MaterialTheme.colorScheme.error)
            }

            Button(
                enabled = !saving && title.isNotBlank() && payerId != null &&
                        validAmount != null && selectedIds.isNotEmpty() && customValid,
                onClick = {
                    val payer = payerId ?: return@Button
                    val total = validAmount ?: return@Button
                    onSave(
                        CreateExpenseRequest(
                            title = title.trim(),
                            payerMemberId = payer,
                            amount = total,
                            occurredAt = occurredAt ?: Instant.now().toString(),
                            placeId = if (transport) null else placeId,
                            category = if (transport) "TRANSPORT" else "GENERAL",
                            source = if (estimated) "ESTIMATED" else "MANUAL",
                            splitMode = if (customSplit) "CUSTOM" else "EQUAL",
                            memberIds = if (customSplit) null else selectedIds.toList(),
                            shares = if (customSplit) shares.toList() else null,
                        ),
                    )
                },
            ) {
                Text(if (saving) "Đang lưu…" else "Lưu khoản chi")
            }
        }
    }
}
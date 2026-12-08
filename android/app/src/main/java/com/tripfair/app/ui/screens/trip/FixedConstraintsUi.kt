package com.tripfair.app.ui.screens.trip
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.tripfair.app.R
import com.tripfair.app.data.trips.CreateTripConstraintRequest
import com.tripfair.app.data.trips.TripConstraintDto
import com.tripfair.app.data.trips.UpdateTripConstraintRequest
import com.tripfair.app.ui.components.LabeledTextField

/** Minutes after midnight as "HH:mm". */
fun Int.toHhmm(): String {
    val h = this / 60
    val m = this % 60
    return "%02d:%02d".format(h, m)
}

/** "HH:mm" as minutes after midnight; a malformed part counts as 0. */
fun hhmmToMinutes(hhmm: String): Int {
    val parts = hhmm.split(":")
    if (parts.size != 2) return 0
    val h = parts[0].toIntOrNull() ?: 0
    val m = parts[1].toIntOrNull() ?: 0
    return h * 60 + m
}

/** The trip's fixed activities ("Hoạt động cố định"), with add, edit and delete for the owner. */
@Composable
fun FixedConstraintsSection(
    constraints: List<TripConstraintDto>,
    totalDays: Int,
    isOwner: Boolean,
    onAdd: (CreateTripConstraintRequest) -> Unit,
    onUpdate: (Int, UpdateTripConstraintRequest) -> Unit,
    onDelete: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var editingConstraint by remember { mutableStateOf<TripConstraintDto?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Lịch cố định trong ngày",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (isOwner) {
                OutlinedButton(
                    onClick = { showAddDialog = true },
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_plus),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Thêm lịch cố định")
                }
            }
        }

        if (constraints.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
            ) {
                Text(
                    text = "Chưa có sự kiện cố định nào (ví dụ: giờ hạ cánh, check-in khách sạn, đặt bàn).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            }
        } else {
            constraints
                .sortedWith(compareBy({ it.dayIndex }, { it.startMinute }))
                .forEach { item ->
                    ConstraintCard(
                        item = item,
                        isOwner = isOwner,
                        onEdit = { editingConstraint = item },
                        onDelete = { onDelete(item.id) },
                    )
                }
        }
    }

    if (showAddDialog) {
        ConstraintEditorDialog(
            initial = null,
            totalDays = totalDays,
            onDismiss = { showAddDialog = false },
            onConfirm = { title, day, start, end ->
                onAdd(CreateTripConstraintRequest(title, day, start, end))
                showAddDialog = false
            },
        )
    }

    editingConstraint?.let { target ->
        ConstraintEditorDialog(
            initial = target,
            totalDays = totalDays,
            onDismiss = { editingConstraint = null },
            onConfirm = { title, day, start, end ->
                onUpdate(target.id, UpdateTripConstraintRequest(title, day, start, end))
                editingConstraint = null
            },
        )
    }
}

/** One fixed activity: title, day and time; edit and delete only for the owner. */
@Composable
fun ConstraintCard(
    item: TripConstraintDto,
    isOwner: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Ngày ${item.dayIndex} • ${item.startMinute.toHhmm()} - ${item.endMinute.toHhmm()}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            if (isOwner) {
                Row {
                    IconButton(onClick = onEdit) {
                        Icon(
                            painter = painterResource(R.drawable.ic_pencil),
                            contentDescription = "Sửa",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            painter = painterResource(R.drawable.ic_x),
                            contentDescription = "Xóa",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

/** Adds a fixed activity, or edits [initial]; checks the day and that the end is after the start. */
@Composable
fun ConstraintEditorDialog(
    initial: TripConstraintDto?,
    totalDays: Int,
    onDismiss: () -> Unit,
    onConfirm: (title: String, dayIndex: Int, startMinute: Int, endMinute: Int) -> Unit,
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var dayIndexStr by remember { mutableStateOf(initial?.dayIndex?.toString() ?: "1") }
    var startTimeStr by remember { mutableStateOf(initial?.startMinute?.toHhmm() ?: "09:00") }
    var endTimeStr by remember { mutableStateOf(initial?.endMinute?.toHhmm() ?: "10:00") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Thêm sự kiện cố định" else "Sửa sự kiện cố định") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LabeledTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = "Tên sự kiện (VD: Check-in KS)",
                    leadingIcon = R.drawable.ic_file_text,
                    placeholder = "Nhập tên sự kiện",
                )
                LabeledTextField(
                    value = dayIndexStr,
                    onValueChange = { dayIndexStr = it },
                    label = "Ngày thứ mấy (1 đến $totalDays)",
                    leadingIcon = R.drawable.ic_calendar,
                    placeholder = "1",
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        LabeledTextField(
                            value = startTimeStr,
                            onValueChange = { startTimeStr = it },
                            label = "Bắt đầu (HH:mm)",
                            leadingIcon = R.drawable.ic_clock,
                            placeholder = "09:00",
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        LabeledTextField(
                            value = endTimeStr,
                            onValueChange = { endTimeStr = it },
                            label = "Kết thúc (HH:mm)",
                            leadingIcon = R.drawable.ic_clock,
                            placeholder = "10:00",
                        )
                    }
                }
                if (errorText != null) {
                    Text(
                        text = errorText!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val day = dayIndexStr.toIntOrNull()
                    val start = hhmmToMinutes(startTimeStr)
                    val end = hhmmToMinutes(endTimeStr)

                    if (title.isBlank()) {
                        errorText = "Vui lòng nhập tên sự kiện"
                        return@TextButton
                    }
                    if (day == null || day < 1 || day > totalDays) {
                        errorText = "Ngày không hợp lệ (1 - $totalDays)"
                        return@TextButton
                    }
                    if (end <= start) {
                        errorText = "Giờ kết thúc phải sau giờ bắt đầu"
                        return@TextButton
                    }

                    onConfirm(title.trim(), day, start, end)
                },
            ) {
                Text("Lưu")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Hủy")
            }
        },
    )

}
/** The daily start and end times; the owner can tap to change them. */
@Composable
fun DailyTimeWindowCard(
    dayStart: String,
    dayEnd: String,
    isOwner: Boolean,
    onUpdateTimes: (Int, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showDialog by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_clock),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = "Khung giờ ngày: $dayStart - $dayEnd",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            if (isOwner) {
                TextButton(onClick = { showDialog = true }) {
                    Text("Sửa")
                }
            }
        }
    }

    if (showDialog) {
        TripTimesEditorDialog(
            initialStart = dayStart,
            initialEnd = dayEnd,
            onDismiss = { showDialog = false },
            onConfirm = { newStartMin, newEndMin ->
                onUpdateTimes(newStartMin, newEndMin)
                showDialog = false
            },
        )
    }
}

/** Edits the daily start and end times as "HH:mm". */
@Composable
fun TripTimesEditorDialog(
    initialStart: String,
    initialEnd: String,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit,
) {
    var startText by remember { mutableStateOf(initialStart) }
    var endText by remember { mutableStateOf(initialEnd) }
    var errorText by remember { mutableStateOf<String?>(null) }

    fun parseHhmm(input: String): Int? {
        val parts = input.trim().split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Chỉnh sửa khung giờ ngày") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = startText,
                    onValueChange = { startText = it; errorText = null },
                    label = { Text("Giờ bắt đầu (HH:mm)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = endText,
                    onValueChange = { endText = it; errorText = null },
                    label = { Text("Giờ kết thúc (HH:mm)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                errorText?.let {
                    Text(
                        text = it,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val startMin = parseHhmm(startText)
                    val endMin = parseHhmm(endText)
                    when {
                        startMin == null || endMin == null ->
                            errorText = "Vui lòng nhập đúng định dạng HH:mm (VD: 08:00)"
                        endMin <= startMin ->
                            errorText = "Giờ kết thúc phải lớn hơn giờ bắt đầu"
                        else -> onConfirm(startMin, endMin)
                    }
                },
            ) {
                Text("Lưu")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Hủy")
            }
        },
    )
}

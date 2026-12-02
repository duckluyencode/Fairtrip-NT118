package com.tripfair.app.ui.screens.trip

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tripfair.app.R
import com.tripfair.app.data.trips.TripDetailDto
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripSettingsScreen(
    trip: TripDetailDto?,
    onBack: () -> Unit,
    onOpenBudgetEditor: () -> Unit,
    onUpdateTripTimes: (dayStartMinute: Int, dayEndMinute: Int) -> Unit,
    onOpenConstraintsManager: () -> Unit,
    onDeleteOrLeaveTrip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showTimesDialog by remember { mutableStateOf(false) }
    var showConfirmDangerDialog by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Cài đặt chuyến đi",
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_left),
                            contentDescription = "Quay lại",
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        if (trip == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        val isOwner = trip.isOwner
        val currencyFormatter = remember { NumberFormat.getNumberInstance(Locale("vi", "VN")) }
        val myBudget = trip.me?.budget ?: 0L
        val budgetSummary = "${currencyFormatter.format(myBudget)} đ / người"
        val timeSummary = "${trip.dayStart} – ${trip.dayEnd}"
        val constraintsCount = trip.constraints.size
        val constraintsSummary = if (constraintsCount == 0) {
            "Chưa có sự kiện cố định"
        } else {
            "$constraintsCount sự kiện cố định"
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Nhóm 1: Cấu hình lộ trình & chi phí
            Text(
                text = "Cấu hình chung",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 4.dp),
            )

            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 1.dp,
            ) {
                Column {
                    // Mục 1: Chỉnh ngân sách chuyến đi
                    SettingsRow(
                        icon = R.drawable.ic_wallet,
                        title = "Ngân sách chuyến đi",
                        subtitle = budgetSummary,
                        enabled = isOwner,
                        onClick = onOpenBudgetEditor,
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    )

                    // Mục 2: Chỉnh khung giờ ngày (dayStart - dayEnd)
                    SettingsRow(
                        icon = R.drawable.ic_clock,
                        title = "Khung giờ ngày",
                        subtitle = timeSummary,
                        enabled = isOwner,
                        onClick = { showTimesDialog = true },
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    )

                    // Mục 3: Quản lý sự kiện cố định / Mỏ neo
                    SettingsRow(
                        icon = R.drawable.ic_calendar,
                        title = "Sự kiện cố định (Mỏ neo)",
                        subtitle = constraintsSummary,
                        enabled = true,
                        onClick = onOpenConstraintsManager,
                    )
                }
            }

            if (!isOwner) {
                Text(
                    text = "Chỉ trưởng nhóm (Owner) mới có quyền thay đổi ngân sách và khung giờ hoạt động.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Nhóm 2: Xóa / Rời chuyến đi
            Text(
                text = "Quản lý chuyến đi",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = 4.dp),
            )

            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f),
            ) {
                // Mục 4: Xóa (Owner) hoặc Rời chuyến đi (Member)
                SettingsRow(
                    icon = if (isOwner) R.drawable.ic_x else R.drawable.ic_log_out,
                    title = if (isOwner) "Xóa chuyến đi" else "Rời khỏi chuyến đi",
                    subtitle = if (isOwner) {
                        "Xóa vĩnh viễn chuyến đi và toàn bộ lộ trình"
                    } else {
                        "Bạn sẽ không còn nhận cập nhật từ nhóm này"
                    },
                    tintColor = MaterialTheme.colorScheme.error,
                    showChevron = false,
                    onClick = { showConfirmDangerDialog = true },
                )
            }
        }

        // Hộp thoại chỉnh khung giờ ngày
        if (showTimesDialog) {
            TripTimesEditorDialog(
                initialStart = trip.dayStart,
                initialEnd = trip.dayEnd,
                onDismiss = { showTimesDialog = false },
                onConfirm = { newStart, newEnd ->
                    onUpdateTripTimes(newStart, newEnd)
                    showTimesDialog = false
                },
            )
        }

        // Hộp thoại xác nhận Xóa / Rời chuyến đi
        if (showConfirmDangerDialog) {
            val tripTitle = trip.name ?: trip.city
            AlertDialog(
                onDismissRequest = { showConfirmDangerDialog = false },
                title = {
                    Text(text = if (isOwner) "Xóa chuyến đi này?" else "Rời khỏi chuyến đi?")
                },
                text = {
                    Text(
                        text = if (isOwner) {
                            "Hành động này không thể hoàn tác. Toàn bộ địa điểm, bình chọn và lộ trình sẽ bị xóa."
                        } else {
                            "Bạn có chắc chắn muốn rời khỏi chuyến đi \"$tripTitle\" không?"
                        }
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showConfirmDangerDialog = false
                            onDeleteOrLeaveTrip()
                        },
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                    ) {
                        Text(if (isOwner) "Xóa vĩnh viễn" else "Rời nhóm")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showConfirmDangerDialog = false }) {
                        Text("Hủy")
                    }
                },
            )
        }
    }
}

@Composable
private fun SettingsRow(
    @DrawableRes icon: Int,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    tintColor: Color = MaterialTheme.colorScheme.onSurface,
    showChevron: Boolean = true,
) {
    val contentAlpha = if (enabled) 1f else 0.45f

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = tintColor.copy(alpha = contentAlpha),
            modifier = Modifier.size(24.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = tintColor.copy(alpha = contentAlpha),
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha),
            )
        }
        if (showChevron && enabled) {
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

package com.tripfair.app.ui.components

import androidx.compose.ui.res.stringResource
import com.tripfair.app.R
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch

@Composable
fun PriceFeedbackActions(
    onContribute: suspend (Long) -> Boolean,
    onReport: suspend (String) -> Boolean,
) {
    var action by rememberSaveable { mutableStateOf<String?>(null) }
    Row {
        TextButton(onClick = { action = "price" }) { Text(stringResource(R.string.price_contribute)) }
        TextButton(onClick = { action = "report" }) { Text(stringResource(R.string.price_report)) }
    }
    when (action) {
        "price" -> PriceFeedbackDialog(
            title = stringResource(R.string.price_contribute_title),
            onDismiss = { action = null },
            onSubmit = { onContribute(it.toLong()) },
        )
        "report" -> PriceFeedbackDialog(
            title = stringResource(R.string.price_report),
            report = true,
            onDismiss = { action = null },
            onSubmit = onReport,
        )
    }
}

@Composable
fun PriceFeedbackDialog(
    title: String,
    onDismiss: () -> Unit,
    report: Boolean = false,
    onSubmit: suspend (String) -> Boolean,
) {
    var input by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var failed by rememberSaveable { mutableStateOf(false) }
    var sent by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val value = input.trim()
    val valid = if (report) value.isNotEmpty() else {
        val amount = value.toLongOrNull()
        amount != null && amount in 0L..Int.MAX_VALUE.toLong()
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(title) },
        text = {
            if (sent) Text(stringResource(R.string.price_feedback_sent))
            else OutlinedTextField(
                value = input,
                onValueChange = {
                    input = if (report) it.take(500) else it.filter { digit -> digit in '0'..'9' }.take(10)
                    failed = false
                },
                label = { Text(if (report) stringResource(R.string.price_feedback_reason) else stringResource(R.string.price_feedback_amount)) },
                enabled = !busy,
                isError = failed,
                supportingText = { if (failed) Text(stringResource(R.string.price_feedback_error)) },
            )
        },
        confirmButton = {
            if (sent) TextButton(onClick = onDismiss) { Text(stringResource(R.string.price_feedback_done)) }
            else TextButton(
                enabled = valid && !busy,
                onClick = {
                    busy = true
                    scope.launch {
                        try {
                            sent = onSubmit(value)
                            failed = !sent
                        } finally {
                            busy = false
                        }
                    }
                },
            ) { Text(if (busy) stringResource(R.string.price_feedback_sending) else stringResource(R.string.price_feedback_send)) }
        },
        dismissButton = {
            if (!sent) TextButton(onClick = onDismiss, enabled = !busy) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

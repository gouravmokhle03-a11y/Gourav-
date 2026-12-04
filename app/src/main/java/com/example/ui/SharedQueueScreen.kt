package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CallQueueItem
import com.example.data.CallStatus
import com.example.data.RecordingConsentStatus
import com.example.data.SampleSchoolData
import com.example.data.SchoolDateUtils
import com.example.ui.theme.DangerContainer
import com.example.ui.theme.DangerRed
import com.example.ui.theme.LightBlue100
import com.example.ui.theme.LightBlue50
import com.example.ui.theme.Navy800
import com.example.ui.theme.Navy900
import com.example.ui.theme.OutlineBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningContainer

@Composable
fun SharedQueueScreen(
    queueState: UiState<List<CallQueueItem>>,
    isMutating: Boolean,
    isGeneratingAi: Boolean,
    onUndoQueueItem: (CallQueueItem) -> Unit,
    onSimulateOutcome: (
        item: CallQueueItem,
        outcome: CallStatus,
        reason: String,
        consent: RecordingConsentStatus,
        onDone: () -> Unit
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val todayKey = remember { SchoolDateUtils.todayKey() }
    var itemToSimulate by remember { mutableStateOf<CallQueueItem?>(null) }

    when (queueState) {
        is UiState.Loading -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Navy900)
            }
        }
        is UiState.Error -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = queueState.message,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
        is UiState.Success -> {
            val todayQueue = remember(queueState.data, todayKey) {
                queueState.data.filter { it.dateKey == todayKey }
            }

            Column(modifier = modifier.fillMaxSize()) {
                // Header Summary Strip
                Surface(
                    color = PureWhite,
                    shadowElevation = 2.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.queue_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = Navy900
                        )
                        Text(
                            text = "${stringResource(R.string.queue_subtitle)} • $todayKey",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            QueueCountPill(
                                label = "कुल",
                                count = todayQueue.size,
                                bg = LightBlue100,
                                fg = Navy900,
                                modifier = Modifier.weight(1f)
                            )
                            QueueCountPill(
                                label = "प्रतीक्षारत",
                                count = todayQueue.count { it.callStatusEnum() == CallStatus.QUEUED },
                                bg = WarningContainer,
                                fg = WarningAmber,
                                modifier = Modifier.weight(1f)
                            )
                            QueueCountPill(
                                label = "पूर्ण",
                                count = todayQueue.count { it.callStatusEnum() == CallStatus.COMPLETED },
                                bg = SuccessContainer,
                                fg = SuccessGreen,
                                modifier = Modifier.weight(1f)
                            )
                            QueueCountPill(
                                label = "अनुत्तरित",
                                count = todayQueue.count { it.callStatusEnum() == CallStatus.UNANSWERED },
                                bg = DangerContainer,
                                fg = DangerRed,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                if (todayQueue.isEmpty()) {
                    EmptyStateBox(
                        title = stringResource(R.string.queue_empty_title),
                        subtitle = stringResource(R.string.queue_empty_desc)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(todayQueue, key = { it.id }) { item ->
                            QueueItemCard(
                                item = item,
                                isMutating = isMutating || isGeneratingAi,
                                onUndoClick = { onUndoQueueItem(item) },
                                onSimulateClick = { itemToSimulate = item }
                            )
                        }
                    }
                }
            }
        }
    }

    itemToSimulate?.let { target ->
        SimulateCallDialog(
            item = target,
            isGenerating = isGeneratingAi,
            onDismiss = { if (!isGeneratingAi) itemToSimulate = null },
            onConfirm = { outcome, reason, consent ->
                onSimulateOutcome(target, outcome, reason, consent) {
                    itemToSimulate = null
                }
            }
        )
    }
}

@Composable
private fun QueueCountPill(
    label: String,
    count: Int,
    bg: androidx.compose.ui.graphics.Color,
    fg: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = bg
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleMedium,
                color = fg,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fg
            )
        }
    }
}

@Composable
private fun QueueItemCard(
    item: CallQueueItem,
    isMutating: Boolean,
    onUndoClick: () -> Unit,
    onSimulateClick: () -> Unit
) {
    val status = item.callStatusEnum()
    val (bg, fg, label) = when (status) {
        CallStatus.QUEUED -> Triple(WarningContainer, WarningAmber, stringResource(R.string.label_queued))
        CallStatus.COMPLETED -> Triple(SuccessContainer, SuccessGreen, stringResource(R.string.label_completed))
        CallStatus.UNANSWERED -> Triple(DangerContainer, DangerRed, stringResource(R.string.label_unanswered))
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("queue_card_${item.studentId}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(1.dp, OutlineBlue),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.studentName,
                        style = MaterialTheme.typography.titleMedium,
                        color = Navy900
                    )
                    Text(
                        text = "${item.classSectionDisplay()} • अभिभावक: ${item.guardianName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = bg
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = fg,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Phone,
                    contentDescription = null,
                    tint = Navy800,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = item.phoneNumber,
                    style = MaterialTheme.typography.bodySmall,
                    color = Navy800
                )
            }

            if (status == CallStatus.QUEUED) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onUndoClick,
                        enabled = !isMutating,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("queue_undo_${item.studentId}"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Navy800)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Undo,
                            contentDescription = stringResource(R.string.btn_undo),
                            tint = Navy900,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.btn_undo), color = Navy900)
                    }

                    Button(
                        onClick = onSimulateClick,
                        enabled = !isMutating,
                        modifier = Modifier
                            .weight(1.4f)
                            .heightIn(min = 48.dp)
                            .testTag("simulate_button_${item.studentId}"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue, contentColor = PureWhite)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Call,
                            contentDescription = stringResource(R.string.btn_simulate_call),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.btn_simulate_call))
                    }
                }
            }
        }
    }
}

@Composable
private fun SimulateCallDialog(
    item: CallQueueItem,
    isGenerating: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (CallStatus, String, RecordingConsentStatus) -> Unit
) {
    var selectedOutcome by remember { mutableStateOf(CallStatus.COMPLETED) }
    var absenceReason by remember { mutableStateOf(SampleSchoolData.quickAbsenceReasonsHindi.first()) }
    var consent by remember { mutableStateOf(RecordingConsentStatus.GRANTED) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = {
            Text(
                text = stringResource(R.string.simulate_dialog_title),
                style = MaterialTheme.typography.titleLarge,
                color = Navy900
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = LightBlue50
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = RoyalBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.simulate_prototype_notice),
                            style = MaterialTheme.typography.bodySmall,
                            color = Navy900
                        )
                    }
                }

                Text(
                    text = "${item.studentName} (${item.classSectionDisplay()}) • ${item.guardianName}",
                    style = MaterialTheme.typography.titleSmall,
                    color = Navy900
                )

                Text(
                    text = stringResource(R.string.label_call_outcome),
                    style = MaterialTheme.typography.labelLarge,
                    color = Navy900
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedOutcome == CallStatus.COMPLETED,
                        onClick = { selectedOutcome = CallStatus.COMPLETED },
                        label = { Text(stringResource(R.string.label_completed)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SuccessGreen,
                            selectedLabelColor = PureWhite
                        )
                    )
                    FilterChip(
                        selected = selectedOutcome == CallStatus.UNANSWERED,
                        onClick = {
                            selectedOutcome = CallStatus.UNANSWERED
                            absenceReason = "अभिभावक से संपर्क नहीं हो सका (कॉल अनुत्तरित)।"
                            consent = RecordingConsentStatus.NOT_ASKED
                        },
                        label = { Text(stringResource(R.string.label_unanswered)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = DangerRed,
                            selectedLabelColor = PureWhite
                        )
                    )
                }

                if (selectedOutcome == CallStatus.COMPLETED) {
                    Text(
                        text = stringResource(R.string.label_absence_reason),
                        style = MaterialTheme.typography.labelLarge,
                        color = Navy900
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SampleSchoolData.quickAbsenceReasonsHindi.forEach { preset ->
                            FilterChip(
                                selected = absenceReason == preset,
                                onClick = { absenceReason = preset },
                                label = { Text(preset, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Navy900,
                                    selectedLabelColor = PureWhite
                                )
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = absenceReason,
                    onValueChange = { absenceReason = it },
                    label = { Text(stringResource(R.string.label_absence_reason)) },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = stringResource(R.string.label_recording_consent),
                    style = MaterialTheme.typography.labelLarge,
                    color = Navy900
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RecordingConsentStatus.entries.forEach { statusOption ->
                        FilterChip(
                            selected = consent == statusOption,
                            onClick = { consent = statusOption },
                            label = {
                                Text(
                                    text = statusOption.hindiLabel,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = RoyalBlue,
                                selectedLabelColor = PureWhite
                            )
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedOutcome, absenceReason, consent) },
                enabled = !isGenerating,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_simulate_call_button"),
                colors = ButtonDefaults.buttonColors(containerColor = Navy900, contentColor = PureWhite)
            ) {
                if (isGenerating) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = PureWhite, strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("AI सारांश बन रहा है…")
                } else {
                    Icon(imageVector = Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.btn_complete_with_ai))
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isGenerating,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.btn_cancel), color = Navy900)
            }
        }
    )
}

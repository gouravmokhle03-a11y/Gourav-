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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PhoneMissed
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CallQueueItem
import com.example.data.CallScheduleSettings
import com.example.data.CallStatus
import com.example.data.DailyReportEntry
import com.example.data.RecordingConsentStatus
import com.example.data.SchoolDateUtils
import com.example.ui.theme.DangerContainer
import com.example.ui.theme.DangerRed
import com.example.ui.theme.LightBlue100
import com.example.ui.theme.LightBlue50
import com.example.ui.theme.Navy800
import com.example.ui.theme.Navy900
import com.example.ui.theme.Navy950
import com.example.ui.theme.OutlineBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.SkyAccent
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningContainer

@Composable
fun PrincipalDashboardScreen(
    queueState: UiState<List<CallQueueItem>>,
    reportsState: UiState<List<DailyReportEntry>>,
    settingsState: UiState<CallScheduleSettings>,
    onOpenQueue: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val todayKey = remember { SchoolDateUtils.todayKey() }
    val todayQueue = (queueState as? UiState.Success)?.data?.filter { it.dateKey == todayKey }.orEmpty()
    val allReports = (reportsState as? UiState.Success)?.data.orEmpty()
    val schedule = (settingsState as? UiState.Success)?.data

    val totalSelected = todayQueue.size
    val totalCompleted = allReports.count { it.callStatusEnum() == CallStatus.COMPLETED }
    val totalUnanswered = allReports.count { it.callStatusEnum() == CallStatus.UNANSWERED }
    val distinctReportDates = allReports.map { it.dateKey }.distinct().size

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            // Navy Hero Banner Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(Navy950, Navy900, Navy800)))
                        .padding(20.dp)
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.dashboard_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = PureWhite
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "आज का दिनांक: $todayKey",
                            style = MaterialTheme.typography.bodySmall,
                            color = SkyAccent
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Surface(
                            onClick = onOpenSettings,
                            shape = RoundedCornerShape(14.dp),
                            color = PureWhite.copy(alpha = 0.12f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Schedule,
                                        contentDescription = null,
                                        tint = SkyAccent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = stringResource(R.string.dashboard_schedule_card_title),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = PureWhite
                                        )
                                        Text(
                                            text = schedule?.let {
                                                if (it.scheduleEnabled) "${it.formattedTimeHindi()} • ${it.scheduleDays}"
                                                else stringResource(R.string.schedule_disabled)
                                            } ?: "लोड हो रहा है…",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SkyAccent
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (schedule?.scheduleEnabled == true) SuccessContainer else DangerContainer
                                ) {
                                    Text(
                                        text = if (schedule?.scheduleEnabled == true) {
                                            stringResource(R.string.schedule_active)
                                        } else {
                                            stringResource(R.string.schedule_disabled)
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (schedule?.scheduleEnabled == true) SuccessGreen else DangerRed,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2x2 KPI Grid
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DashboardKpiCard(
                    title = stringResource(R.string.kpi_selected),
                    value = totalSelected.toString(),
                    icon = Icons.Default.Call,
                    accentBg = LightBlue100,
                    accentFg = RoyalBlue,
                    onClick = onOpenQueue,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("kpi_selected_card")
                )
                DashboardKpiCard(
                    title = stringResource(R.string.kpi_completed),
                    value = totalCompleted.toString(),
                    icon = Icons.Default.CheckCircle,
                    accentBg = SuccessContainer,
                    accentFg = SuccessGreen,
                    onClick = onOpenReports,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("kpi_completed_card")
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DashboardKpiCard(
                    title = stringResource(R.string.kpi_unanswered),
                    value = totalUnanswered.toString(),
                    icon = Icons.Default.PhoneMissed,
                    accentBg = DangerContainer,
                    accentFg = DangerRed,
                    onClick = onOpenReports,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("kpi_unanswered_card")
                )
                DashboardKpiCard(
                    title = stringResource(R.string.kpi_reports),
                    value = "$distinctReportDates दिन (${allReports.size})",
                    icon = Icons.Default.Assessment,
                    accentBg = LightBlue50,
                    accentFg = Navy900,
                    onClick = onOpenReports,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("kpi_reports_card")
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "हाल की दैनिक रिपोर्ट",
                    style = MaterialTheme.typography.titleMedium,
                    color = Navy900
                )
                TextButton(onClick = onOpenReports) {
                    Text("सभी देखें", color = RoyalBlue)
                }
            }
        }

        if (allReports.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = PureWhite,
                    border = BorderStroke(1.dp, OutlineBlue)
                ) {
                    Text(
                        text = "अभी कोई दैनिक रिपोर्ट दर्ज नहीं हुई है।",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(allReports.take(3), key = { it.id }) { report ->
                DailyReportCard(report = report)
            }
        }
    }
}

@Composable
private fun DashboardKpiCard(
    title: String,
    value: String,
    icon: ImageVector,
    accentBg: Color,
    accentFg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(1.dp, OutlineBlue),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accentBg,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accentFg,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = Navy900,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun PrincipalDailyReportsScreen(
    reportsState: UiState<List<DailyReportEntry>>,
    selectedDateKey: String,
    onSelectDate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    when (reportsState) {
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
                    text = reportsState.message,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
        is UiState.Success -> {
            val todayKey = remember { SchoolDateUtils.todayKey() }
            val availableDates = remember(reportsState.data, todayKey) {
                (listOf(todayKey) + reportsState.data.map { it.dateKey })
                    .distinct()
                    .sortedDescending()
            }
            val effectiveDate = if (selectedDateKey in availableDates) selectedDateKey else availableDates.first()
            val reportsForDate = remember(reportsState.data, effectiveDate) {
                reportsState.data.filter { it.dateKey == effectiveDate }
            }

            Column(modifier = modifier.fillMaxSize()) {
                Surface(color = PureWhite, shadowElevation = 2.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.reports_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = Navy900,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.reports_select_date),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(availableDates) { dateKey ->
                                val selected = dateKey == effectiveDate
                                val countForDate = reportsState.data.count { it.dateKey == dateKey }
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectDate(dateKey) },
                                    label = {
                                        Text("${SchoolDateUtils.formatHindiDisplay(dateKey)} ($countForDate)")
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("report_date_chip_$dateKey"),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Navy900,
                                        selectedLabelColor = PureWhite,
                                        containerColor = LightBlue50,
                                        labelColor = Navy900
                                    )
                                )
                            }
                        }
                    }
                }

                if (reportsForDate.isEmpty()) {
                    EmptyStateBox(
                        title = stringResource(R.string.reports_empty_date),
                        subtitle = "कॉल कतार से किसी छात्र की कॉल सिम्युलेट करने पर रिपोर्ट यहाँ दिखाई देगी।"
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(reportsForDate, key = { it.id }) { report ->
                            DailyReportCard(report = report)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DailyReportCard(
    report: DailyReportEntry,
    modifier: Modifier = Modifier
) {
    val status = report.callStatusEnum()
    val consent = report.consentEnum()

    val (statusBg, statusFg) = if (status == CallStatus.COMPLETED) {
        SuccessContainer to SuccessGreen
    } else {
        DangerContainer to DangerRed
    }

    val (consentBg, consentFg) = when (consent) {
        RecordingConsentStatus.GRANTED -> SuccessContainer to SuccessGreen
        RecordingConsentStatus.DENIED -> DangerContainer to DangerRed
        RecordingConsentStatus.NOT_ASKED -> WarningContainer to WarningAmber
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("report_card_${report.id}"),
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
                        text = report.studentName,
                        style = MaterialTheme.typography.titleMedium,
                        color = Navy900
                    )
                    Text(
                        text = "${report.classSectionDisplay()} • अभिभावक: ${report.guardianName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(shape = RoundedCornerShape(10.dp), color = statusBg) {
                    Text(
                        text = status.hindiLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = statusFg,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "${stringResource(R.string.label_reason)} ${report.absenceReason}",
                style = MaterialTheme.typography.bodyMedium,
                color = Navy900
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Highlighted AI Summary Box
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = LightBlue50,
                border = BorderStroke(1.dp, LightBlue100)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = RoyalBlue,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.label_ai_summary),
                            style = MaterialTheme.typography.labelLarge,
                            color = RoyalBlue
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = report.aiSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = Navy900
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Recording Consent Field
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.RecordVoiceOver,
                        contentDescription = null,
                        tint = Navy800,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.label_consent),
                        style = MaterialTheme.typography.labelMedium,
                        color = Navy800
                    )
                }
                Surface(shape = RoundedCornerShape(10.dp), color = consentBg) {
                    Text(
                        text = consent.hindiLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = consentFg,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrincipalSettingsScreen(
    settingsState: UiState<CallScheduleSettings>,
    isMutating: Boolean,
    onUpdateSchedule: (enabled: Boolean, hour: Int, minute: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var showTimePicker by remember { mutableStateOf(false) }

    when (settingsState) {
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
                    text = settingsState.message,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
        is UiState.Success -> {
            val settings = settingsState.data
            Column(
                modifier = modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = Navy900
                )

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, OutlineBlue),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.settings_global_card_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Navy900
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = stringResource(R.string.settings_global_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.scheduleEnabled,
                                onCheckedChange = { newEnabled ->
                                    onUpdateSchedule(
                                        newEnabled,
                                        settings.scheduleHour.toInt(),
                                        settings.scheduleMinute.toInt()
                                    )
                                },
                                enabled = !isMutating,
                                modifier = Modifier.testTag("schedule_toggle_switch"),
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = PureWhite,
                                    checkedTrackColor = Navy900
                                )
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = LightBlue50
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.AccessTime,
                                        contentDescription = null,
                                        tint = RoyalBlue,
                                        modifier = Modifier.size(26.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = settings.formattedTimeHindi(),
                                            style = MaterialTheme.typography.titleLarge,
                                            color = Navy900
                                        )
                                        Text(
                                            text = settings.scheduleDays,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Navy800
                                        )
                                    }
                                }

                                Button(
                                    onClick = { showTimePicker = true },
                                    enabled = !isMutating && settings.scheduleEnabled,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("change_schedule_time_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Navy900,
                                        contentColor = PureWhite
                                    )
                                ) {
                                    Text(stringResource(R.string.settings_pick_time))
                                }
                            }
                        }
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, OutlineBlue)
                ) {
                    Row(
                        modifier = Modifier.padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = LightBlue100,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Shield,
                                    contentDescription = stringResource(R.string.settings_privacy_title),
                                    tint = Navy900
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.settings_privacy_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = Navy900
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.settings_privacy_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (showTimePicker) {
                val timePickerState = rememberTimePickerState(
                    initialHour = settings.scheduleHour.toInt(),
                    initialMinute = settings.scheduleMinute.toInt(),
                    is24Hour = false
                )
                AlertDialog(
                    onDismissRequest = { showTimePicker = false },
                    containerColor = PureWhite,
                    title = {
                        Text(
                            text = stringResource(R.string.settings_pick_time),
                            style = MaterialTheme.typography.titleLarge,
                            color = Navy900
                        )
                    },
                    text = {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            TimePicker(state = timePickerState)
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                onUpdateSchedule(
                                    settings.scheduleEnabled,
                                    timePickerState.hour,
                                    timePickerState.minute
                                )
                                showTimePicker = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Navy900, contentColor = PureWhite)
                        ) {
                            Text(stringResource(R.string.btn_save))
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showTimePicker = false }) {
                            Text(stringResource(R.string.btn_cancel), color = Navy900)
                        }
                    }
                )
            }
        }
    }
}

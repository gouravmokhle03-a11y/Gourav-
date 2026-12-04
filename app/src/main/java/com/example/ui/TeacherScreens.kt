package com.example.ui

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CallQueueItem
import com.example.data.CallStatus
import com.example.data.ClassSectionOption
import com.example.data.SchoolDateUtils
import com.example.data.Student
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
fun TeacherClassesScreen(
    studentsState: UiState<List<Student>>,
    queueState: UiState<List<CallQueueItem>>,
    selectedClassOption: ClassSectionOption,
    searchQuery: String,
    isMutating: Boolean,
    onSelectClass: (ClassSectionOption) -> Unit,
    onSearchChange: (String) -> Unit,
    onCallStudent: (Student) -> Unit,
    onUndoQueueItem: (CallQueueItem) -> Unit,
    onSaveStudent: (
        existingId: String?,
        name: String,
        className: String,
        section: String,
        gender: String?,
        guardianName: String,
        phone: String,
        onDone: () -> Unit
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    var editingStudent by remember { mutableStateOf<Student?>(null) }
    var showAddEditDialog by remember { mutableStateOf(false) }

    val todayKey = remember { SchoolDateUtils.todayKey() }
    val todayQueueMap: Map<String, CallQueueItem> = when (queueState) {
        is UiState.Success -> queueState.data
            .filter { it.dateKey == todayKey }
            .associateBy { it.studentId }
        else -> emptyMap()
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Class / Section Selector Strip
            Surface(
                color = PureWhite,
                tonalElevation = 1.dp,
                shadowElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp, bottom = 12.dp)
                ) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(ClassSectionOption.entries) { option ->
                            val selected = option == selectedClassOption
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectClass(option) },
                                label = {
                                    Text(
                                        text = option.hindiLabel,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("class_chip_${option.shortLabel}"),
                                shape = RoundedCornerShape(12.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Navy900,
                                    selectedLabelColor = PureWhite,
                                    containerColor = LightBlue50,
                                    labelColor = Navy900
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = OutlineBlue,
                                    selectedBorderColor = Navy900
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Top Search Box for every class list
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .testTag("student_search_input"),
                        placeholder = {
                            Text(
                                text = stringResource(R.string.search_student_hint),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = stringResource(R.string.search_student_hint),
                                tint = Navy800
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { onSearchChange("") },
                                    modifier = Modifier.testTag("clear_search_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Clear,
                                        contentDescription = stringResource(R.string.clear_search_cd),
                                        tint = Navy800
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Navy900,
                            unfocusedBorderColor = OutlineBlue,
                            focusedContainerColor = LightBlue50.copy(alpha = 0.45f),
                            unfocusedContainerColor = LightBlue50.copy(alpha = 0.3f)
                        )
                    )
                }
            }

            // Student List Content
            when (studentsState) {
                is UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Navy900)
                    }
                }
                is UiState.Error -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = studentsState.message,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                is UiState.Success -> {
                    val classStudents = remember(studentsState.data, selectedClassOption, searchQuery) {
                        val trimmed = searchQuery.trim()
                        studentsState.data
                            .filter {
                                it.className == selectedClassOption.className &&
                                    it.section == selectedClassOption.section
                            }
                            .filter {
                                trimmed.isEmpty() || it.name.contains(trimmed, ignoreCase = true)
                            }
                    }

                    if (classStudents.isEmpty()) {
                        EmptyStateBox(
                            title = if (searchQuery.isBlank()) {
                                stringResource(R.string.empty_class_students)
                            } else {
                                stringResource(R.string.empty_search_students)
                            },
                            subtitle = "${selectedClassOption.hindiLabel} में छात्र जोड़ने के लिए नीचे '+' बटन दबाएं।"
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 14.dp,
                                bottom = 92.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${selectedClassOption.hindiLabel} • कुल छात्र: ${classStudents.size}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Navy900
                                    )
                                    val queuedCount = classStudents.count { todayQueueMap.containsKey(it.id) }
                                    if (queuedCount > 0) {
                                        Surface(
                                            shape = RoundedCornerShape(20.dp),
                                            color = LightBlue100
                                        ) {
                                            Text(
                                                text = "कतार में: $queuedCount",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = Navy900,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            items(classStudents, key = { it.id }) { student ->
                                val queueItem = todayQueueMap[student.id]
                                StudentRosterCard(
                                    student = student,
                                    queueItem = queueItem,
                                    isMutating = isMutating,
                                    onCallClick = { onCallStudent(student) },
                                    onUndoClick = { if (queueItem != null) onUndoQueueItem(queueItem) },
                                    onEditClick = {
                                        editingStudent = student
                                        showAddEditDialog = true
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingStudent = null
                showAddEditDialog = true
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_student_fab"),
            containerColor = Navy900,
            contentColor = PureWhite,
            shape = RoundedCornerShape(16.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = stringResource(R.string.add_student_btn))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.add_student_btn),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }

    if (showAddEditDialog) {
        AddEditStudentDialog(
            initialStudent = editingStudent,
            defaultClassOption = selectedClassOption,
            isSaving = isMutating,
            onDismiss = { showAddEditDialog = false },
            onSave = { name, cls, sec, gender, guardian, phone ->
                onSaveStudent(
                    editingStudent?.id,
                    name,
                    cls,
                    sec,
                    gender,
                    guardian,
                    phone
                ) {
                    showAddEditDialog = false
                }
            }
        )
    }
}

@Composable
private fun StudentRosterCard(
    student: Student,
    queueItem: CallQueueItem?,
    isMutating: Boolean,
    onCallClick: () -> Unit,
    onUndoClick: () -> Unit,
    onEditClick: () -> Unit
) {
    val isQueued = queueItem != null
    val status = queueItem?.callStatusEnum()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("student_card_${student.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = PureWhite
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (isQueued) RoyalBlue.copy(alpha = 0.45f) else OutlineBlue
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Avatar Initial Circle
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(LightBlue100),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = student.name.take(1),
                        style = MaterialTheme.typography.titleMedium,
                        color = Navy900,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = student.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = Navy900,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (!student.gender.isNullOrBlank()) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = LightBlue50
                            ) {
                                Text(
                                    text = student.gender,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Navy800,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "अभिभावक: ${student.guardianName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Phone,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = student.phoneNumber,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                IconButton(
                    onClick = onEditClick,
                    modifier = Modifier.testTag("edit_student_${student.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = stringResource(R.string.btn_edit),
                        tint = Navy800
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Action Bar: Strictly ONE CALL button (no Present/Absent buttons), with Undo & Duplicate prevention
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = LightBlue50
                ) {
                    Text(
                        text = student.classSectionDisplay(),
                        style = MaterialTheme.typography.labelMedium,
                        color = Navy900,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                AnimatedVisibility(visible = status == CallStatus.QUEUED) {
                    OutlinedButton(
                        onClick = onUndoClick,
                        enabled = !isMutating,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("undo_button_${student.id}"),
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
                        Text(
                            text = stringResource(R.string.btn_undo),
                            style = MaterialTheme.typography.labelLarge,
                            color = Navy900
                        )
                    }
                }

                if (!isQueued) {
                    Button(
                        onClick = onCallClick,
                        enabled = !isMutating,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("call_button_${student.id}"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = RoyalBlue,
                            contentColor = PureWhite
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.Call,
                            contentDescription = stringResource(R.string.btn_call),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.btn_call),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    val (bgColor, fgColor, labelText) = when (status) {
                        CallStatus.COMPLETED -> Triple(SuccessContainer, SuccessGreen, stringResource(R.string.label_completed))
                        CallStatus.UNANSWERED -> Triple(DangerContainer, DangerRed, stringResource(R.string.label_unanswered))
                        else -> Triple(WarningContainer, WarningAmber, stringResource(R.string.label_queued))
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = bgColor,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("queued_badge_${student.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = labelText,
                                tint = fgColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = labelText,
                                style = MaterialTheme.typography.labelLarge,
                                color = fgColor
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditStudentDialog(
    initialStudent: Student?,
    defaultClassOption: ClassSectionOption,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        className: String,
        section: String,
        gender: String?,
        guardianName: String,
        phone: String
    ) -> Unit
) {
    var name by remember { mutableStateOf(initialStudent?.name ?: "") }
    var className by remember { mutableStateOf(initialStudent?.className ?: defaultClassOption.className) }
    var section by remember { mutableStateOf(initialStudent?.section ?: defaultClassOption.section) }
    var gender by remember { mutableStateOf(initialStudent?.gender ?: "") }
    var guardianName by remember { mutableStateOf(initialStudent?.guardianName ?: "") }
    var phoneNumber by remember { mutableStateOf(initialStudent?.phoneNumber ?: "+91 98000 ") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val supportsSections = className == "9" || className == "10"

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = {
            Text(
                text = if (initialStudent == null) {
                    stringResource(R.string.add_student_title)
                } else {
                    stringResource(R.string.edit_student_title)
                },
                style = MaterialTheme.typography.titleLarge,
                color = Navy900
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.label_student_name)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_student_name_input")
                )

                Text(
                    text = stringResource(R.string.label_class),
                    style = MaterialTheme.typography.labelLarge,
                    color = Navy900
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("9", "10", "11", "12").forEach { cls ->
                        val isSelected = className == cls
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                className = cls
                                if (cls == "11" || cls == "12") {
                                    section = ""
                                } else if (section !in listOf("A", "B")) {
                                    section = "A"
                                }
                            },
                            label = { Text("कक्षा $cls") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Navy900,
                                selectedLabelColor = PureWhite
                            )
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.label_section),
                    style = MaterialTheme.typography.labelLarge,
                    color = Navy900
                )
                if (supportsSections) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("A", "B").forEach { sec ->
                            FilterChip(
                                selected = section == sec,
                                onClick = { section = sec },
                                label = { Text("सेक्शन $sec") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = RoyalBlue,
                                    selectedLabelColor = PureWhite
                                )
                            )
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = LightBlue50
                    ) {
                        Text(
                            text = stringResource(R.string.label_no_section),
                            style = MaterialTheme.typography.bodySmall,
                            color = Navy800,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.label_gender_optional),
                    style = MaterialTheme.typography.labelLarge,
                    color = Navy900
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val genderOptions = listOf(
                        "" to stringResource(R.string.gender_none),
                        "छात्र" to stringResource(R.string.gender_boy),
                        "छात्रा" to stringResource(R.string.gender_girl)
                    )
                    genderOptions.forEach { (value, label) ->
                        FilterChip(
                            selected = gender == value,
                            onClick = { gender = value },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Navy900,
                                selectedLabelColor = PureWhite
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = guardianName,
                    onValueChange = { guardianName = it },
                    label = { Text(stringResource(R.string.label_guardian_name)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_guardian_name_input")
                )

                OutlinedTextField(
                    value = phoneNumber,
                    onValueChange = { phoneNumber = it },
                    label = { Text(stringResource(R.string.label_phone_fictional)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_phone_input")
                )

                if (!validationError.isNullOrBlank()) {
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        name.isBlank() -> validationError = "कृपया छात्र का नाम दर्ज करें।"
                        guardianName.isBlank() -> validationError = "कृपया अभिभावक का नाम दर्ज करें।"
                        phoneNumber.trim().length < 5 -> validationError = "कृपया मान्य काल्पनिक फ़ोन नंबर दर्ज करें।"
                        else -> {
                            validationError = null
                            onSave(
                                name.trim(),
                                className,
                                if (supportsSections) section else "",
                                gender.trim().ifEmpty { null },
                                guardianName.trim(),
                                phoneNumber.trim()
                            )
                        }
                    }
                },
                enabled = !isSaving,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("dialog_save_student_button"),
                colors = ButtonDefaults.buttonColors(containerColor = Navy900, contentColor = PureWhite)
            ) {
                if (isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = PureWhite, strokeWidth = 2.dp)
                } else {
                    Text(stringResource(R.string.btn_save))
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSaving,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.btn_cancel), color = Navy900)
            }
        }
    )
}

@Composable
fun EmptyStateBox(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(LightBlue100),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Person,
                contentDescription = title,
                tint = Navy900,
                modifier = Modifier.size(32.dp)
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = Navy900
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

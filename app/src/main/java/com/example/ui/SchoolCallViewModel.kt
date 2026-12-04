package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CallQueueItem
import com.example.data.CallScheduleSettings
import com.example.data.CallStatus
import com.example.data.CallSummaryAiRepository
import com.example.data.ClassSectionOption
import com.example.data.DailyReportEntry
import com.example.data.RecordingConsentStatus
import com.example.data.SchoolDateUtils
import com.example.data.SchoolFirestoreRepository
import com.example.data.Student
import com.example.data.UserRole
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class UndoEvent(
    val queueItemId: String,
    val studentName: String
)

class SchoolCallViewModel(
    private val repository: SchoolFirestoreRepository,
    private val aiRepository: CallSummaryAiRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _activeRole = MutableStateFlow(UserRole.TEACHER)
    val activeRole: StateFlow<UserRole> = _activeRole.asStateFlow()

    private val _selectedClassOption = MutableStateFlow(ClassSectionOption.CLASS_9_A)
    val selectedClassOption: StateFlow<ClassSectionOption> = _selectedClassOption.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedReportDate = MutableStateFlow(SchoolDateUtils.todayKey())
    val selectedReportDate: StateFlow<String> = _selectedReportDate.asStateFlow()

    private val _isMutating = MutableStateFlow(false)
    val isMutating: StateFlow<Boolean> = _isMutating.asStateFlow()

    private val _isGeneratingAiSummary = MutableStateFlow(false)
    val isGeneratingAiSummary: StateFlow<Boolean> = _isGeneratingAiSummary.asStateFlow()

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _pendingUndo = MutableStateFlow<UndoEvent?>(null)
    val pendingUndo: StateFlow<UndoEvent?> = _pendingUndo.asStateFlow()

    val studentsState: StateFlow<UiState<List<Student>>> =
        repository.observeStudents(currentUserId)
            .map<List<Student>, UiState<List<Student>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing students", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "छात्र सूची लोड करने में त्रुटि हुई।"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val callQueueState: StateFlow<UiState<List<CallQueueItem>>> =
        repository.observeCallQueue(currentUserId)
            .map<List<CallQueueItem>, UiState<List<CallQueueItem>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing call queue", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "कॉल कतार लोड करने में त्रुटि हुई।"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val dailyReportsState: StateFlow<UiState<List<DailyReportEntry>>> =
        repository.observeDailyReports(currentUserId)
            .map<List<DailyReportEntry>, UiState<List<DailyReportEntry>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing daily reports", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "दैनिक रिपोर्ट लोड करने में त्रुटि हुई।"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val scheduleSettingsState: StateFlow<UiState<CallScheduleSettings>> =
        repository.observeScheduleSettings(currentUserId)
            .map<CallScheduleSettings?, UiState<CallScheduleSettings>> { settings ->
                UiState.Success(
                    settings ?: CallScheduleSettings(
                        userId = currentUserId,
                        scheduleEnabled = true,
                        scheduleHour = 9L,
                        scheduleMinute = 30L,
                        scheduleDays = "सोमवार - शनिवार"
                    )
                )
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing schedule settings", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "समय-सारणी लोड करने में त्रुटि हुई।"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    init {
        viewModelScope.launch {
            repository.ensureInitialSeedData(currentUserId)
                .onFailure { e ->
                    _actionError.value = e.localizedMessage ?: "प्रारंभिक डेटा सहेजने में त्रुटि हुई।"
                }
        }
        viewModelScope.launch {
            repository.observeWorkspace(currentUserId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w(TAG, "Error observing workspace", error)
                }
                .collect { workspace ->
                    if (workspace != null) {
                        _activeRole.value = UserRole.fromRaw(workspace.activeRole)
                    }
                }
        }
    }

    fun switchRole(role: UserRole) {
        _activeRole.value = role
        viewModelScope.launch {
            repository.updateActiveRole(currentUserId, role)
        }
    }

    fun selectClassOption(option: ClassSectionOption) {
        _selectedClassOption.value = option
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectReportDate(dateKey: String) {
        _selectedReportDate.value = dateKey
    }

    fun clearMessages() {
        _actionError.value = null
        _statusBanner.value = null
        _pendingUndo.value = null
    }

    fun dismissError() {
        _actionError.value = null
    }

    fun saveStudent(
        existingStudentId: String?,
        name: String,
        className: String,
        section: String,
        gender: String?,
        guardianName: String,
        phoneNumber: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            _actionError.value = null
            repository.saveStudent(
                userId = currentUserId,
                existingStudentId = existingStudentId,
                name = name,
                className = className,
                section = section,
                gender = gender,
                guardianName = guardianName,
                phoneNumber = phoneNumber
            ).onSuccess {
                _statusBanner.value = if (existingStudentId == null) {
                    "नया छात्र सफलतापूर्वक जोड़ा गया।"
                } else {
                    "छात्र विवरण सफलतापूर्वक अद्यतन किया गया।"
                }
                onSuccess()
            }.onFailure { e ->
                _actionError.value = e.localizedMessage ?: "छात्र सहेजने में त्रुटि हुई।"
            }
            _isMutating.value = false
        }
    }

    fun addStudentToTodayCallQueue(student: Student) {
        val today = SchoolDateUtils.todayKey()
        viewModelScope.launch {
            _isMutating.value = true
            _actionError.value = null
            repository.enqueueStudentForCall(currentUserId, today, student)
                .onSuccess { docId ->
                    _pendingUndo.value = UndoEvent(queueItemId = docId, studentName = student.name)
                    _statusBanner.value = "${student.name} को आज की कॉल कतार में जोड़ा गया।"
                }
                .onFailure { e ->
                    _actionError.value = e.localizedMessage ?: "कतार में जोड़ने में त्रुटि हुई।"
                }
            _isMutating.value = false
        }
    }

    fun undoQueuedCall(queueItemId: String, studentName: String) {
        viewModelScope.launch {
            _isMutating.value = true
            _actionError.value = null
            repository.undoQueuedCall(currentUserId, queueItemId)
                .onSuccess {
                    _pendingUndo.value = null
                    _statusBanner.value = "$studentName को कॉल कतार से हटाया गया।"
                }
                .onFailure { e ->
                    _actionError.value = e.localizedMessage ?: "कतार से हटाने में त्रुटि हुई।"
                }
            _isMutating.value = false
        }
    }

    fun simulateCallOutcome(
        queueItem: CallQueueItem,
        outcome: CallStatus,
        absenceReason: String,
        recordingConsent: RecordingConsentStatus,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isGeneratingAiSummary.value = true
            _actionError.value = null

            val effectiveReason = absenceReason.trim().ifBlank {
                if (outcome == CallStatus.UNANSWERED) {
                    "अभिभावक से संपर्क नहीं हो सका।"
                } else {
                    "पारिवारिक / स्वास्थ्य कारण से अनुपस्थित।"
                }
            }

            val aiResult = aiRepository.generateHindiCallSummary(
                studentName = queueItem.studentName,
                classSection = queueItem.classSectionDisplay(),
                guardianName = queueItem.guardianName,
                callStatus = outcome,
                absenceReason = effectiveReason,
                recordingConsent = recordingConsent
            )

            aiResult.onSuccess { generatedSummary ->
                repository.completeSimulatedCall(
                    userId = currentUserId,
                    queueItem = queueItem,
                    callStatus = outcome,
                    absenceReason = effectiveReason,
                    aiSummary = generatedSummary,
                    recordingConsent = recordingConsent
                ).onSuccess {
                    _selectedReportDate.value = queueItem.dateKey
                    _statusBanner.value = "${queueItem.studentName} की कॉल रिपोर्ट AI सारांश सहित सहेजी गई।"
                    onSuccess()
                }.onFailure { e ->
                    _actionError.value = e.localizedMessage ?: "दैनिक रिपोर्ट सहेजने में त्रुटि हुई।"
                }
            }.onFailure { e ->
                _actionError.value = e.localizedMessage ?: "AI संवाद सारांश बनाने में त्रुटि हुई।"
            }

            _isGeneratingAiSummary.value = false
        }
    }

    fun updateGlobalSchedule(enabled: Boolean, hour: Int, minute: Int) {
        viewModelScope.launch {
            _isMutating.value = true
            _actionError.value = null
            repository.updateScheduleSettings(currentUserId, enabled, hour, minute)
                .onSuccess {
                    _statusBanner.value = if (enabled) {
                        "दैनिक कॉल समय-सारणी अद्यतन की गई।"
                    } else {
                        "दैनिक कॉल समय-सारणी निष्क्रिय की गई।"
                    }
                }
                .onFailure { e ->
                    _actionError.value = e.localizedMessage ?: "सेटिंग सहेजने में त्रुटि हुई।"
                }
            _isMutating.value = false
        }
    }

    private companion object {
        const val TAG = "SchoolCallVM"
    }
}

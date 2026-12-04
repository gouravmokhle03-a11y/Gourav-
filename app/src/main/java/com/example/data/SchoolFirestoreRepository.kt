package com.example.data

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class SchoolFirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Firestore उपयोग करने से पहले Google साइन-इन आवश्यक है।")

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    fun observeWorkspace(userId: String): Flow<UserWorkspace?> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid"
        emitAll(
            userDoc(uid)
                .snapshots()
                .map { it.toObject(UserWorkspace::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    rethrowOrLogFirestore(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeStudents(userId: String): Flow<List<Student>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/students"
        emitAll(
            userDoc(uid).collection("students")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Student::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareBy<Student> { it.className.toIntOrNull() ?: 99 }.thenBy { it.section }.thenBy { it.name })
                }
                .catch { error ->
                    rethrowOrLogFirestore(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeCallQueue(userId: String): Flow<List<CallQueueItem>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/callQueue"
        emitAll(
            userDoc(uid).collection("callQueue")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(CallQueueItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    rethrowOrLogFirestore(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeDailyReports(userId: String): Flow<List<DailyReportEntry>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/dailyReports"
        emitAll(
            userDoc(uid).collection("dailyReports")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(DailyReportEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<DailyReportEntry> { it.dateKey }
                                .thenBy { it.className.toIntOrNull() ?: 99 }
                                .thenBy { it.studentName }
                        )
                }
                .catch { error ->
                    rethrowOrLogFirestore(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeScheduleSettings(userId: String): Flow<CallScheduleSettings?> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/settings/globalCallSchedule"
        emitAll(
            userDoc(uid).collection("settings").document("globalCallSchedule")
                .snapshots()
                .map { it.toObject(CallScheduleSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    rethrowOrLogFirestore(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    suspend fun ensureInitialSeedData(userId: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val docSnap = userDoc(uid).get().await()
            val alreadySeeded = docSnap.exists() && (docSnap.getBoolean("seeded") == true)
            if (alreadySeeded) {
                return Result.success(Unit)
            }

            val batch = db.batch()
            if (!docSnap.exists()) {
                batch.set(
                    userDoc(uid),
                    mapOf(
                        "userId" to uid,
                        "activeRole" to UserRole.TEACHER.name,
                        "seeded" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.update(
                    userDoc(uid),
                    mapOf(
                        "seeded" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val settingsRef = userDoc(uid).collection("settings").document("globalCallSchedule")
            batch.set(
                settingsRef,
                mapOf(
                    "userId" to uid,
                    "scheduleEnabled" to true,
                    "scheduleHour" to 9L,
                    "scheduleMinute" to 30L,
                    "scheduleDays" to "सोमवार - शनिवार",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            SampleSchoolData.fictionalStudents.forEach { seed ->
                val studentRef = userDoc(uid).collection("students").document(seed.id)
                val payload = mapOf(
                    "userId" to uid,
                    "name" to seed.name,
                    "className" to seed.className,
                    "section" to seed.section,
                    "gender" to seed.gender,
                    "guardianName" to seed.guardianName,
                    "phoneNumber" to seed.phoneNumber,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                batch.set(studentRef, payload)
            }

            // Seed 2 separate historical daily report dates for Principal review
            val yesterday = SchoolDateUtils.daysAgoKey(1)
            val twoDaysAgo = SchoolDateUtils.daysAgoKey(2)

            val sampleReports = listOf(
                mapOf(
                    "docId" to "${yesterday}_stu_9a_01",
                    "dateKey" to yesterday,
                    "studentId" to "stu_9a_01",
                    "studentName" to "आरव शर्मा",
                    "className" to "9",
                    "section" to "A",
                    "guardianName" to "राजेश शर्मा",
                    "callStatus" to CallStatus.COMPLETED.name,
                    "absenceReason" to "हल्का बुखार होने के कारण छात्र आज विश्राम कर रहा है।",
                    "aiSummary" to "अभिभावक राजेश शर्मा ने बताया कि आरव को हल्का बुखार है और वे कल विद्यालय लौट आएंगे।",
                    "recordingConsent" to RecordingConsentStatus.GRANTED.name
                ),
                mapOf(
                    "docId" to "${yesterday}_stu_10b_02",
                    "dateKey" to yesterday,
                    "studentId" to "stu_10b_02",
                    "studentName" to "इशिता सक्सेना",
                    "className" to "10",
                    "section" to "B",
                    "guardianName" to "पूनम सक्सेना",
                    "callStatus" to CallStatus.UNANSWERED.name,
                    "absenceReason" to "अभिभावक से संपर्क नहीं हो सका (अनुत्तरित)।",
                    "aiSummary" to "दो प्रयासों के बाद भी कॉल का उत्तर नहीं मिला; पुनः संपर्क की आवश्यकता है।",
                    "recordingConsent" to RecordingConsentStatus.NOT_ASKED.name
                ),
                mapOf(
                    "docId" to "${yesterday}_stu_11_01",
                    "dateKey" to yesterday,
                    "studentId" to "stu_11_01",
                    "studentName" to "हर्षवर्धन ठाकुर",
                    "className" to "11",
                    "section" to "",
                    "guardianName" to "राघव ठाकुर",
                    "callStatus" to CallStatus.COMPLETED.name,
                    "absenceReason" to "पारिवारिक विवाह समारोह के लिए बाहर गए हैं।",
                    "aiSummary" to "अभिभावक ने पारिवारिक कार्य की जानकारी दी और सहमति के साथ दो दिन बाद नियमित उपस्थिति का आश्वासन दिया।",
                    "recordingConsent" to RecordingConsentStatus.DENIED.name
                ),
                mapOf(
                    "docId" to "${twoDaysAgo}_stu_12_02",
                    "dateKey" to twoDaysAgo,
                    "studentId" to "stu_12_02",
                    "studentName" to "वैष्णवी शुक्ला",
                    "className" to "12",
                    "section" to "",
                    "guardianName" to "मंजू शुक्ला",
                    "callStatus" to CallStatus.COMPLETED.name,
                    "absenceReason" to "दंत चिकित्सक से जांच के लिए अपॉइंटमेंट था।",
                    "aiSummary" to "अभिभावक मंजू शुक्ला ने चिकित्सकीय जांच की पुष्टि की और अगले कार्यदिवस से कक्षा में आने की बात कही।",
                    "recordingConsent" to RecordingConsentStatus.GRANTED.name
                ),
                mapOf(
                    "docId" to "${twoDaysAgo}_stu_9b_03",
                    "dateKey" to twoDaysAgo,
                    "studentId" to "stu_9b_03",
                    "studentName" to "आदित्य मिश्रा",
                    "className" to "9",
                    "section" to "B",
                    "guardianName" to "प्रमोद मिश्रा",
                    "callStatus" to CallStatus.UNANSWERED.name,
                    "absenceReason" to "कॉल का उत्तर प्राप्त नहीं हुआ।",
                    "aiSummary" to "अभिभावक का फ़ोन अनुत्तरित रहा; कोई संवाद रिकॉर्ड नहीं हुआ।",
                    "recordingConsent" to RecordingConsentStatus.NOT_ASKED.name
                )
            )

            sampleReports.forEach { report ->
                val docId = report["docId"] as String
                val reportRef = userDoc(uid).collection("dailyReports").document(docId)
                val payload = mapOf(
                    "userId" to uid,
                    "dateKey" to report["dateKey"],
                    "studentId" to report["studentId"],
                    "studentName" to report["studentName"],
                    "className" to report["className"],
                    "section" to report["section"],
                    "guardianName" to report["guardianName"],
                    "callStatus" to report["callStatus"],
                    "absenceReason" to report["absenceReason"],
                    "aiSummary" to report["aiSummary"],
                    "recordingConsent" to report["recordingConsent"],
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(reportRef, payload)
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateActiveRole(userId: String, role: UserRole): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            userDoc(uid).update(
                mapOf(
                    "activeRole" to role.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveStudent(
        userId: String,
        existingStudentId: String?,
        name: String,
        className: String,
        section: String,
        gender: String?,
        guardianName: String,
        phoneNumber: String
    ): Result<Unit> {
        val cleanName = name.trim().take(80)
        val cleanGuardian = guardianName.trim().take(80)
        val cleanPhone = phoneNumber.trim().take(25)
        val cleanSection = if (className == "11" || className == "12") "" else section
        val cleanGender = gender?.trim()?.takeIf { it.isNotEmpty() }?.take(20)

        var path = "users/$userId/students"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(cleanName.isNotBlank()) { "छात्र का नाम आवश्यक है।" }
            require(cleanGuardian.isNotBlank()) { "अभिभावक का नाम आवश्यक है।" }
            require(cleanPhone.length >= 5) { "मान्य काल्पनिक फ़ोन नंबर दर्ज करें।" }
            require(className in listOf("9", "10", "11", "12")) { "मान्य कक्षा चुनें।" }
            if (className == "9" || className == "10") {
                require(cleanSection in listOf("A", "B")) { "कक्षा 9 और 10 के लिए सेक्शन A या B चुनें।" }
            }

            if (existingStudentId.isNullOrBlank()) {
                val docRef = userDoc(uid).collection("students").document()
                path = docRef.path
                val payload = mapOf(
                    "userId" to uid,
                    "name" to cleanName,
                    "className" to className,
                    "section" to cleanSection,
                    "gender" to cleanGender,
                    "guardianName" to cleanGuardian,
                    "phoneNumber" to cleanPhone,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val docRef = userDoc(uid).collection("students").document(existingStudentId)
                path = docRef.path
                val updates = mutableMapOf<String, Any>(
                    "name" to cleanName,
                    "className" to className,
                    "section" to cleanSection,
                    "guardianName" to cleanGuardian,
                    "phoneNumber" to cleanPhone,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanGender != null) {
                    updates["gender"] = cleanGender
                } else {
                    updates["gender"] = FieldValue.delete()
                }
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun enqueueStudentForCall(
        userId: String,
        dateKey: String,
        student: Student
    ): Result<String> {
        val docId = "${dateKey}_${student.id}"
        val path = "users/$userId/callQueue/$docId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val docRef = userDoc(uid).collection("callQueue").document(docId)
            val existing = docRef.get().await()
            if (existing.exists()) {
                return Result.failure(IllegalStateException("यह छात्र आज की कॉल कतार में पहले से मौजूद है"))
            }
            val payload = mapOf(
                "userId" to uid,
                "dateKey" to dateKey,
                "studentId" to student.id,
                "studentName" to student.name.take(80),
                "className" to student.className,
                "section" to student.section,
                "guardianName" to student.guardianName.take(80),
                "phoneNumber" to student.phoneNumber.take(25),
                "status" to CallStatus.QUEUED.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun undoQueuedCall(userId: String, queueItemId: String): Result<Unit> {
        val path = "users/$userId/callQueue/$queueItemId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(queueItemId.isNotBlank())
            userDoc(uid).collection("callQueue").document(queueItemId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun completeSimulatedCall(
        userId: String,
        queueItem: CallQueueItem,
        callStatus: CallStatus,
        absenceReason: String,
        aiSummary: String,
        recordingConsent: RecordingConsentStatus
    ): Result<Unit> {
        val path = "users/$userId/callQueue/${queueItem.id}"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(callStatus == CallStatus.COMPLETED || callStatus == CallStatus.UNANSWERED)
            val cleanReason = absenceReason.trim().ifBlank {
                if (callStatus == CallStatus.UNANSWERED) "कॉल का उत्तर नहीं मिला।" else "अनुपस्थिति का कारण दर्ज किया गया।"
            }.take(300)
            val cleanSummary = aiSummary.trim().ifBlank {
                if (callStatus == CallStatus.UNANSWERED) "अभिभावक से संपर्क नहीं हो सका; कॉल अनुत्तरित रहा।" else cleanReason
            }.take(800)

            val queueRef = userDoc(uid).collection("callQueue").document(queueItem.id)
            val reportRef = userDoc(uid).collection("dailyReports").document(queueItem.id)

            val batch = db.batch()
            batch.update(
                queueRef,
                mapOf(
                    "status" to callStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                reportRef,
                mapOf(
                    "userId" to uid,
                    "dateKey" to queueItem.dateKey,
                    "studentId" to queueItem.studentId,
                    "studentName" to queueItem.studentName.take(80),
                    "className" to queueItem.className,
                    "section" to queueItem.section,
                    "guardianName" to queueItem.guardianName.take(80),
                    "callStatus" to callStatus.name,
                    "absenceReason" to cleanReason,
                    "aiSummary" to cleanSummary,
                    "recordingConsent" to recordingConsent.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateScheduleSettings(
        userId: String,
        enabled: Boolean,
        hour: Int,
        minute: Int
    ): Result<Unit> {
        val path = "users/$userId/settings/globalCallSchedule"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val clampedHour = hour.coerceIn(0, 23).toLong()
            val clampedMinute = minute.coerceIn(0, 59).toLong()
            userDoc(uid).collection("settings").document("globalCallSchedule")
                .update(
                    mapOf(
                        "scheduleEnabled" to enabled,
                        "scheduleHour" to clampedHour,
                        "scheduleMinute" to clampedMinute,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun rethrowOrLogFirestore(
        error: Throwable,
        op: OperationType,
        path: String,
        uid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }
}

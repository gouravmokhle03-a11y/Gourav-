package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

enum class UserRole(val hindiLabel: String) {
    TEACHER("शिक्षक"),
    PRINCIPAL("प्रधानाचार्य");

    companion object {
        fun fromRaw(raw: String?): UserRole =
            entries.firstOrNull { it.name == raw } ?: TEACHER
    }
}

enum class ClassSectionOption(
    val className: String,
    val section: String,
    val hindiLabel: String,
    val shortLabel: String
) {
    CLASS_9_A("9", "A", "कक्षा 9 - A", "9-A"),
    CLASS_9_B("9", "B", "कक्षा 9 - B", "9-B"),
    CLASS_10_A("10", "A", "कक्षा 10 - A", "10-A"),
    CLASS_10_B("10", "B", "कक्षा 10 - B", "10-B"),
    CLASS_11("11", "", "कक्षा 11", "11"),
    CLASS_12("12", "", "कक्षा 12", "12");

    companion object {
        fun match(className: String, section: String): ClassSectionOption =
            entries.firstOrNull { it.className == className && it.section == section } ?: CLASS_9_A
    }
}

enum class CallStatus(val hindiLabel: String) {
    QUEUED("कतार में"),
    COMPLETED("कॉल पूर्ण"),
    UNANSWERED("अनुत्तरित");

    companion object {
        fun fromRaw(raw: String?): CallStatus =
            entries.firstOrNull { it.name == raw } ?: QUEUED
    }
}

enum class RecordingConsentStatus(val hindiLabel: String) {
    GRANTED("सहमति प्राप्त"),
    DENIED("सहमति अस्वीकृत"),
    NOT_ASKED("पूछा नहीं गया");

    companion object {
        fun fromRaw(raw: String?): RecordingConsentStatus =
            entries.firstOrNull { it.name == raw } ?: NOT_ASKED
    }
}

@Keep
@IgnoreExtraProperties
data class UserWorkspace(
    @DocumentId val id: String = "",
    val userId: String = "",
    val activeRole: String = UserRole.TEACHER.name,
    val seeded: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Student(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val className: String = "9",
    val section: String = "A",
    val gender: String? = null,
    val guardianName: String = "",
    val phoneNumber: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun classSectionDisplay(): String =
        if (section.isBlank()) "कक्षा $className" else "कक्षा $className - $section"
}

@Keep
@IgnoreExtraProperties
data class CallQueueItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateKey: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val className: String = "9",
    val section: String = "A",
    val guardianName: String = "",
    val phoneNumber: String = "",
    val status: String = CallStatus.QUEUED.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun callStatusEnum(): CallStatus = CallStatus.fromRaw(status)

    fun classSectionDisplay(): String =
        if (section.isBlank()) "कक्षा $className" else "कक्षा $className - $section"
}

@Keep
@IgnoreExtraProperties
data class DailyReportEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateKey: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val className: String = "9",
    val section: String = "A",
    val guardianName: String = "",
    val callStatus: String = CallStatus.COMPLETED.name,
    val absenceReason: String = "",
    val aiSummary: String = "",
    val recordingConsent: String = RecordingConsentStatus.NOT_ASKED.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun callStatusEnum(): CallStatus = CallStatus.fromRaw(callStatus)
    fun consentEnum(): RecordingConsentStatus = RecordingConsentStatus.fromRaw(recordingConsent)

    fun classSectionDisplay(): String =
        if (section.isBlank()) "कक्षा $className" else "कक्षा $className - $section"
}

@Keep
@IgnoreExtraProperties
data class CallScheduleSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val scheduleEnabled: Boolean = true,
    val scheduleHour: Long = 9L,
    val scheduleMinute: Long = 30L,
    val scheduleDays: String = "सोमवार - शनिवार",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun formattedTimeHindi(): String {
        val h24 = scheduleHour.toInt().coerceIn(0, 23)
        val m = scheduleMinute.toInt().coerceIn(0, 59)
        val period = if (h24 < 12) "प्रातः" else if (h24 < 17) "दोपहर" else "सायं"
        val h12 = when {
            h24 == 0 -> 12
            h24 > 12 -> h24 - 12
            else -> h24
        }
        return String.format(Locale.US, "%s %02d:%02d", period, h12, m)
    }
}

object SchoolDateUtils {
    private val keyFormatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    fun todayKey(): String = keyFormatter.format(Calendar.getInstance().time)

    fun daysAgoKey(daysAgo: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
        return keyFormatter.format(cal.time)
    }

    fun formatHindiDisplay(dateKey: String): String {
        if (dateKey == todayKey()) return "आज ($dateKey)"
        if (dateKey == daysAgoKey(1)) return "कल ($dateKey)"
        return dateKey
    }
}

object SampleSchoolData {
    data class SeedStudent(
        val id: String,
        val name: String,
        val className: String,
        val section: String,
        val gender: String?,
        val guardianName: String,
        val phoneNumber: String
    )

    val fictionalStudents: List<SeedStudent> = listOf(
        // Class 9 Section A
        SeedStudent("stu_9a_01", "आरव शर्मा", "9", "A", "छात्र", "राजेश शर्मा", "+91 98000 00101"),
        SeedStudent("stu_9a_02", "प्रिया पटेल", "9", "A", "छात्रा", "महेश पटेल", "+91 98000 00102"),
        SeedStudent("stu_9a_03", "कबीर सिंह", "9", "A", "छात्र", "देवेंद्र सिंह", "+91 98000 00103"),
        SeedStudent("stu_9a_04", "नंदिनी गुप्ता", "9", "A", "छात्रा", "रेखा गुप्ता", "+91 98000 00104"),

        // Class 9 Section B
        SeedStudent("stu_9b_01", "रोहन वर्मा", "9", "B", "छात्र", "संजय वर्मा", "+91 98000 00201"),
        SeedStudent("stu_9b_02", "सिया यादव", "9", "B", "छात्रा", "अनीता यादव", "+91 98000 00202"),
        SeedStudent("stu_9b_03", "आदित्य मिश्रा", "9", "B", "छात्र", "प्रमोद मिश्रा", "+91 98000 00203"),
        SeedStudent("stu_9b_04", "मीरा जोशी", "9", "B", "छात्रा", "विनोद जोशी", "+91 98000 00204"),

        // Class 10 Section A
        SeedStudent("stu_10a_01", "विवान तिवारी", "10", "A", "छात्र", "अशोक तिवारी", "+91 98000 00301"),
        SeedStudent("stu_10a_02", "काव्या दुबे", "10", "A", "छात्रा", "सीमा दुबे", "+91 98000 00302"),
        SeedStudent("stu_10a_03", "अर्जुन चौहान", "10", "A", "छात्र", "बलवीर चौहान", "+91 98000 00303"),
        SeedStudent("stu_10a_04", "तन्वी जैन", "10", "A", "छात्रा", "नीरज जैन", "+91 98000 00304"),

        // Class 10 Section B
        SeedStudent("stu_10b_01", "सार्थक अग्रवाल", "10", "B", "छात्र", "मुकेश अग्रवाल", "+91 98000 00401"),
        SeedStudent("stu_10b_02", "इशिता सक्सेना", "10", "B", "छात्रा", "पूनम सक्सेना", "+91 98000 00402"),
        SeedStudent("stu_10b_03", "देव कुमार", "10", "B", "छात्र", "रमेश कुमार", "+91 98000 00403"),
        SeedStudent("stu_10b_04", "आस्था पांडे", "10", "B", "छात्रा", "सुशील पांडे", "+91 98000 00404"),

        // Class 11 (No sections)
        SeedStudent("stu_11_01", "हर्षवर्धन ठाकुर", "11", "", "छात्र", "राघव ठाकुर", "+91 98000 00501"),
        SeedStudent("stu_11_02", "पलक त्रिपाठी", "11", "", "छात्रा", "गीता त्रिपाठी", "+91 98000 00502"),
        SeedStudent("stu_11_03", "निखिल राठौर", "11", "", "छात्र", "कमल राठौर", "+91 98000 00503"),
        SeedStudent("stu_11_04", "श्रेया कुलकर्णी", "11", "", "छात्रा", "अमित कुलकर्णी", "+91 98000 00504"),

        // Class 12 (No sections)
        SeedStudent("stu_12_01", "ईशान मेहता", "12", "", "छात्र", "विकास मेहता", "+91 98000 00601"),
        SeedStudent("stu_12_02", "वैष्णवी शुक्ला", "12", "", "छात्रा", "मंजू शुक्ला", "+91 98000 00602"),
        SeedStudent("stu_12_03", "मयंक चौधरी", "12", "", "छात्र", "सुरेश चौधरी", "+91 98000 00603"),
        SeedStudent("stu_12_04", "दिशा नायर", "12", "", "छात्रा", "रवि नायर", "+91 98000 00604")
    )

    val quickAbsenceReasonsHindi: List<String> = listOf(
        "हल्का बुखार होने के कारण विश्राम कर रहे हैं",
        "पारिवारिक समारोह के कारण शहर से बाहर हैं",
        "चिकित्सक से परामर्श हेतु अस्पताल गए हैं",
        "मौसम खराब होने के कारण विद्यालय नहीं आ सके"
    )
}

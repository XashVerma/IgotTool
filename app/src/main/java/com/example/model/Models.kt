package com.example.model

enum class ViewMode {
    STANDARD,
    MATRIX
}

enum class SortColumn {
    NAME,
    DESIGNATION,
    POSTING,
    COURSE,
    PROGRESS,
    STATUS,
    SCORE
}

enum class SortOrder {
    ASC,
    DESC
}

data class TrainingRecord(
    val id: String,
    val userKey: String,
    val fullName: String,
    val designation: String,
    val posting: String,
    val pno: String,
    val phone: String,
    val email: String = "",
    val courseName: String,
    val progressPct: Float,
    val status: String,
    val completedOn: String = "—",
    val enrolledOn: String = "—",
    val batchName: String = "Main",
    val certificateGenerated: String = "No",
    val certificateId: String = "—",
    val duplicateReason: String = "",
    val userId: String = "",
    val profileStatus: String = ""
)

data class MasterOfficer(
    val id: String,
    val canonicalKey: String,
    val name: String,
    val designation: String,
    val posting: String,
    val pno: String,
    val phone: String,
    val email: String = "",
    val registrationDate: String = "—",
    val karmaPoints: String = "0",
    val profileStatus: String = ""
)

data class CourseProgressState(
    val courseName: String,
    val completed: Boolean,
    val progressPct: Float,
    val status: String,
    val completedOn: String = "—"
)

data class MatrixOfficerRow(
    val key: String,
    val name: String,
    val designation: String,
    val pno: String,
    val posting: String,
    val email: String = "",
    val phone: String = "",
    val courseMap: Map<String, CourseProgressState>,
    val completedCount: Int,
    val totalCourses: Int,
    val scoreRatio: Float,
    val profileStatus: String = ""
)

data class CourseStat(
    val courseName: String,
    val totalEnrolled: Int,
    val completed: Int,
    val inProgress: Int,
    val notStarted: Int,
    val completionPct: Int,
    val hasAssessment: Boolean = false,
    val passedCount: Int = 0,
    val failedCount: Int = 0,
    val passRate: Int = 0,
    val avgScore: Float = 0f
)

data class LearnerStat(
    val key: String,
    val name: String,
    val designation: String,
    val completedCount: Int,
    val passedCount: Int = 0,
    val failedCount: Int = 0,
    val passRate: Int = 0,
    val avgScore: Float = 0f,
    val posting: String = "",
    val pno: String = "",
    val phone: String = "",
    val performanceScore: Float = 0f,
    val userId: String = ""
)

data class KpiMetrics(
    val totalEnrolled: Int = 0,
    val completed: Int = 0,
    val completedPct: Int = 0,
    val inProgress: Int = 0,
    val inProgressPct: Int = 0,
    val notStarted: Int = 0,
    val notStartedPct: Int = 0,
    val notEnrolled: Int = 0,
    val notEnrolledPct: Int = 0,
    val duplicates: Int = 0,
    val duplicatesPct: Int = 0,
    val totalMasterOfficers: Int = 0,
    val verified: Int = 0,
    val verifiedPct: Int = 0,
    val notVerified: Int = 0,
    val notVerifiedPct: Int = 0
)

data class TimelineMonth(
    val period: String,
    val completedCount: Int,
    val totalCount: Int,
    val courseNames: List<String>
)

data class UserAssessmentRecord(
    val userId: String = "",
    val fullName: String = "",
    val designation: String = "",
    val email: String = "",
    val phone: String = "",
    val pno: String = "",
    val assessmentName: String = "",
    val assessmentType: String = "",
    val provider: String = "",
    val courseName: String = "",
    val courseId: String = "",
    val assessmentDuration: String = "",
    val lastAttemptedDate: String = "",
    val latestPercentage: Float = 0f,
    val cutoffPercentage: Float = 0f,
    val pass: String = "No",
    val totalQuestions: Int = 0,
    val incorrectResponses: Int = 0,
    val unattemptedQuestions: Int = 0,
    val retakes: Int = 0,
    val mdoName: String = "",
    val department: String = "",
    val reportDate: String = "",
    val profileStatus: String = ""
)

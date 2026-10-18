package com.example.igotanalytics.data.model

data class CourseItem(
    val contentName: String,
    val status: String,
    val progress: String = "0",
    val completedOn: String = ""
)

data class AssessmentItem(
    val assessmentName: String,
    val courseName: String,
    val passStatus: String,
    val percentage: String = "0",
    val retakes: String = "0"
)

data class Officer(
    val employeeId: String,
    val fullName: String,
    val designation: String,
    val email: String,
    val phoneNumber: String,
    val tag: String,
    val group: String,
    val profileStatus: String,
    val courseEnrolments: Int,
    val courseCompletions: Int,
    val courseLearningHours: Double,
    val karmaPoints: Int = 0,
    val assessmentsPassed: Int = 0,
    val assessmentsFailed: Int = 0,
    val courses: List<CourseItem> = emptyList(),
    val assessments: List<AssessmentItem> = emptyList()
)

data class DashboardMetrics(
    val totalOfficers: Int,
    val verifiedCount: Int,
    val notVerifiedCount: Int,
    val duplicateUsersCount: Int,
    val totalEnrolments: Int,
    val totalCompletions: Int,
    val totalLearningHours: Double,
    val totalAssessmentsPassed: Int
)

package com.example.igotanalytics.data.repository

import android.content.Context
import com.example.igotanalytics.data.model.AssessmentItem
import com.example.igotanalytics.data.model.CourseItem
import com.example.igotanalytics.data.model.DashboardMetrics
import com.example.igotanalytics.data.model.Officer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader

class OfficerRepository {

    suspend fun loadOfficers(context: Context): List<Officer> = withContext(Dispatchers.IO) {
        val officers = mutableListOf<Officer>()
        try {
            val inputStream = context.assets.open("officers.json")
            val reader = BufferedReader(InputStreamReader(inputStream))
            val jsonString = reader.use { it.readText() }
            val jsonArray = JSONArray(jsonString)

            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                val coursesArray = obj.optJSONArray("courses") ?: JSONArray()
                val courses = mutableListOf<CourseItem>()
                for (c in 0 until coursesArray.length()) {
                    val cObj = coursesArray.getJSONObject(c)
                    courses.add(
                        CourseItem(
                            contentName = cObj.optString("contentName"),
                            status = cObj.optString("status"),
                            progress = cObj.optString("progress"),
                            completedOn = cObj.optString("completedOn")
                        )
                    )
                }

                val assessmentsArray = obj.optJSONArray("assessments") ?: JSONArray()
                val assessments = mutableListOf<AssessmentItem>()
                for (a in 0 until assessmentsArray.length()) {
                    val aObj = assessmentsArray.getJSONObject(a)
                    assessments.add(
                        AssessmentItem(
                            assessmentName = aObj.optString("assessmentName"),
                            courseName = aObj.optString("courseName"),
                            passStatus = aObj.optString("passStatus"),
                            percentage = aObj.optString("percentage"),
                            retakes = aObj.optString("retakes", "0")
                        )
                    )
                }

                officers.add(
                    Officer(
                        employeeId = obj.optString("employeeId"),
                        fullName = obj.optString("fullName"),
                        designation = obj.optString("designation"),
                        email = obj.optString("email"),
                        phoneNumber = obj.optString("phoneNumber"),
                        tag = obj.optString("tag"),
                        group = obj.optString("group"),
                        profileStatus = obj.optString("profileStatus"),
                        courseEnrolments = obj.optInt("courseEnrolments", 0),
                        courseCompletions = obj.optInt("courseCompletions", 0),
                        courseLearningHours = obj.optDouble("courseLearningHours", 0.0),
                        karmaPoints = obj.optInt("karmaPoints", 0),
                        assessmentsPassed = obj.optInt("assessmentsPassed", 0),
                        assessmentsFailed = obj.optInt("assessmentsFailed", 0),
                        courses = courses,
                        assessments = assessments
                    )
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        officers
    }

    fun getDuplicatePnos(officers: List<Officer>): Set<String> {
        val pnoCounts = mutableMapOf<String, Int>()
        for (o in officers) {
            val pno = o.employeeId.trim()
            if (pno.isNotEmpty()) {
                pnoCounts[pno] = (pnoCounts[pno] ?: 0) + 1
            }
        }
        return pnoCounts.filter { it.value > 1 }.keys
    }

    fun computeMetrics(officers: List<Officer>): DashboardMetrics {
        val duplicatePnos = getDuplicatePnos(officers)
        val duplicateCount = officers.count { it.employeeId.trim() in duplicatePnos }
        val verifiedCount = officers.count { it.profileStatus.equals("VERIFIED", ignoreCase = true) }
        val notVerifiedCount = officers.count { it.profileStatus.equals("NOT-VERIFIED", ignoreCase = true) }
        val totalEnrolments = officers.sumOf { it.courseEnrolments }
        val totalCompletions = officers.sumOf { it.courseCompletions }
        val totalHours = officers.sumOf { it.courseLearningHours }
        val totalPassedAssessments = officers.sumOf { it.assessmentsPassed }

        return DashboardMetrics(
            totalOfficers = officers.size,
            verifiedCount = verifiedCount,
            notVerifiedCount = notVerifiedCount,
            duplicateUsersCount = duplicateCount,
            totalEnrolments = totalEnrolments,
            totalCompletions = totalCompletions,
            totalLearningHours = totalHours,
            totalAssessmentsPassed = totalPassedAssessments
        )
    }

    fun generateCsvExport(officers: List<Officer>): String {
        val sb = StringBuilder()
        sb.append("Employee_Id,Full_Name,Designation,Phone_Number,Email,Tag,Group,Profile_Status,Course_Enrolments,Course_Completions,Course_Learning_Hours,Karma_Points\n")
        for (o in officers) {
            sb.append("\"").append(o.employeeId.replace("\"", "\"\"")).append("\",")
            sb.append("\"").append(o.fullName.replace("\"", "\"\"")).append("\",")
            sb.append("\"").append(o.designation.replace("\"", "\"\"")).append("\",")
            sb.append("\"").append(o.phoneNumber).append("\",")
            sb.append("\"").append(o.email.replace("\"", "\"\"")).append("\",")
            sb.append("\"").append(o.tag.replace("\"", "\"\"")).append("\",")
            sb.append("\"").append(o.group.replace("\"", "\"\"")).append("\",")
            sb.append("\"").append(o.profileStatus).append("\",")
            sb.append(o.courseEnrolments).append(",")
            sb.append(o.courseCompletions).append(",")
            sb.append(String.format("%.2f", o.courseLearningHours)).append(",")
            sb.append(o.karmaPoints).append("\n")
        }
        return sb.toString()
    }
}

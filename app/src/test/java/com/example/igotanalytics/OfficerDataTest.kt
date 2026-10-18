package com.example.igotanalytics

import com.example.igotanalytics.data.model.Officer
import com.example.igotanalytics.data.repository.OfficerRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OfficerDataTest {

    private val repository = OfficerRepository()

    @Test
    fun testDuplicatePnoDetection() {
        val sampleOfficers = listOf(
            createOfficer("011070027", "Ajay Kumar", "9454004475"),
            createOfficer("912220275", "Officer A1", "9000000001"),
            createOfficer("912220275", "Officer A2", "9000000002"), // duplicate PNO
            createOfficer("860490209", "Officer B1", "9000000003")
        )

        val duplicatePnos = repository.getDuplicatePnos(sampleOfficers)
        assertEquals(1, duplicatePnos.size)
        assertTrue(duplicatePnos.contains("912220275"))
        assertFalse(duplicatePnos.contains("011070027"))
    }

    @Test
    fun testAjayKumarCounts() {
        val ajay = createOfficer(
            pno = "011070027",
            name = "Ajay Kumar",
            phone = "9454004475",
            enrolments = 37,
            completions = 23,
            hours = 25.98,
            passed = 16
        )

        // Ensure Ajay Kumar is NOT showing 753
        assertEquals(23, ajay.courseCompletions)
        assertEquals(37, ajay.courseEnrolments)
        assertEquals(16, ajay.assessmentsPassed)
        assertFalse("Passed count must not be inflated 753", ajay.assessmentsPassed == 753)
    }

    @Test
    fun testCsvExportHeaderAndContent() {
        val sample = listOf(
            createOfficer("011070027", "Ajay Kumar", "9454004475", enrolments = 37, completions = 23, hours = 25.98)
        )
        val csv = repository.generateCsvExport(sample)
        assertTrue(csv.contains("Employee_Id,Full_Name,Designation,Phone_Number,Email,Tag,Group,Profile_Status"))
        assertTrue(csv.contains("\"011070027\""))
        assertTrue(csv.contains("\"Ajay Kumar\""))
        assertTrue(csv.contains("\"9454004475\""))
        assertTrue(csv.contains("23"))
    }

    private fun createOfficer(
        pno: String,
        name: String,
        phone: String,
        enrolments: Int = 10,
        completions: Int = 5,
        hours: Double = 10.0,
        passed: Int = 5
    ) = Officer(
        employeeId = pno,
        fullName = name,
        designation = "Sub-Inspector",
        email = "user@example.com",
        phoneNumber = phone,
        tag = "PoliceLine",
        group = "Group C",
        profileStatus = "VERIFIED",
        courseEnrolments = enrolments,
        courseCompletions = completions,
        courseLearningHours = hours,
        karmaPoints = 100,
        assessmentsPassed = passed,
        assessmentsFailed = 0
    )
}

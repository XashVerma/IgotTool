package com.example.data

import com.example.model.MasterOfficer
import com.example.model.TrainingRecord

object SampleData {

    val coursesList = listOf(
        "Bhartiya Nyaya Sanhita (BNS) 2023",
        "Cyber Security & Digital Forensics",
        "Mission Karmayogi Competencies",
        "Ethics & Public Accountability",
        "Women & Child Protection Laws",
        "Investigation of Digital Crimes",
        "Preventive Vigilance & Anti-Corruption",
        "Traffic Management & Road Safety"
    )

    val postingsList = listOf(
        "Lucknow Headquarters",
        "Kanpur Nagar",
        "Varanasi Commissionerate",
        "Agra Range",
        "Prayagraj",
        "Meerut",
        "Gorakhpur",
        "Noida Commissionerate",
        "Bareilly",
        "Ghaziabad"
    )

    fun getSampleMasterOfficers(): List<MasterOfficer> {
        val officers = mutableListOf<MasterOfficer>()
        val names = listOf(
            "Ashish Verma", "Rajesh Kumar Singh", "Priya Sharma", "Amitabh Mishra",
            "Sanjay Yadav", "Sunita Devi", "Vikram Rathore", "Deepak Pandey",
            "Manoj Tripathi", "Anjali Singh", "Rameshwar Prasad", "Alok Kumar",
            "Neha Srivastava", "Harish Chandra", "Pooja Gupta", "Virendra Pratap",
            "Kavita Verma", "Ravi Shankar", "Dinesh Chandra", "Shashi Bhushan",
            "Arun Kumar Singh", "Mohit Agrawal", "Rekha Tiwari", "Naveen Dubey",
            "Suresh Pal", "Geeta Rani", "Ajay Kumar", "Preeti Saxena"
        )
        val designations = listOf(
            "Sub-Inspector", "Inspector", "Constable", "Head Constable",
            "Circle Officer (DySP)", "Sub-Inspector", "Constable", "Inspector"
        )

        names.forEachIndexed { i, name ->
            val pnoRaw = (912000000 + i * 137).toString()
            val cleanPno = "0${pnoRaw.take(8)}"
            val posting = postingsList[i % postingsList.size]
            val desig = designations[i % designations.size]
            val phone = "987654${1000 + i}"
            val profStatus = if (i % 5 == 0) "NOT-VERIFIED" else "VERIFIED"
            officers.add(
                MasterOfficer(
                    id = "M_$i",
                    canonicalKey = "PNO_$cleanPno",
                    name = name,
                    designation = desig,
                    posting = posting,
                    pno = cleanPno,
                    phone = phone,
                    email = "${name.lowercase().replace(" ", ".")}@uppolice.gov.in",
                    registrationDate = "2023-11-${10 + (i % 15)}",
                    karmaPoints = "${120 + i * 45}",
                    profileStatus = profStatus
                )
            )
        }

        // Add 2 duplicate entries in master with same PNO / phone to test duplicate detection
        officers.add(
            MasterOfficer(
                id = "M_dup_1",
                canonicalKey = officers[1].canonicalKey,
                name = officers[1].name,
                designation = officers[1].designation,
                posting = officers[1].posting,
                pno = officers[1].pno,
                phone = officers[1].phone,
                email = officers[1].email,
                registrationDate = "2024-01-05",
                karmaPoints = "150",
                profileStatus = officers[1].profileStatus
            )
        )
        officers.add(
            MasterOfficer(
                id = "M_dup_2",
                canonicalKey = officers[4].canonicalKey,
                name = officers[4].name,
                designation = officers[4].designation,
                posting = officers[4].posting,
                pno = officers[4].pno,
                phone = officers[4].phone,
                email = officers[4].email,
                registrationDate = "2024-02-12",
                karmaPoints = "90",
                profileStatus = officers[4].profileStatus
            )
        )

        return officers
    }

    fun getSampleTrainingRecords(masterOfficers: List<MasterOfficer>): List<TrainingRecord> {
        val records = mutableListOf<TrainingRecord>()
        var recId = 1

        val masterMap = masterOfficers.distinctBy { it.canonicalKey }

        masterMap.forEachIndexed { officerIdx, officer ->
            // Certain officers will have multiple courses completed, some in progress, some none
            val enrolledCoursesCount = when (officerIdx % 5) {
                0 -> 5 // High active learner
                1 -> 4
                2 -> 2
                3 -> 1
                else -> 0 // Not enrolled in anything
            }

            for (cIndex in 0 until enrolledCoursesCount) {
                val course = coursesList[cIndex % coursesList.size]
                val (pct, status, completedOn) = when {
                    cIndex < (enrolledCoursesCount - 1) -> Triple(100f, "Completed", "2024-05-${10 + cIndex * 3}")
                    officerIdx % 2 == 0 -> Triple(65f, "In-Progress", "—")
                    else -> Triple(0f, "Not Started", "—")
                }

                records.add(
                    TrainingRecord(
                        id = "TR_${recId++}",
                        userKey = officer.canonicalKey,
                        fullName = officer.name,
                        designation = officer.designation,
                        posting = officer.posting,
                        pno = officer.pno,
                        phone = officer.phone,
                        email = officer.email,
                        courseName = course,
                        progressPct = pct,
                        status = status,
                        completedOn = completedOn,
                        enrolledOn = "2024-03-${10 + (cIndex % 15)}",
                        batchName = "Batch-${(officerIdx % 3) + 1}",
                        certificateGenerated = if (status == "Completed") "Yes" else "No",
                        certificateId = if (status == "Completed") "UP-CERT-${10000 + recId}" else "—",
                        userId = officer.id,
                        profileStatus = officer.profileStatus
                    )
                )
            }
        }

        return records
    }

    fun getSampleAssessmentRecords(masterOfficers: List<MasterOfficer>): List<com.example.model.UserAssessmentRecord> {
        val list = mutableListOf<com.example.model.UserAssessmentRecord>()
        val distinct = masterOfficers.distinctBy { it.canonicalKey }
        distinct.take(12).forEachIndexed { i, m ->
            val course = coursesList[i % coursesList.size]
            val pct = if (i % 3 == 0) 90f else if (i % 2 == 0) 80f else 60f
            val isPass = pct >= 50f
            list.add(
                com.example.model.UserAssessmentRecord(
                    userId = m.id,
                    fullName = m.name,
                    designation = m.designation,
                    email = m.email,
                    phone = m.phone,
                    pno = m.pno,
                    assessmentName = "Orientation Assessment on Mission LiFE",
                    assessmentType = "Course Assessment",
                    provider = "Ministry of Environment, Forest and Climate Change",
                    courseName = course,
                    courseId = "do_1138098612097024$i",
                    assessmentDuration = "0:10:00",
                    lastAttemptedDate = "2025-09-${12 + (i % 15)}",
                    latestPercentage = pct,
                    cutoffPercentage = 1f,
                    pass = if (isPass) "Yes" else "No",
                    totalQuestions = 10,
                    incorrectResponses = if (isPass) (10 - (pct / 10).toInt()).coerceAtLeast(0) else 5,
                    unattemptedQuestions = 0,
                    retakes = if (isPass) 1 else 2,
                    mdoName = "Uttar Pradesh Police, District Basti",
                    department = "UTTAR PRADESH",
                    reportDate = "2026-09-28 3:38:35 AM",
                    profileStatus = m.profileStatus
                )
            )
        }
        return list
    }
}

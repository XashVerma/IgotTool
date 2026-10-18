package com.example.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CloudSyncService
import com.example.data.CsvParser
import com.example.data.DataPersistenceManager
import com.example.data.IngestResult
import com.example.data.SampleData
import com.example.model.*
import com.example.util.ExcelExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.InputStream

data class DashboardUiState(
    val progressRecords: List<TrainingRecord> = emptyList(),
    val masterOfficers: List<MasterOfficer> = emptyList(),
    val selectedCourses: Set<String> = emptySet(),
    val selectedPostings: Set<String> = emptySet(),
    val activeStatusTiles: Set<String> = emptySet(),
    val searchQuery: String = "",
    val matrixSearchQuery: String = "",
    val currentView: ViewMode = ViewMode.STANDARD,
    val sortColumn: SortColumn = SortColumn.NAME,
    val sortOrder: SortOrder = SortOrder.ASC,
    val matrixSortColumn: SortColumn = SortColumn.SCORE,
    val matrixSortOrder: SortOrder = SortOrder.DESC,
    val standardPage: Int = 1,
    val standardPageSize: Int = 25,
    val matrixPage: Int = 1,
    val matrixPageSize: Int = 25,
    val isInfiniteScrollEnabled: Boolean = true,
    val visibleItemLimit: Int = 40,
    val kpiMetrics: KpiMetrics = KpiMetrics(),
    val courseStats: List<CourseStat> = emptyList(),
    val topLearners: List<LearnerStat> = emptyList(),
    val allTopLearners: List<LearnerStat> = emptyList(),
    val allCourseNames: List<Pair<String, Int>> = emptyList(),
    val allPostingNames: List<Pair<String, Int>> = emptyList(),
    val filteredStandardRecords: List<TrainingRecord> = emptyList(),
    val matrixRows: List<MatrixOfficerRow> = emptyList(),
    val selectedOfficerRecord: TrainingRecord? = null,
    val selectedOfficerAllRecords: List<TrainingRecord> = emptyList(),
    val selectedOfficerMaster: MasterOfficer? = null,
    val selectedOfficerTimeline: List<TimelineMonth> = emptyList(),
    val isLoading: Boolean = false,
    val loadingMessage: String = "",
    val statusMessage: String? = null,
    val dataTimestamp: String = "",
    val originalReportDate: String = "",
    val isFullScreenMode: Boolean = false,
    val isDarkMode: Boolean = false,
    val isSlicersSheetOpen: Boolean = false,
    val isCloudSyncOpen: Boolean = false,
    val isOfficerModalOpen: Boolean = false,
    val isImportDialogOpen: Boolean = false,
    val isExportDialogOpen: Boolean = false,
    val isMatrixExportDialogOpen: Boolean = false,
    val isTopOfficersExportDialogOpen: Boolean = false,
    val isCoursesExportDialogOpen: Boolean = false,
    val isCoursesVerticalModalOpen: Boolean = false,
    val isCreditsDialogOpen: Boolean = false,
    val assessmentRecords: List<UserAssessmentRecord> = emptyList(),
    val fontScale: Float = 1.0f,
    val isFontSizeDialogOpen: Boolean = false,
    val selectedCoursesCompletedOfficersCount: Int = 0,
    val selectedPostingsOfficersCount: Int = 0
)

class GovLearningViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()
    private var filterJob: kotlinx.coroutines.Job? = null

    init {
        restoreOrLoadInitialData()
    }

    private fun restoreOrLoadInitialData() {
        viewModelScope.launch {
            val cached = DataPersistenceManager.loadDataset(getApplication())
            val origDate = DataPersistenceManager.getOriginalReportDate(getApplication())
            val savedFontScale = DataPersistenceManager.getFontScale(getApplication())
            val savedAssessments = DataPersistenceManager.loadAssessments(getApplication())
            _uiState.update { it.copy(fontScale = savedFontScale, assessmentRecords = savedAssessments) }

            if (cached != null && (cached.first.isNotEmpty() || cached.second.isNotEmpty())) {
                val timestamp = cached.third.ifEmpty { DataPersistenceManager.generateCurrentTimestamp() }
                recomputeCompleteDataset(
                    newProgress = cached.first,
                    newMasters = cached.second,
                    statusMsg = "Restored saved data from local memory (${cached.first.size} records • as of $timestamp)",
                    timestamp = timestamp,
                    originalDate = origDate,
                    newAssessments = savedAssessments
                )
            } else {
                loadSampleData()
            }
        }
    }

    fun setFontScale(scale: Float) {
        val bounded = scale.coerceIn(0.75f, 1.40f)
        _uiState.update { it.copy(fontScale = bounded) }
        DataPersistenceManager.saveFontScale(getApplication(), bounded)
    }

    fun openFontSizeDialog(open: Boolean) {
        _uiState.update { it.copy(isFontSizeDialogOpen = open) }
    }

    fun loadSampleData() {
        val sampleMasters = SampleData.getSampleMasterOfficers()
        val sampleProgress = SampleData.getSampleTrainingRecords(sampleMasters)
        val sampleAssessments = SampleData.getSampleAssessmentRecords(sampleMasters)
        val timestamp = DataPersistenceManager.generateCurrentTimestamp()
        recomputeCompleteDataset(
            newProgress = sampleProgress,
            newMasters = sampleMasters,
            statusMsg = "Loaded demo dataset (${sampleProgress.size} records • Date: $timestamp)",
            timestamp = timestamp,
            newAssessments = sampleAssessments
        )
    }

    fun ingestCsv(content: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, loadingMessage = "Parsing CSV...") }
            withContext(Dispatchers.Default) {
                val timestamp = DataPersistenceManager.generateCurrentTimestamp()
                when (val result = CsvParser.parseCsvString(content)) {
                    is IngestResult.ProgressData -> {
                        val currentMasters = _uiState.value.masterOfficers
                        val finalMasters = if (currentMasters.isEmpty()) {
                            CsvParser.synthesizeMasterOfficersFromProgress(result.records)
                        } else {
                            currentMasters
                        }
                        recomputeCompleteDataset(
                            newProgress = result.records,
                            newMasters = finalMasters,
                            statusMsg = "Imported ${result.records.size} records • Data Date: $timestamp",
                            timestamp = timestamp
                        )
                    }
                    is IngestResult.MasterData -> {
                        recomputeCompleteDataset(
                            newProgress = _uiState.value.progressRecords,
                            newMasters = result.officers,
                            statusMsg = "Imported ${result.officers.size} officers • Data Date: $timestamp",
                            timestamp = timestamp
                        )
                    }
                    is IngestResult.AssessmentData -> {
                        recomputeCompleteDataset(
                            newProgress = _uiState.value.progressRecords,
                            newMasters = _uiState.value.masterOfficers,
                            statusMsg = "Imported ${result.records.size} assessment records • Data Date: $timestamp",
                            timestamp = timestamp,
                            newAssessments = result.records
                        )
                    }
                    is IngestResult.Error -> {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                statusMessage = "CSV Error: ${result.message}"
                            )
                        }
                    }
                }
            }
        }
    }

    fun ingestStreams(streams: List<Pair<String, InputStream>>) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, loadingMessage = "Importing ${streams.size} file(s)...") }
            var newProgress: List<TrainingRecord>? = null
            var newMasters: List<MasterOfficer>? = null
            var newAssessments: List<UserAssessmentRecord>? = null
            val errors = mutableListOf<String>()

            withContext(Dispatchers.IO) {
                streams.forEach { (fileName, stream) ->
                    try {
                        when (val result = CsvParser.parseInputStream(stream)) {
                            is IngestResult.ProgressData -> {
                                newProgress = result.records
                            }
                            is IngestResult.MasterData -> {
                                newMasters = result.officers
                            }
                            is IngestResult.AssessmentData -> {
                                newAssessments = result.records
                            }
                            is IngestResult.Error -> {
                                errors.add("$fileName: ${result.message}")
                            }
                        }
                    } catch (t: Throwable) {
                        errors.add("$fileName: ${t.localizedMessage ?: "File processing error"}")
                    } finally {
                        try { stream.close() } catch (_: Exception) {}
                    }
                }
            }

            val finalProgress = newProgress ?: _uiState.value.progressRecords
            var finalMasters = newMasters ?: _uiState.value.masterOfficers

            if (finalMasters.isEmpty() && finalProgress.isNotEmpty()) {
                finalMasters = CsvParser.synthesizeMasterOfficersFromProgress(finalProgress)
            }

            val progressCount = newProgress?.size ?: 0
            val masterCount = newMasters?.size ?: 0
            val assessmentCount = newAssessments?.size ?: 0
            val timestamp = DataPersistenceManager.generateCurrentTimestamp()

            val msg = buildString {
                if (progressCount > 0 && masterCount > 0) {
                    append("Imported BOTH files: $progressCount records & $masterCount officers • Data Date: $timestamp")
                } else if (progressCount > 0) {
                    append("Imported $progressCount records (auto-indexed) • Data Date: $timestamp")
                } else if (masterCount > 0) {
                    append("Imported $masterCount officers • Data Date: $timestamp")
                }
                if (assessmentCount > 0) {
                    if (isNotEmpty()) append(" • ")
                    append("Imported $assessmentCount assessment records")
                }
                if (errors.isNotEmpty()) {
                    if (isNotEmpty()) append(" | ")
                    append("Notice: ${errors.joinToString(", ")}")
                }
            }

            recomputeCompleteDataset(
                newProgress = finalProgress,
                newMasters = finalMasters,
                statusMsg = msg.ifEmpty { "Files processed" },
                timestamp = timestamp,
                newAssessments = newAssessments ?: _uiState.value.assessmentRecords
            )
        }
    }

    fun syncFromCloud(progressUrl: String, masterUrl: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, loadingMessage = "Connecting to Google Drive / Sheets...", isCloudSyncOpen = false) }
            val errors = mutableListOf<String>()
            var fetchedProgress: List<TrainingRecord>? = null
            var fetchedMasters: List<MasterOfficer>? = null
            var fetchedAssessments: List<UserAssessmentRecord>? = null
            var remoteDriveDate = ""

            // Persist URLs for next time
            DataPersistenceManager.saveUrls(getApplication(), progressUrl, masterUrl)

            withContext(Dispatchers.IO) {
                // Sequential streaming download and parse to minimize memory usage
                if (progressUrl.isNotBlank()) {
                    _uiState.update { it.copy(loadingMessage = "Downloading Course Progress data from Cloud...") }
                    val pFileRes = CloudSyncService.downloadWithMeta(getApplication(), progressUrl)
                    if (pFileRes.isSuccess) {
                        val meta = pFileRes.getOrThrow()
                        if (meta.originalDateFormatted.isNotEmpty()) {
                            remoteDriveDate = meta.originalDateFormatted
                            DataPersistenceManager.saveOriginalReportDate(getApplication(), remoteDriveDate)
                        }
                        val pFile = meta.file
                        try {
                            _uiState.update { it.copy(loadingMessage = "Processing Course Progress records...") }
                            when (val ingest = CsvParser.parseFile(pFile)) {
                                is IngestResult.ProgressData -> fetchedProgress = ingest.records
                                is IngestResult.MasterData -> fetchedMasters = ingest.officers
                                is IngestResult.AssessmentData -> fetchedAssessments = ingest.records
                                is IngestResult.Error -> errors.add("Progress URL: ${ingest.message}")
                            }
                        } finally {
                            pFile.delete()
                        }
                    } else {
                        errors.add("Progress URL: ${pFileRes.exceptionOrNull()?.localizedMessage ?: "Failed"}")
                    }
                }

                if (masterUrl.isNotBlank()) {
                    _uiState.update { it.copy(loadingMessage = "Downloading Master Officers directory from Cloud...") }
                    val mFileRes = CloudSyncService.downloadWithMeta(getApplication(), masterUrl)
                    if (mFileRes.isSuccess) {
                        val meta = mFileRes.getOrThrow()
                        if (remoteDriveDate.isEmpty() && meta.originalDateFormatted.isNotEmpty()) {
                            remoteDriveDate = meta.originalDateFormatted
                            DataPersistenceManager.saveOriginalReportDate(getApplication(), remoteDriveDate)
                        }
                        val mFile = meta.file
                        try {
                            _uiState.update { it.copy(loadingMessage = "Processing Master Officers directory...") }
                            when (val ingest = CsvParser.parseFile(mFile)) {
                                is IngestResult.MasterData -> fetchedMasters = ingest.officers
                                is IngestResult.ProgressData -> if (fetchedProgress == null) fetchedProgress = ingest.records
                                is IngestResult.AssessmentData -> if (fetchedAssessments == null) fetchedAssessments = ingest.records
                                is IngestResult.Error -> errors.add("Master URL: ${ingest.message}")
                            }
                        } finally {
                            mFile.delete()
                        }
                    } else {
                        errors.add("Master URL: ${mFileRes.exceptionOrNull()?.localizedMessage ?: "Failed"}")
                    }
                }
            }

            val finalProgress = fetchedProgress ?: _uiState.value.progressRecords
            var finalMasters = fetchedMasters ?: _uiState.value.masterOfficers

            if (finalMasters.isEmpty() && finalProgress.isNotEmpty()) {
                finalMasters = CsvParser.synthesizeMasterOfficersFromProgress(finalProgress)
            }

            val successCount = (if (fetchedProgress != null) 1 else 0) + (if (fetchedMasters != null) 1 else 0) + (if (fetchedAssessments != null) 1 else 0)
            val timestamp = DataPersistenceManager.generateCurrentTimestamp()
            val effectiveDriveDate = if (remoteDriveDate.isNotEmpty()) remoteDriveDate else DataPersistenceManager.getOriginalReportDate(getApplication())

            val statusMsg = if (successCount > 0) {
                val pCount = finalProgress.size
                val mCount = finalMasters.size
                val aCount = fetchedAssessments?.size ?: 0
                val aNotice = if (aCount > 0) ", $aCount assessments" else ""
                val dateNotice = if (effectiveDriveDate.isNotEmpty()) " • Original Data: $effectiveDriveDate" else ""
                "Cloud Sync Complete: $pCount records & $mCount officers$aNotice synced!$dateNotice" + (if (errors.isNotEmpty()) " (${errors.joinToString("; ")})" else "")
            } else {
                "Cloud Sync Failed: ${errors.joinToString("; ")}. Check Google link sharing is 'Anyone with the link can view'."
            }

            recomputeCompleteDataset(
                newProgress = finalProgress,
                newMasters = finalMasters,
                statusMsg = statusMsg,
                timestamp = if (successCount > 0) timestamp else _uiState.value.dataTimestamp,
                originalDate = effectiveDriveDate,
                newAssessments = fetchedAssessments
            )
        }
    }

    fun syncFromDriveFolder(folderUrl: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, loadingMessage = "Scanning Google Drive shared folder...", isCloudSyncOpen = false) }
            val cleanUrl = folderUrl.trim()
            if (cleanUrl.isBlank()) {
                _uiState.update { it.copy(isLoading = false, statusMessage = "Please enter a valid Google Drive shared folder link") }
                return@launch
            }

            DataPersistenceManager.saveFolderUrl(getApplication(), cleanUrl)

            withContext(Dispatchers.IO) {
                val fetchRes = CloudSyncService.fetchFilesInDriveFolder(cleanUrl)
                if (fetchRes.isFailure) {
                    val err = fetchRes.exceptionOrNull()?.localizedMessage ?: "Could not scan folder. Make sure link sharing is set to 'Anyone with the link can view'."
                    _uiState.update { it.copy(isLoading = false, statusMessage = "Folder scan error: $err") }
                    return@withContext
                }

                val items = fetchRes.getOrThrow()
                if (items.isEmpty()) {
                    _uiState.update { it.copy(isLoading = false, statusMessage = "No spreadsheet (.csv / .xlsx) files found in shared folder.") }
                    return@withContext
                }

                // Identify progress, master, and assessment files automatically
                val progressItem = items.firstOrNull { it.isProgressCandidate && !it.isAssessmentCandidate } ?: items.firstOrNull { !it.isAssessmentCandidate }
                val masterItem = items.firstOrNull { it.isMasterCandidate && it.id != progressItem?.id && !it.isAssessmentCandidate } ?: items.firstOrNull { it.id != progressItem?.id && !it.isAssessmentCandidate }
                val assessmentItem = items.firstOrNull { it.isAssessmentCandidate || it.name.contains("assessment", ignoreCase = true) }

                val errors = mutableListOf<String>()
                var fetchedProgress: List<TrainingRecord>? = null
                var fetchedMasters: List<MasterOfficer>? = null
                var fetchedAssessments: List<UserAssessmentRecord>? = null
                var folderReportDate = ""

                if (progressItem != null) {
                    _uiState.update { it.copy(loadingMessage = "Downloading ${progressItem.name} from folder...") }
                    val pFileRes = CloudSyncService.downloadWithMeta(getApplication(), progressItem.directUrl)
                    if (pFileRes.isSuccess) {
                        val meta = pFileRes.getOrThrow()
                        if (meta.originalDateFormatted.isNotEmpty()) {
                            folderReportDate = meta.originalDateFormatted
                            DataPersistenceManager.saveOriginalReportDate(getApplication(), folderReportDate)
                        }
                        val pFile = meta.file
                        try {
                            _uiState.update { it.copy(loadingMessage = "Processing ${progressItem.name}...") }
                            when (val ingest = CsvParser.parseFile(pFile)) {
                                is IngestResult.ProgressData -> fetchedProgress = ingest.records
                                is IngestResult.MasterData -> fetchedMasters = ingest.officers
                                is IngestResult.AssessmentData -> fetchedAssessments = ingest.records
                                is IngestResult.Error -> errors.add("Progress file: ${ingest.message}")
                            }
                        } finally {
                            pFile.delete()
                        }
                    } else {
                        errors.add("Progress file: ${pFileRes.exceptionOrNull()?.localizedMessage ?: "Download failed"}")
                    }
                }

                if (masterItem != null) {
                    _uiState.update { it.copy(loadingMessage = "Downloading ${masterItem.name} from folder...") }
                    val mFileRes = CloudSyncService.downloadWithMeta(getApplication(), masterItem.directUrl)
                    if (mFileRes.isSuccess) {
                        val meta = mFileRes.getOrThrow()
                        if (folderReportDate.isEmpty() && meta.originalDateFormatted.isNotEmpty()) {
                            folderReportDate = meta.originalDateFormatted
                            DataPersistenceManager.saveOriginalReportDate(getApplication(), folderReportDate)
                        }
                        val mFile = meta.file
                        try {
                            _uiState.update { it.copy(loadingMessage = "Processing ${masterItem.name}...") }
                            when (val ingest = CsvParser.parseFile(mFile)) {
                                is IngestResult.MasterData -> fetchedMasters = ingest.officers
                                is IngestResult.ProgressData -> if (fetchedProgress == null) fetchedProgress = ingest.records
                                is IngestResult.AssessmentData -> if (fetchedAssessments == null) fetchedAssessments = ingest.records
                                is IngestResult.Error -> errors.add("Master file: ${ingest.message}")
                            }
                        } finally {
                            mFile.delete()
                        }
                    } else {
                        errors.add("Master file: ${mFileRes.exceptionOrNull()?.localizedMessage ?: "Download failed"}")
                    }
                }

                if (assessmentItem != null) {
                    _uiState.update { it.copy(loadingMessage = "Downloading ${assessmentItem.name} from folder...") }
                    val aFileRes = CloudSyncService.downloadWithMeta(getApplication(), assessmentItem.directUrl)
                    if (aFileRes.isSuccess) {
                        val meta = aFileRes.getOrThrow()
                        val aFile = meta.file
                        try {
                            _uiState.update { it.copy(loadingMessage = "Processing ${assessmentItem.name}...") }
                            when (val ingest = CsvParser.parseFile(aFile)) {
                                is IngestResult.AssessmentData -> fetchedAssessments = ingest.records
                                is IngestResult.ProgressData -> if (fetchedProgress == null) fetchedProgress = ingest.records
                                is IngestResult.MasterData -> if (fetchedMasters == null) fetchedMasters = ingest.officers
                                is IngestResult.Error -> errors.add("Assessment file: ${ingest.message}")
                            }
                        } finally {
                            aFile.delete()
                        }
                    } else {
                        errors.add("Assessment file: ${aFileRes.exceptionOrNull()?.localizedMessage ?: "Download failed"}")
                    }
                }

                val finalProgress = fetchedProgress ?: _uiState.value.progressRecords
                var finalMasters = fetchedMasters ?: _uiState.value.masterOfficers

                if (finalMasters.isEmpty() && finalProgress.isNotEmpty()) {
                    finalMasters = CsvParser.synthesizeMasterOfficersFromProgress(finalProgress)
                }

                val successCount = (if (fetchedProgress != null) 1 else 0) + (if (fetchedMasters != null) 1 else 0) + (if (fetchedAssessments != null) 1 else 0)
                val timestamp = DataPersistenceManager.generateCurrentTimestamp()
                val effectiveDate = if (folderReportDate.isNotEmpty()) folderReportDate else DataPersistenceManager.getOriginalReportDate(getApplication())

                val statusMsg = if (successCount > 0) {
                    val pCount = finalProgress.size
                    val mCount = finalMasters.size
                    val aCount = fetchedAssessments?.size ?: 0
                    val assessNotice = if (aCount > 0) ", $aCount assessments" else ""
                    val dateNotice = if (effectiveDate.isNotEmpty()) " • Original Data: $effectiveDate" else ""
                    "Folder Auto-Fetch Complete: Found ${items.size} files ($pCount records, $mCount officers$assessNotice synced)!$dateNotice" + (if (errors.isNotEmpty()) " (${errors.joinToString("; ")})" else "")
                } else {
                    "Folder Sync Failed: ${errors.joinToString("; ")}. Check Google link sharing is 'Anyone with the link can view'."
                }

                recomputeCompleteDataset(
                    newProgress = finalProgress,
                    newMasters = finalMasters,
                    statusMsg = statusMsg,
                    timestamp = if (successCount > 0) timestamp else _uiState.value.dataTimestamp,
                    originalDate = effectiveDate,
                    newAssessments = fetchedAssessments ?: _uiState.value.assessmentRecords
                )
            }
        }
    }

    private fun recomputeCompleteDataset(
        newProgress: List<TrainingRecord>,
        newMasters: List<MasterOfficer>,
        statusMsg: String?,
        timestamp: String = "",
        originalDate: String = "",
        newAssessments: List<UserAssessmentRecord>? = null
    ) {
        viewModelScope.launch(Dispatchers.Default) {
            try {
                val progress = newProgress
                val masters = newMasters
                val assessmentsToSet = newAssessments ?: _uiState.value.assessmentRecords

                // Save dataset in local background cache asynchronously
                val actualTimestamp = timestamp.ifEmpty { DataPersistenceManager.generateCurrentTimestamp() }
                val actualOrigDate = if (originalDate.isNotEmpty()) originalDate else DataPersistenceManager.getOriginalReportDate(getApplication())
                viewModelScope.launch(Dispatchers.IO) {
                    DataPersistenceManager.saveDataset(getApplication(), progress, masters, actualTimestamp)
                    if (newAssessments != null) {
                        DataPersistenceManager.saveAssessments(getApplication(), newAssessments)
                    }
                }

            // Aggregate course counts, stats, and user completion
            val courseCounts = HashMap<String, Int>()
            val courseCompMap = HashMap<String, Int>()
            val courseInProgMap = HashMap<String, Int>()
            val courseNotStMap = HashMap<String, Int>()

            val userCompletedMap = HashMap<String, Int>()
            val userMetaMap = HashMap<String, Pair<String, String>>()

            for (i in 0 until progress.size) {
                val r = progress[i]
                val c = r.courseName.trim()
                if (c.isNotEmpty()) {
                    courseCounts[c] = (courseCounts[c] ?: 0) + 1
                    val st = r.status.lowercase()
                    val pct = r.progressPct
                    if (st == "completed" || pct >= 100f) {
                        courseCompMap[c] = (courseCompMap[c] ?: 0) + 1
                    } else if (st == "in-progress" || (pct > 0f && pct < 100f)) {
                        courseInProgMap[c] = (courseInProgMap[c] ?: 0) + 1
                    } else {
                        courseNotStMap[c] = (courseNotStMap[c] ?: 0) + 1
                    }
                }

                val uKey = r.userKey
                if (!userMetaMap.containsKey(uKey)) {
                    userMetaMap[uKey] = Pair(r.fullName, r.designation)
                }
                if (r.status.equals("completed", true) || r.progressPct >= 100f) {
                    userCompletedMap[uKey] = (userCompletedMap[uKey] ?: 0) + 1
                }
            }

            val allCourses = courseCounts.entries
                .map { Pair(it.key, it.value) }
                .sortedByDescending { it.second }

            val postingCounts = HashMap<String, Int>()
            val distinctOfficers = masters.distinctBy { it.canonicalKey }
            for (i in 0 until distinctOfficers.size) {
                val p = distinctOfficers[i].posting.trim()
                if (p.isNotEmpty()) {
                    postingCounts[p] = (postingCounts[p] ?: 0) + 1
                }
            }

            if (postingCounts.isEmpty()) {
                for (i in 0 until progress.size) {
                    val p = progress[i].posting.trim()
                    if (p.isNotEmpty() && p != "Not Assigned") {
                        postingCounts[p] = (postingCounts[p] ?: 0) + 1
                    }
                }
            }

            val allPostings = postingCounts.entries
                .map { Pair(it.key, it.value) }
                .sortedByDescending { it.second }

            // Pre-index assessments by course name (case-insensitive) for lightning-fast matching
            val assessmentsByCourse = HashMap<String, MutableList<UserAssessmentRecord>>()
            if (assessmentsToSet.isNotEmpty()) {
                for (i in 0 until assessmentsToSet.size) {
                    val a = assessmentsToSet[i]
                    val cNameClean = a.courseName.trim().lowercase()
                    if (cNameClean.isNotEmpty()) {
                        assessmentsByCourse.getOrPut(cNameClean) { mutableListOf() }.add(a)
                    }
                }
            }

            val courseStatsList = allCourses.map { (courseName, total) ->
                val comp = courseCompMap[courseName] ?: 0
                val inProg = courseInProgMap[courseName] ?: 0
                val notSt = courseNotStMap[courseName] ?: 0
                val pct = if (total > 0) ((comp.toFloat() / total) * 100).toInt() else 0

                val matchedAssessments = assessmentsByCourse[courseName.trim().lowercase()] ?: emptyList()
                val hasAssessment = matchedAssessments.isNotEmpty()
                var passedCount = 0
                var failedCount = 0
                var totalScore = 0.0
                for (k in 0 until matchedAssessments.size) {
                    val a = matchedAssessments[k]
                    val p = a.pass.trim().lowercase()
                    if (p == "yes" || p == "pass" || p == "y" || p == "passed") {
                        passedCount++
                    } else if (p == "no" || p == "fail" || p == "n" || p == "failed") {
                        failedCount++
                    }
                    totalScore += a.latestPercentage
                }
                val totalAssessed = passedCount + failedCount
                val passRate = if (totalAssessed > 0) ((passedCount.toFloat() / totalAssessed) * 100).toInt() else 0
                val avgScore = if (matchedAssessments.isNotEmpty()) (totalScore / matchedAssessments.size).toFloat() else 0f

                CourseStat(
                    courseName = courseName,
                    totalEnrolled = total,
                    completed = comp,
                    inProgress = inProg,
                    notStarted = notSt,
                    completionPct = pct,
                    hasAssessment = hasAssessment,
                    passedCount = passedCount,
                    failedCount = failedCount,
                    passRate = passRate,
                    avgScore = if (avgScore.isNaN()) 0f else avgScore
                )
            }

            // Pre-index master officers by canonicalKey for lightning-fast O(1) lookups
            val masterByKey = HashMap<String, MasterOfficer>(masters.size)
            for (i in 0 until masters.size) {
                val m = masters[i]
                if (!masterByKey.containsKey(m.canonicalKey)) {
                    masterByKey[m.canonicalKey] = m
                }
            }

            // Pre-index first training record by userKey for O(1) sample metadata retrieval (avoids O(N*M) full progress scanning)
            val sampleRecByUserKey = HashMap<String, TrainingRecord>(userCompletedMap.size)
            for (i in 0 until progress.size) {
                val r = progress[i]
                if (!sampleRecByUserKey.containsKey(r.userKey)) {
                    sampleRecByUserKey[r.userKey] = r
                }
            }

            // Pre-index assessments by identifiers for fast O(1) matching without quadratic iterations
            val assessmentsByPno = HashMap<String, MutableList<UserAssessmentRecord>>()
            val assessmentsByPhone = HashMap<String, MutableList<UserAssessmentRecord>>()
            val assessmentsByUserId = HashMap<String, MutableList<UserAssessmentRecord>>()
            val assessmentsByEmail = HashMap<String, MutableList<UserAssessmentRecord>>()

            if (assessmentsToSet.isNotEmpty()) {
                for (i in 0 until assessmentsToSet.size) {
                    val a = assessmentsToSet[i]
                    val pnoDigits = a.pno.trim().filter { it.isDigit() }
                    val pnoClean = if (pnoDigits.isNotEmpty() && pnoDigits.length <= 9) pnoDigits.padStart(9, '0') else pnoDigits
                    if (pnoClean.isNotEmpty()) {
                        assessmentsByPno.getOrPut(pnoClean) { mutableListOf() }.add(a)
                    }
                    val phClean = a.phone.trim()
                    if (phClean.isNotEmpty()) {
                        val p10 = if (phClean.length >= 10) phClean.takeLast(10) else phClean
                        assessmentsByPhone.getOrPut(p10) { mutableListOf() }.add(a)
                    }
                    val uIdClean = a.userId.trim().lowercase()
                    if (uIdClean.isNotEmpty()) {
                        assessmentsByUserId.getOrPut(uIdClean) { mutableListOf() }.add(a)
                    }
                    val emailClean = a.email.trim().lowercase()
                    if (emailClean.isNotEmpty()) {
                        assessmentsByEmail.getOrPut(emailClean) { mutableListOf() }.add(a)
                    }
                }
            }

            // Keep all top learners sorted descending by completed courses for infinite scroll & export
            // Enhance each learner with assessment telemetry with instant O(1) lookups
            val topLearnersList = userCompletedMap.entries
                .map { (key, count) ->
                    val meta = userMetaMap[key] ?: Pair("Officer", "—")
                    val matchingMaster = masterByKey[key]
                    val sampleRec = sampleRecByUserKey[key]

                    val officerPno = (matchingMaster?.pno ?: sampleRec?.pno ?: "").trim()
                    val officerPhone = (matchingMaster?.phone ?: sampleRec?.phone ?: "").trim()
                    val officerEmail = (matchingMaster?.email ?: sampleRec?.email ?: "").trim()
                    val officerPosting = matchingMaster?.posting?.ifEmpty { sampleRec?.posting ?: "" } ?: sampleRec?.posting ?: ""
                    val officerName = meta.first.trim()
                    val masterId = matchingMaster?.id?.trim() ?: ""
                    val sampleId = sampleRec?.userId?.trim() ?: ""

                    // Instant O(1) assessment matching from pre-indexed hash buckets
                    val matchedAssessments = if (assessmentsToSet.isEmpty()) emptyList() else {
                        val matchedSet = LinkedHashSet<UserAssessmentRecord>()
                        val offPnoDigits = officerPno.filter { it.isDigit() }
                        val offPno9 = if (offPnoDigits.isNotEmpty() && offPnoDigits.length <= 9) offPnoDigits.padStart(9, '0') else offPnoDigits
                        if (offPno9.isNotEmpty()) {
                            assessmentsByPno[offPno9]?.let { matchedSet.addAll(it) }
                        }
                        if (officerPhone.isNotEmpty()) {
                            val p10 = if (officerPhone.length >= 10) officerPhone.takeLast(10) else officerPhone
                            assessmentsByPhone[p10]?.let { matchedSet.addAll(it) }
                        }
                        if (masterId.isNotEmpty()) {
                            assessmentsByUserId[masterId.lowercase()]?.let { matchedSet.addAll(it) }
                        }
                        if (sampleId.isNotEmpty()) {
                            assessmentsByUserId[sampleId.lowercase()]?.let { matchedSet.addAll(it) }
                        }
                        if (officerEmail.isNotEmpty()) {
                            assessmentsByEmail[officerEmail.lowercase()]?.let { matchedSet.addAll(it) }
                        }
                        matchedSet.toList()
                    }

                    var passedCount = 0
                    var failedCount = 0
                    var totalScore = 0.0
                    for (k in 0 until matchedAssessments.size) {
                        val a = matchedAssessments[k]
                        if (a.pass.equals("yes", ignoreCase = true)) passedCount++
                        else if (a.pass.equals("no", ignoreCase = true)) failedCount++
                        totalScore += a.latestPercentage
                    }
                    val totalAssessed = passedCount + failedCount
                    val passRate = if (totalAssessed > 0) ((passedCount.toFloat() / totalAssessed) * 100).toInt() else 0
                    val avgScore = if (matchedAssessments.isNotEmpty()) (totalScore / matchedAssessments.size).toFloat() else 0f

                    // Weighted quality performance formula:
                    // Courses completed weighted 60%, Passed exams bonus weighted 30%, Average exam score scaled weighted 10%
                    val perfScore = (count * 10f) + (passedCount * 15f) - (failedCount * 5f) + (avgScore * 0.2f)

                    val officerUserId = if (sampleId.isNotEmpty()) sampleId else masterId

                    LearnerStat(
                        key = key,
                        name = meta.first,
                        designation = meta.second,
                        completedCount = count,
                        passedCount = passedCount,
                        failedCount = failedCount,
                        passRate = passRate,
                        avgScore = if (avgScore.isNaN()) 0f else avgScore,
                        posting = officerPosting,
                        pno = officerPno,
                        phone = officerPhone,
                        performanceScore = perfScore,
                        userId = officerUserId
                    )
                }
                .distinctBy { getCanonicalLearnerKey(it) }
                .sortedWith(
                    compareByDescending<LearnerStat> { it.completedCount }
                        .thenByDescending { it.passedCount }
                        .thenByDescending { it.avgScore }
                        .thenByDescending { it.passRate }
                        .thenByDescending { it.performanceScore }
                        .thenBy { it.name }
                )

            val currentState = _uiState.value
            val (metrics, sortedStandard, matrix) = calculateFilteredAndMatrix(
                progress = progress,
                masters = masters,
                selectedCourses = currentState.selectedCourses,
                selectedPostings = currentState.selectedPostings,
                activeStatusTiles = currentState.activeStatusTiles,
                searchQuery = currentState.searchQuery,
                matrixSearchQuery = currentState.matrixSearchQuery,
                sortColumn = currentState.sortColumn,
                sortOrder = currentState.sortOrder,
                matrixSortColumn = currentState.matrixSortColumn,
                matrixSortOrder = currentState.matrixSortOrder
            )

            _uiState.update {
                it.copy(
                    progressRecords = progress,
                    masterOfficers = masters,
                    allCourseNames = allCourses,
                    allPostingNames = allPostings,
                    courseStats = courseStatsList,
                    topLearners = topLearnersList,
                    allTopLearners = topLearnersList,
                    kpiMetrics = metrics,
                    filteredStandardRecords = sortedStandard,
                    matrixRows = matrix,
                    isLoading = false,
                    isImportDialogOpen = false,
                    statusMessage = statusMsg,
                    dataTimestamp = actualTimestamp,
                    originalReportDate = actualOrigDate,
                    standardPage = 1,
                    matrixPage = 1,
                    visibleItemLimit = 40,
                    assessmentRecords = assessmentsToSet,
                    selectedCoursesCompletedOfficersCount = computeSelectedCoursesCompletedCount(progress, currentState.selectedCourses),
                    selectedPostingsOfficersCount = computeSelectedPostingsOfficersCount(masters, progress, currentState.selectedPostings)
                )
            }
            try { System.gc() } catch (_: Throwable) {}
        } catch (t: Throwable) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    isImportDialogOpen = false,
                    statusMessage = "Dataset processing error: ${t.localizedMessage ?: "Memory or format issue"}"
                )
            }
        }
    }
}

    fun clearAllData() {
        viewModelScope.launch {
            DataPersistenceManager.clearDataset(getApplication())
            _uiState.update {
                it.copy(
                    progressRecords = emptyList(),
                    masterOfficers = emptyList(),
                    selectedCourses = emptySet(),
                    selectedPostings = emptySet(),
                    activeStatusTiles = emptySet(),
                    searchQuery = "",
                    matrixSearchQuery = "",
                    allCourseNames = emptyList(),
                    allPostingNames = emptyList(),
                    courseStats = emptyList(),
                    topLearners = emptyList(),
                    allTopLearners = emptyList(),
                    filteredStandardRecords = emptyList(),
                    matrixRows = emptyList(),
                    standardPage = 1,
                    matrixPage = 1,
                    dataTimestamp = "",
                    assessmentRecords = emptyList(),
                    statusMessage = "All datasets and local cache cleared."
                )
            }
        }
    }

    fun toggleCourseFilter(courseName: String) {
        _uiState.update {
            val set = it.selectedCourses.toMutableSet()
            if (set.contains(courseName)) set.remove(courseName) else set.add(courseName)
            it.copy(selectedCourses = set, standardPage = 1, matrixPage = 1, visibleItemLimit = 40)
        }
        recomputeFilteredData()
    }

    fun selectAllCourses() {
        val all = _uiState.value.allCourseNames.map { it.first }.toSet()
        _uiState.update { it.copy(selectedCourses = all, standardPage = 1, matrixPage = 1, visibleItemLimit = 40) }
        recomputeFilteredData()
    }

    fun clearCourseFilters() {
        _uiState.update { it.copy(selectedCourses = emptySet(), standardPage = 1, matrixPage = 1, visibleItemLimit = 40) }
        recomputeFilteredData()
    }

    fun togglePostingFilter(posting: String) {
        _uiState.update {
            val set = it.selectedPostings.toMutableSet()
            if (set.contains(posting)) set.remove(posting) else set.add(posting)
            it.copy(selectedPostings = set, standardPage = 1, matrixPage = 1, visibleItemLimit = 40)
        }
        recomputeFilteredData()
    }

    fun selectAllPostings() {
        val all = _uiState.value.allPostingNames.map { it.first }.toSet()
        _uiState.update { it.copy(selectedPostings = all, standardPage = 1, matrixPage = 1, visibleItemLimit = 40) }
        recomputeFilteredData()
    }

    fun clearPostingFilters() {
        _uiState.update { it.copy(selectedPostings = emptySet(), standardPage = 1, matrixPage = 1, visibleItemLimit = 40) }
        recomputeFilteredData()
    }

    fun toggleStatusTile(status: String) {
        _uiState.update {
            val set = it.activeStatusTiles.toMutableSet()
            if (set.contains(status)) set.remove(status) else set.add(status)
            it.copy(activeStatusTiles = set, standardPage = 1, matrixPage = 1, visibleItemLimit = 40)
        }
        recomputeFilteredData()
    }

    fun resetAllFilters() {
        _uiState.update {
            it.copy(
                selectedCourses = emptySet(),
                selectedPostings = emptySet(),
                activeStatusTiles = emptySet(),
                searchQuery = "",
                matrixSearchQuery = "",
                standardPage = 1,
                matrixPage = 1,
                visibleItemLimit = 40
            )
        }
        recomputeFilteredData()
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query, standardPage = 1, visibleItemLimit = 40) }
        recomputeFilteredData()
    }

    fun setMatrixSearchQuery(query: String) {
        _uiState.update { it.copy(matrixSearchQuery = query, matrixPage = 1) }
        recomputeFilteredData()
    }

    fun setStandardPage(page: Int) {
        _uiState.update { it.copy(standardPage = page.coerceAtLeast(1)) }
    }

    fun setMatrixPage(page: Int) {
        _uiState.update { it.copy(matrixPage = page.coerceAtLeast(1)) }
    }

    fun loadMoreItems() {
        _uiState.update {
            val next = it.visibleItemLimit + 40
            it.copy(visibleItemLimit = next)
        }
    }

    fun toggleInfiniteScroll() {
        _uiState.update { it.copy(isInfiniteScrollEnabled = !it.isInfiniteScrollEnabled) }
    }

    fun toggleFullScreenMode() {
        _uiState.update { it.copy(isFullScreenMode = !it.isFullScreenMode) }
    }

    fun toggleDarkMode() {
        _uiState.update { it.copy(isDarkMode = !it.isDarkMode) }
    }

    fun setDarkMode(dark: Boolean) {
        _uiState.update { it.copy(isDarkMode = dark) }
    }

    fun setStatusMessage(message: String) {
        _uiState.update { it.copy(statusMessage = message) }
    }

    fun exportStandardTableToXlsx(context: android.content.Context, selectedColumns: Set<String> = emptySet()): String {
        return com.example.util.ExcelExporter.exportStandardTableToXlsx(
            context = context,
            fileName = "IgotTool_Standard_Records.xlsx",
            records = _uiState.value.filteredStandardRecords,
            selectedColumns = selectedColumns
        )
    }

    fun exportMatrixToXlsx(
        context: android.content.Context,
        selectedCourses: List<String> = emptyList(),
        selectedBaseCols: Set<String> = emptySet()
    ): String {
        val courses = if (selectedCourses.isNotEmpty()) {
            selectedCourses
        } else if (_uiState.value.selectedCourses.isNotEmpty()) {
            _uiState.value.selectedCourses.toList()
        } else {
            _uiState.value.allCourseNames.map { it.first }
        }
        return com.example.util.ExcelExporter.exportMatrixToXlsx(
            context = context,
            fileName = "IgotTool_Completion_Matrix.xlsx",
            rows = _uiState.value.matrixRows,
            courses = courses,
            selectedBaseCols = selectedBaseCols
        )
    }

    private fun getCanonicalLearnerKey(l: LearnerStat): String {
        val p = l.pno.trim()
        if (p.isNotEmpty()) return "PNO_$p"
        val uid = l.userId.trim()
        if (uid.isNotEmpty()) return "IGOT_$uid"
        val ph = l.phone.trim()
        if (ph.isNotEmpty()) {
            val p10 = if (ph.length >= 10) ph.takeLast(10) else ph
            return "PH_$p10"
        }
        val nm = l.name.trim().lowercase().filterNot { it.isWhitespace() }
        if (nm.isNotEmpty()) return "NM_$nm"
        return l.key
    }

    private fun prepareScopedTopLearners(
        baseLearners: List<LearnerStat>,
        criteria: com.example.ui.dialogs.TopOfficersRankingCriteria
    ): List<LearnerStat> {
        val state = _uiState.value
        val selectedCoursesList = state.selectedCourses.toList()

        // 1. Absolute deduplication by canonical officer identity
        val distinctOfficers = baseLearners.distinctBy { getCanonicalLearnerKey(it) }

        val isAlreadyScoped = selectedCoursesList.isNotEmpty() && baseLearners.isNotEmpty() &&
            (baseLearners === state.topLearners || baseLearners.any { it.performanceScore != 0f })

        // 2. If courses are selected, calculate exact stats for the selected courses via single-pass indexing
        val scopedList = if (selectedCoursesList.isNotEmpty() && !isAlreadyScoped) {
            val selLower = selectedCoursesList.map { it.lowercase().trim() }.filter { it.isNotEmpty() }.toSet()

            // Pre-index progress records in O(P) single pass for instant lookups
            val progressByOfficerKey = HashMap<String, MutableList<TrainingRecord>>()
            val progressByPno = HashMap<String, MutableList<TrainingRecord>>()
            val progressByUserId = HashMap<String, MutableList<TrainingRecord>>()
            val progressByPhone = HashMap<String, MutableList<TrainingRecord>>()
            val progressByName = HashMap<String, MutableList<TrainingRecord>>()

            for (i in 0 until state.progressRecords.size) {
                val r = state.progressRecords[i]
                val rCourse = r.courseName.lowercase().trim()
                val isProgressMatch = selLower.contains(rCourse) ||
                    (selLower.size <= 5 && selLower.any { sel -> rCourse.isNotEmpty() && (rCourse.contains(sel) || sel.contains(rCourse)) })
                if (isProgressMatch) {
                    progressByOfficerKey.getOrPut(r.userKey) { ArrayList(2) }.add(r)
                    if (r.pno.isNotBlank()) progressByPno.getOrPut(r.pno.trim()) { ArrayList(2) }.add(r)
                    if (r.userId.isNotBlank()) progressByUserId.getOrPut(r.userId.trim().lowercase()) { ArrayList(2) }.add(r)
                    val ph = r.phone.trim()
                    if (ph.isNotEmpty()) {
                        val p10 = if (ph.length >= 10) ph.takeLast(10) else ph
                        progressByPhone.getOrPut(p10) { ArrayList(2) }.add(r)
                    }
                    val nm = r.fullName.trim().lowercase()
                    if (nm.isNotEmpty()) progressByName.getOrPut(nm) { ArrayList(2) }.add(r)
                }
            }

            // Pre-index assessment records in O(A) single pass for instant lookups
            val assessByPno = HashMap<String, MutableList<UserAssessmentRecord>>()
            val assessByUserId = HashMap<String, MutableList<UserAssessmentRecord>>()
            val assessByPhone = HashMap<String, MutableList<UserAssessmentRecord>>()
            val assessByName = HashMap<String, MutableList<UserAssessmentRecord>>()

            for (i in 0 until state.assessmentRecords.size) {
                val a = state.assessmentRecords[i]
                val aC = a.courseName.lowercase().trim()
                val aT = a.assessmentName.lowercase().trim()
                val isMatch = selLower.contains(aC) || selLower.contains(aT) ||
                    (selLower.size <= 5 && selLower.any { sel -> (aC.isNotEmpty() && (aC.contains(sel) || sel.contains(aC))) ||
                        (aT.isNotEmpty() && (aT.contains(sel) || sel.contains(aT))) })
                if (isMatch) {
                    if (a.pno.isNotBlank()) assessByPno.getOrPut(a.pno.trim()) { ArrayList(2) }.add(a)
                    if (a.userId.isNotBlank()) assessByUserId.getOrPut(a.userId.trim().lowercase()) { ArrayList(2) }.add(a)
                    val ph = a.phone.trim()
                    if (ph.isNotEmpty()) {
                        val p10 = if (ph.length >= 10) ph.takeLast(10) else ph
                        assessByPhone.getOrPut(p10) { ArrayList(2) }.add(a)
                    }
                    val nm = a.fullName.trim().lowercase()
                    if (nm.isNotEmpty()) assessByName.getOrPut(nm) { ArrayList(2) }.add(a)
                }
            }

            distinctOfficers.map { l ->
                val oPno = l.pno.trim()
                val oUserId = l.userId.trim().lowercase()
                val oPhone = l.phone.trim()
                val p10 = if (oPhone.length >= 10) oPhone.takeLast(10) else oPhone
                val oNameLower = l.name.trim().lowercase()

                val matchedAssessments = LinkedHashSet<UserAssessmentRecord>()
                if (oPno.isNotEmpty()) assessByPno[oPno]?.let { matchedAssessments.addAll(it) }
                if (oUserId.isNotEmpty()) assessByUserId[oUserId]?.let { matchedAssessments.addAll(it) }
                if (p10.isNotEmpty()) assessByPhone[p10]?.let { matchedAssessments.addAll(it) }
                if (oNameLower.isNotEmpty()) assessByName[oNameLower]?.let { matchedAssessments.addAll(it) }

                val distinctAssessments = matchedAssessments.distinctBy {
                    "${it.courseName.lowercase().trim()}:::${it.assessmentName.lowercase().trim()}"
                }

                var pCount = 0
                var fCount = 0
                var tScore = 0.0
                for (a in distinctAssessments) {
                    val p = a.pass.trim().lowercase()
                    if (p in listOf("yes", "pass", "passed", "true", "1", "y")) pCount++
                    else if (p in listOf("no", "fail", "failed", "false", "0", "n")) fCount++
                    tScore += a.latestPercentage
                }
                val tAssessed = pCount + fCount
                val pRate = if (tAssessed > 0) ((pCount.toFloat() / tAssessed) * 100).toInt() else 0
                val avgSc = if (distinctAssessments.isNotEmpty()) (tScore / distinctAssessments.size).toFloat() else 0f

                // Matched progress records for selected courses
                val matchedProgress = LinkedHashSet<TrainingRecord>()
                progressByOfficerKey[l.key]?.let { matchedProgress.addAll(it) }
                if (oPno.isNotEmpty()) progressByPno[oPno]?.let { matchedProgress.addAll(it) }
                if (oUserId.isNotEmpty()) progressByUserId[oUserId]?.let { matchedProgress.addAll(it) }
                if (p10.isNotEmpty()) progressByPhone[p10]?.let { matchedProgress.addAll(it) }
                if (oNameLower.isNotEmpty()) progressByName[oNameLower]?.let { matchedProgress.addAll(it) }

                val distinctProgress = matchedProgress.distinctBy { it.courseName.lowercase().trim() }
                val compInSel = distinctProgress.count { it.status.equals("completed", true) || it.progressPct >= 100f }
                val perfScore = (compInSel * 10f) + (pCount * 15f) - (fCount * 5f) + (avgSc * 0.2f)

                l.copy(
                    completedCount = if (distinctProgress.isNotEmpty()) compInSel else l.completedCount,
                    passedCount = pCount,
                    failedCount = fCount,
                    passRate = pRate,
                    avgScore = if (avgSc.isNaN()) 0f else avgSc,
                    performanceScore = perfScore
                )
            }
        } else {
            distinctOfficers
        }

        // 3. Multi-tier tie-breaking sorting (prevents all 1st place ties when multiple officers completed all courses)
        return when (criteria) {
            com.example.ui.dialogs.TopOfficersRankingCriteria.COMPLETED_COURSES -> scopedList.sortedWith(
                compareByDescending<LearnerStat> { it.completedCount }
                    .thenByDescending { it.passedCount }
                    .thenByDescending { it.avgScore }
                    .thenByDescending { it.passRate }
                    .thenByDescending { it.performanceScore }
                    .thenBy { it.name }
            )
            com.example.ui.dialogs.TopOfficersRankingCriteria.BALANCED_PERFORMANCE -> scopedList.sortedWith(
                compareByDescending<LearnerStat> { it.performanceScore }
                    .thenByDescending { it.completedCount }
                    .thenByDescending { it.passedCount }
                    .thenByDescending { it.avgScore }
                    .thenBy { it.name }
            )
            com.example.ui.dialogs.TopOfficersRankingCriteria.EXAM_PASSES -> scopedList.sortedWith(
                compareByDescending<LearnerStat> { it.passedCount }
                    .thenByDescending { it.completedCount }
                    .thenByDescending { it.avgScore }
                    .thenByDescending { it.passRate }
                    .thenBy { it.name }
            )
            com.example.ui.dialogs.TopOfficersRankingCriteria.PASS_PERCENTAGE -> scopedList.sortedWith(
                compareByDescending<LearnerStat> { it.passRate }
                    .thenByDescending { it.avgScore }
                    .thenByDescending { it.passedCount }
                    .thenByDescending { it.completedCount }
                    .thenBy { it.name }
            )
        }
    }

    fun exportTopLearnersToXlsx(
        context: android.content.Context,
        limit: Int = 50,
        criteria: com.example.ui.dialogs.TopOfficersRankingCriteria = com.example.ui.dialogs.TopOfficersRankingCriteria.BALANCED_PERFORMANCE,
        includePosting: Boolean = true,
        includeExams: Boolean = true,
        includePassRate: Boolean = true,
        includeAvgScore: Boolean = true,
        includePno: Boolean = true,
        customLearners: List<LearnerStat>? = null
    ): String {
        val baseList = customLearners ?: _uiState.value.topLearners
        val sortedList = prepareScopedTopLearners(baseList, criteria)
        val actualLimit = if (limit > 0) minOf(sortedList.size, limit) else sortedList.size
        val selectedCoursesList = _uiState.value.selectedCourses.toList()
        val selectedPostingsList = _uiState.value.selectedPostings.toList()
        val activeStatusTilesList = _uiState.value.activeStatusTiles.toList()
        return com.example.util.ExcelExporter.exportTopLearnersToXlsx(
            context = context,
            fileName = "IgotTool_Top_Active_Officers.xlsx",
            learners = sortedList,
            limit = actualLimit,
            criteriaLabel = criteria.label,
            includePosting = includePosting,
            includeExams = includeExams,
            includePassRate = includePassRate,
            includeAvgScore = includeAvgScore,
            includePno = includePno,
            selectedCourses = selectedCoursesList,
            selectedPostings = selectedPostingsList,
            activeStatusTiles = activeStatusTilesList
        )
    }

    fun exportTopLearnersToPdf(
        context: android.content.Context,
        limit: Int = 50,
        criteria: com.example.ui.dialogs.TopOfficersRankingCriteria = com.example.ui.dialogs.TopOfficersRankingCriteria.BALANCED_PERFORMANCE,
        includePosting: Boolean = true,
        includeExams: Boolean = true,
        includePassRate: Boolean = true,
        includeAvgScore: Boolean = true,
        includePno: Boolean = true,
        customLearners: List<LearnerStat>? = null
    ): String {
        val baseList = customLearners ?: _uiState.value.topLearners
        val sortedList = prepareScopedTopLearners(baseList, criteria)
        val actualLimit = if (limit > 0) minOf(sortedList.size, limit) else sortedList.size
        val selectedCoursesList = _uiState.value.selectedCourses.toList()
        val selectedPostingsList = _uiState.value.selectedPostings.toList()
        val activeStatusTilesList = _uiState.value.activeStatusTiles.toList()
        return com.example.util.ExcelExporter.exportTopLearnersToPdf(
            context = context,
            fileName = "IgotTool_Top_Active_Officers_Infographic.pdf",
            learners = sortedList,
            limit = actualLimit,
            criteriaLabel = criteria.label,
            includePosting = includePosting,
            includeExams = includeExams,
            includePassRate = includePassRate,
            includeAvgScore = includeAvgScore,
            includePno = includePno,
            selectedCourses = selectedCoursesList,
            selectedPostings = selectedPostingsList,
            activeStatusTiles = activeStatusTilesList
        )
    }

    fun exportTopLearnersToPdfAsync(
        context: android.content.Context,
        limit: Int = 50,
        criteria: com.example.ui.dialogs.TopOfficersRankingCriteria = com.example.ui.dialogs.TopOfficersRankingCriteria.BALANCED_PERFORMANCE,
        includePosting: Boolean = true,
        includeExams: Boolean = true,
        includePassRate: Boolean = true,
        includeAvgScore: Boolean = true,
        includePno: Boolean = true,
        customLearners: List<LearnerStat>? = null,
        onComplete: (String) -> Unit = {}
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(statusMessage = "Generating Top Officers PDF...") }
            val msg = exportTopLearnersToPdf(
                context = context,
                limit = limit,
                criteria = criteria,
                includePosting = includePosting,
                includeExams = includeExams,
                includePassRate = includePassRate,
                includeAvgScore = includeAvgScore,
                includePno = includePno,
                customLearners = customLearners
            )
            withContext(Dispatchers.Main) {
                _uiState.update { it.copy(statusMessage = msg) }
                onComplete(msg)
            }
        }
    }

    fun exportTopLearnersToXlsxAsync(
        context: android.content.Context,
        limit: Int = 50,
        criteria: com.example.ui.dialogs.TopOfficersRankingCriteria = com.example.ui.dialogs.TopOfficersRankingCriteria.BALANCED_PERFORMANCE,
        includePosting: Boolean = true,
        includeExams: Boolean = true,
        includePassRate: Boolean = true,
        includeAvgScore: Boolean = true,
        includePno: Boolean = true,
        customLearners: List<LearnerStat>? = null,
        onComplete: (String) -> Unit = {}
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(statusMessage = "Generating Top Officers Excel file...") }
            val msg = exportTopLearnersToXlsx(
                context = context,
                limit = limit,
                criteria = criteria,
                includePosting = includePosting,
                includeExams = includeExams,
                includePassRate = includePassRate,
                includeAvgScore = includeAvgScore,
                includePno = includePno,
                customLearners = customLearners
            )
            withContext(Dispatchers.Main) {
                _uiState.update { it.copy(statusMessage = msg) }
                onComplete(msg)
            }
        }
    }

    fun exportCoursesToXlsx(
        context: android.content.Context,
        limit: Int = 50,
        criteria: com.example.ui.dialogs.CoursesRankingCriteria = com.example.ui.dialogs.CoursesRankingCriteria.MOST_ENROLLED,
        includeBreakdown: Boolean = true,
        includeExams: Boolean = true,
        columns: List<com.example.ui.dialogs.CourseExportColumn> = com.example.ui.dialogs.CourseExportColumn.DEFAULT_COLUMNS,
        totalEmployees: Int = 0,
        customCourses: List<com.example.model.CourseStat>? = null
    ): String {
        val baseList = customCourses ?: _uiState.value.courseStats
        val sorted = when (criteria) {
            com.example.ui.dialogs.CoursesRankingCriteria.MOST_ENROLLED -> baseList.sortedByDescending { it.totalEnrolled }
            com.example.ui.dialogs.CoursesRankingCriteria.MOST_COMPLETED -> baseList.sortedByDescending { it.completed }
            com.example.ui.dialogs.CoursesRankingCriteria.HIGHEST_COMPLETION_RATE -> baseList.sortedByDescending { it.completionPct }
            com.example.ui.dialogs.CoursesRankingCriteria.ASSESSED_FIRST -> baseList.sortedWith(
                compareByDescending<com.example.model.CourseStat> { it.hasAssessment }
                    .thenByDescending { it.passedCount }
                    .thenByDescending { it.totalEnrolled }
            )
        }
        val effectiveEmployees = if (totalEmployees > 0) totalEmployees else {
            if (_uiState.value.masterOfficers.isNotEmpty()) _uiState.value.masterOfficers.size
            else if (_uiState.value.kpiMetrics.totalMasterOfficers > 0) _uiState.value.kpiMetrics.totalMasterOfficers
            else _uiState.value.topLearners.size
        }
        return com.example.util.ExcelExporter.exportCoursesToXlsx(
            context = context,
            fileName = "IgotTool_Courses_by_Enrollment.xlsx",
            courses = sorted,
            limit = if (customCourses != null) sorted.size else limit,
            criteriaLabel = criteria.label,
            includeBreakdown = includeBreakdown,
            includeExams = includeExams,
            columns = columns,
            totalEmployees = effectiveEmployees
        )
    }

    fun exportCoursesToPdf(
        context: android.content.Context,
        limit: Int = 50,
        criteria: com.example.ui.dialogs.CoursesRankingCriteria = com.example.ui.dialogs.CoursesRankingCriteria.MOST_ENROLLED,
        includeBreakdown: Boolean = true,
        includeExams: Boolean = true,
        separateExamSections: Boolean = true,
        columns: List<com.example.ui.dialogs.CourseExportColumn> = com.example.ui.dialogs.CourseExportColumn.DEFAULT_COLUMNS,
        totalEmployees: Int = 0,
        customCourses: List<com.example.model.CourseStat>? = null
    ): String {
        val baseList = customCourses ?: _uiState.value.courseStats
        val sorted = when (criteria) {
            com.example.ui.dialogs.CoursesRankingCriteria.MOST_ENROLLED -> baseList.sortedByDescending { it.totalEnrolled }
            com.example.ui.dialogs.CoursesRankingCriteria.MOST_COMPLETED -> baseList.sortedByDescending { it.completed }
            com.example.ui.dialogs.CoursesRankingCriteria.HIGHEST_COMPLETION_RATE -> baseList.sortedByDescending { it.completionPct }
            com.example.ui.dialogs.CoursesRankingCriteria.ASSESSED_FIRST -> baseList.sortedWith(
                compareByDescending<com.example.model.CourseStat> { it.hasAssessment }
                    .thenByDescending { it.passedCount }
                    .thenByDescending { it.totalEnrolled }
            )
        }
        val effectiveEmployees = if (totalEmployees > 0) totalEmployees else {
            if (_uiState.value.masterOfficers.isNotEmpty()) _uiState.value.masterOfficers.size
            else if (_uiState.value.kpiMetrics.totalMasterOfficers > 0) _uiState.value.kpiMetrics.totalMasterOfficers
            else _uiState.value.topLearners.size
        }
        return com.example.util.ExcelExporter.exportCoursesToPdf(
            context = context,
            fileName = "IgotTool_Courses_by_Enrollment_Infographic.pdf",
            courses = sorted,
            limit = if (customCourses != null) sorted.size else limit,
            criteriaLabel = criteria.label,
            includeBreakdown = includeBreakdown,
            includeExams = includeExams,
            separateExamSections = separateExamSections,
            columns = columns,
            totalEmployees = effectiveEmployees
        )
    }

    fun setViewMode(viewMode: ViewMode) {
        _uiState.update { it.copy(currentView = viewMode) }
    }

    fun setSorting(column: SortColumn) {
        _uiState.update {
            val newOrder = if (it.sortColumn == column) {
                if (it.sortOrder == SortOrder.ASC) SortOrder.DESC else SortOrder.ASC
            } else {
                SortOrder.ASC
            }
            it.copy(sortColumn = column, sortOrder = newOrder, standardPage = 1, visibleItemLimit = 40)
        }
        recomputeFilteredData()
    }

    fun setMatrixSorting(column: SortColumn) {
        _uiState.update {
            val newOrder = if (it.matrixSortColumn == column) {
                if (it.matrixSortOrder == SortOrder.ASC) SortOrder.DESC else SortOrder.ASC
            } else {
                if (column == SortColumn.SCORE) SortOrder.DESC else SortOrder.ASC
            }
            it.copy(matrixSortColumn = column, matrixSortOrder = newOrder, matrixPage = 1)
        }
        recomputeFilteredData()
    }

    fun openOfficerModal(userKey: String, focusCourseName: String = "") {
        val state = _uiState.value
        val initialUserRecords = state.progressRecords.filter { it.userKey == userKey }
        var master = state.masterOfficers.find { it.canonicalKey == userKey }

        // Secondary fallback to link master officer if userKey differed
        if (master == null && initialUserRecords.isNotEmpty()) {
            val sample = initialUserRecords.first()
            val sPno = sample.pno.trim()
            val sUserId = sample.userId.trim().lowercase()
            val sEmail = sample.email.trim().lowercase()
            val sPhone = sample.phone.trim()
            val sP10 = if (sPhone.length >= 10) sPhone.takeLast(10) else sPhone
            val sName = sample.fullName.trim().lowercase().filterNot { it.isWhitespace() }

            master = state.masterOfficers.firstOrNull { m ->
                val mPno = m.pno.trim()
                val mUserId = m.id.trim().lowercase()
                val mEmail = m.email.trim().lowercase()
                val mPhone = m.phone.trim()
                val mP10 = if (mPhone.length >= 10) mPhone.takeLast(10) else mPhone
                val mName = m.name.trim().lowercase().filterNot { it.isWhitespace() }

                (sPno.isNotEmpty() && mPno.isNotEmpty() && sPno == mPno) ||
                (sUserId.isNotEmpty() && mUserId.isNotEmpty() && sUserId == mUserId) ||
                (sEmail.isNotEmpty() && mEmail.isNotEmpty() && sEmail == mEmail) ||
                (sP10.isNotEmpty() && mP10.isNotEmpty() && sP10 == mP10) ||
                (sName.isNotEmpty() && mName.isNotEmpty() && sName == mName)
            }
        }

        // If clicked from master list (e.g. Completion Matrix) and initialUserRecords was empty, search by secondary fields
        val allUserRecords = if (initialUserRecords.isEmpty() && master != null) {
            val mPno = master.pno.trim()
            val mUserId = master.id.trim().lowercase()
            val mEmail = master.email.trim().lowercase()
            val mPhone = master.phone.trim()
            val mP10 = if (mPhone.length >= 10) mPhone.takeLast(10) else mPhone
            val mName = master.name.trim().lowercase().filterNot { it.isWhitespace() }

            state.progressRecords.filter { r ->
                val rPno = r.pno.trim()
                val rUserId = r.userId.trim().lowercase()
                val rEmail = r.email.trim().lowercase()
                val rPhone = r.phone.trim()
                val rP10 = if (rPhone.length >= 10) rPhone.takeLast(10) else rPhone
                val rName = r.fullName.trim().lowercase().filterNot { it.isWhitespace() }

                (mPno.isNotEmpty() && rPno.isNotEmpty() && mPno == rPno) ||
                (mUserId.isNotEmpty() && rUserId.isNotEmpty() && mUserId == rUserId) ||
                (mEmail.isNotEmpty() && rEmail.isNotEmpty() && mEmail == rEmail) ||
                (mP10.isNotEmpty() && rP10.isNotEmpty() && mP10 == rP10) ||
                (mName.isNotEmpty() && rName.isNotEmpty() && mName == rName)
            }
        } else {
            initialUserRecords
        }

        val activeRecord = if (focusCourseName.isNotEmpty()) {
            allUserRecords.find { it.courseName == focusCourseName } ?: allUserRecords.firstOrNull()
        } else {
            allUserRecords.firstOrNull()
        }

        val timelineMap = LinkedHashMap<String, MutableList<TrainingRecord>>()
        allUserRecords.forEach { r ->
            val date = if (r.completedOn != "—") r.completedOn else r.enrolledOn
            val period = if (date.length >= 7) date.take(7) else "General"
            timelineMap.getOrPut(period) { mutableListOf() }.add(r)
        }

        val timelineList = timelineMap.entries.map { (p, recs) ->
            val comp = recs.count { it.status.equals("completed", true) || it.progressPct >= 100f }
            TimelineMonth(
                period = p,
                completedCount = comp,
                totalCount = recs.size,
                courseNames = recs.map { it.courseName }
            )
        }.sortedByDescending { it.period }

        _uiState.update {
            it.copy(
                selectedOfficerRecord = activeRecord,
                selectedOfficerAllRecords = allUserRecords,
                selectedOfficerMaster = master,
                selectedOfficerTimeline = timelineList,
                isOfficerModalOpen = true
            )
        }
    }

    fun closeOfficerModal() {
        _uiState.update { it.copy(isOfficerModalOpen = false) }
    }

    fun openSlicersSheet(open: Boolean) {
        _uiState.update { it.copy(isSlicersSheetOpen = open) }
    }

    fun openCloudSyncDialog(open: Boolean) {
        _uiState.update { it.copy(isCloudSyncOpen = open) }
    }

    fun openImportDialog(open: Boolean) {
        _uiState.update { it.copy(isImportDialogOpen = open) }
    }

    fun openExportDialog(open: Boolean) {
        _uiState.update { it.copy(isExportDialogOpen = open) }
    }

    fun openCreditsDialog(open: Boolean) {
        _uiState.update { it.copy(isCreditsDialogOpen = open) }
    }

    fun openMatrixExportDialog(open: Boolean) {
        _uiState.update { it.copy(isMatrixExportDialogOpen = open) }
    }

    fun openTopOfficersExportDialog(open: Boolean) {
        _uiState.update { it.copy(isTopOfficersExportDialogOpen = open) }
    }

    fun openCoursesExportDialog(open: Boolean) {
        _uiState.update { it.copy(isCoursesExportDialogOpen = open) }
    }

    fun openCoursesVerticalModal(open: Boolean) {
        _uiState.update { it.copy(isCoursesVerticalModalOpen = open) }
    }

    fun exportCoursesInfographicImage(
        context: Context,
        courses: List<CourseStat>,
        totalEmployees: Int
    ): String {
        return ExcelExporter.exportCoursesInfographicImage(
            context = context,
            courses = courses,
            totalEmployees = totalEmployees
        )
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun getStoredCloudUrls(): Pair<String, String> {
        return DataPersistenceManager.getUrls(getApplication())
    }

    fun getStoredFolderUrl(): String {
        return DataPersistenceManager.getFolderUrl(getApplication())
    }

    private fun computeSelectedCoursesCompletedCount(
        progress: List<TrainingRecord>,
        selectedCourses: Set<String>
    ): Int {
        if (selectedCourses.isEmpty()) return 0
        val targetCourseLower = HashSet<String>(selectedCourses.size)
        for (c in selectedCourses) {
            val t = c.lowercase().trim()
            if (t.isNotEmpty()) targetCourseLower.add(t)
        }
        val distinctOfficers = HashSet<String>()
        for (i in 0 until progress.size) {
            val r = progress[i]
            if (targetCourseLower.contains(r.courseName.lowercase().trim())) {
                distinctOfficers.add(r.userKey)
            }
        }
        return distinctOfficers.size
    }

    private fun computeSelectedPostingsOfficersCount(
        masters: List<MasterOfficer>,
        progress: List<TrainingRecord>,
        selectedPostings: Set<String>
    ): Int {
        if (selectedPostings.isEmpty()) return 0
        val targetPostingsLower = HashSet<String>(selectedPostings.size)
        for (p in selectedPostings) {
            val t = p.lowercase().trim()
            if (t.isNotEmpty()) targetPostingsLower.add(t)
        }
        val distinctOfficers = HashSet<String>()
        if (masters.isNotEmpty()) {
            for (i in 0 until masters.size) {
                val m = masters[i]
                if (targetPostingsLower.contains(m.posting.lowercase().trim())) {
                    distinctOfficers.add(m.canonicalKey)
                }
            }
        } else {
            for (i in 0 until progress.size) {
                val r = progress[i]
                if (targetPostingsLower.contains(r.posting.lowercase().trim())) {
                    distinctOfficers.add(r.userKey)
                }
            }
        }
        return distinctOfficers.size
    }

    private fun recomputeFilteredData() {
        filterJob?.cancel()
        filterJob = viewModelScope.launch(Dispatchers.Default) {
            val state = _uiState.value
            val (metrics, sortedStandard, matrix) = calculateFilteredAndMatrix(
                progress = state.progressRecords,
                masters = state.masterOfficers,
                selectedCourses = state.selectedCourses,
                selectedPostings = state.selectedPostings,
                activeStatusTiles = state.activeStatusTiles,
                searchQuery = state.searchQuery,
                matrixSearchQuery = state.matrixSearchQuery,
                sortColumn = state.sortColumn,
                sortOrder = state.sortOrder,
                matrixSortColumn = state.matrixSortColumn,
                matrixSortOrder = state.matrixSortOrder
            )

            val completedOfficersCount = computeSelectedCoursesCompletedCount(state.progressRecords, state.selectedCourses)
            val postingsOfficersCount = computeSelectedPostingsOfficersCount(state.masterOfficers, state.progressRecords, state.selectedPostings)

            val hasPowerSlicersFilter = state.selectedCourses.isNotEmpty() ||
                    state.selectedPostings.isNotEmpty() ||
                    state.activeStatusTiles.isNotEmpty()

            val activeTopLearners = if (hasPowerSlicersFilter && (state.allTopLearners.isNotEmpty() || sortedStandard.isNotEmpty() || state.progressRecords.isNotEmpty())) {
                val isSelectedCourseFilter = state.selectedCourses.isNotEmpty()
                val targetCourseLowerSet = state.selectedCourses.map { it.lowercase().trim() }.filter { it.isNotEmpty() }.toSet()
                val targetPostingsLowerSet = state.selectedPostings.map { it.lowercase().trim() }.filter { it.isNotEmpty() }.toSet()
                val filteredOfficerUserKeys = sortedStandard.map { it.userKey }.filter { it.isNotBlank() }.distinct()
                val existingLearnersByKey = state.allTopLearners.associateBy { it.key }

                // Pre-index progress records by userKey for selected courses in O(P) single pass (prevents quadratic phone lag)
                val progressByOfficerKey = HashMap<String, MutableList<TrainingRecord>>()
                if (isSelectedCourseFilter) {
                    for (i in 0 until state.progressRecords.size) {
                        val r = state.progressRecords[i]
                        if (targetCourseLowerSet.contains(r.courseName.lowercase().trim())) {
                            progressByOfficerKey.getOrPut(r.userKey) { ArrayList(2) }.add(r)
                        }
                    }
                }

                // Pre-index assessments for selected courses in O(A) single pass (prevents quadratic phone lag)
                val assessmentsByPno = HashMap<String, MutableList<UserAssessmentRecord>>()
                val assessmentsByUserId = HashMap<String, MutableList<UserAssessmentRecord>>()
                val assessmentsByPhone = HashMap<String, MutableList<UserAssessmentRecord>>()
                val assessmentsByName = HashMap<String, MutableList<UserAssessmentRecord>>()
                if (isSelectedCourseFilter && state.assessmentRecords.isNotEmpty()) {
                    for (i in 0 until state.assessmentRecords.size) {
                        val a = state.assessmentRecords[i]
                        val aCourseLower = a.courseName.lowercase().trim()
                        val aAssessLower = a.assessmentName.lowercase().trim()
                        val isCourseMatch = targetCourseLowerSet.contains(aCourseLower) ||
                                targetCourseLowerSet.contains(aAssessLower) ||
                                (targetCourseLowerSet.size <= 5 && targetCourseLowerSet.any { sel -> (aCourseLower.isNotEmpty() && (aCourseLower.contains(sel) || sel.contains(aCourseLower))) ||
                                        (aAssessLower.isNotEmpty() && (aAssessLower.contains(sel) || sel.contains(aAssessLower))) })

                        if (isCourseMatch) {
                            val aPnoDigits = a.pno.trim().filter { it.isDigit() }
                            val aPno = if (aPnoDigits.isNotEmpty() && aPnoDigits.length <= 9) aPnoDigits.padStart(9, '0') else aPnoDigits
                            if (aPno.isNotEmpty()) assessmentsByPno.getOrPut(aPno) { ArrayList(2) }.add(a)
                            val aUserId = a.userId.trim()
                            if (aUserId.isNotEmpty()) assessmentsByUserId.getOrPut(aUserId.lowercase()) { ArrayList(2) }.add(a)
                            val aPhone = a.phone.trim()
                            if (aPhone.isNotEmpty()) {
                                val p10 = if (aPhone.length >= 10) aPhone.takeLast(10) else aPhone
                                assessmentsByPhone.getOrPut(p10) { ArrayList(2) }.add(a)
                            }
                            val aNameLower = a.fullName.trim().lowercase()
                            if (aNameLower.isNotEmpty()) assessmentsByName.getOrPut(aNameLower) { ArrayList(2) }.add(a)
                        }
                    }
                }

                // Pre-index sample records, masters, and status matching counts to eliminate quadratic O(N*M) scans on tile filtering
                val sampleRecByOfficer = HashMap<String, TrainingRecord>(filteredOfficerUserKeys.size)
                for (i in 0 until sortedStandard.size) {
                    val r = sortedStandard[i]
                    if (!sampleRecByOfficer.containsKey(r.userKey)) {
                        sampleRecByOfficer[r.userKey] = r
                    }
                }

                val masterByCanonicalKey = HashMap<String, MasterOfficer>(state.masterOfficers.size)
                for (i in 0 until state.masterOfficers.size) {
                    val m = state.masterOfficers[i]
                    if (!masterByCanonicalKey.containsKey(m.canonicalKey)) {
                        masterByCanonicalKey[m.canonicalKey] = m
                    }
                }

                val statusCountsByOfficer = if (state.activeStatusTiles.isNotEmpty() && !state.activeStatusTiles.contains("Completed")) {
                    val counts = HashMap<String, Int>(filteredOfficerUserKeys.size)
                    for (i in 0 until sortedStandard.size) {
                        val k = sortedStandard[i].userKey
                        counts[k] = (counts[k] ?: 0) + 1
                    }
                    counts
                } else null

                val mappedLearners = filteredOfficerUserKeys.mapNotNull { uKey ->
                    val sampleRec = sampleRecByOfficer[uKey]
                    val matchingMaster = masterByCanonicalKey[uKey]
                    val sampleUserId = sampleRec?.userId?.trim() ?: ""
                    val masterUserId = matchingMaster?.id?.trim() ?: ""
                    val officerUserId = if (sampleUserId.isNotEmpty()) sampleUserId else masterUserId

                    val baseLearner = existingLearnersByKey[uKey]?.let {
                        if (it.userId.isEmpty() && officerUserId.isNotEmpty()) it.copy(userId = officerUserId) else it
                    } ?: LearnerStat(
                        key = uKey,
                        name = matchingMaster?.name ?: sampleRec?.fullName ?: "Officer",
                        designation = matchingMaster?.designation ?: sampleRec?.designation ?: "—",
                        posting = matchingMaster?.posting?.ifEmpty { sampleRec?.posting ?: "" } ?: sampleRec?.posting ?: "",
                        pno = (matchingMaster?.pno ?: sampleRec?.pno ?: "").trim(),
                        phone = (matchingMaster?.phone ?: sampleRec?.phone ?: "").trim(),
                        userId = officerUserId,
                        completedCount = 0
                    )

                    val actualPosting = matchingMaster?.posting?.ifEmpty { sampleRec?.posting ?: baseLearner.posting }
                        ?: sampleRec?.posting ?: baseLearner.posting

                    if (targetPostingsLowerSet.isNotEmpty() && actualPosting.lowercase().trim() !in targetPostingsLowerSet) {
                        return@mapNotNull null
                    }

                    if (isSelectedCourseFilter) {
                        // O(1) Instant Lookup of officer records in selected courses
                        val officerRecords = progressByOfficerKey[baseLearner.key] ?: emptyList()
                        val completedInSelected = officerRecords.count {
                            it.status.equals("completed", true) || it.progressPct >= 100f
                        }

                        // O(1) Instant Lookup of officer assessments in selected courses
                        val officerPno = baseLearner.pno.trim()
                        val officerUserIdNorm = baseLearner.userId.trim().lowercase()
                        val officerPhone = baseLearner.phone.trim()
                        val phone10 = if (officerPhone.length >= 10) officerPhone.takeLast(10) else officerPhone

                        val matchedSelectedAssessments = LinkedHashSet<UserAssessmentRecord>()
                        val offPnoDigits = officerPno.filter { it.isDigit() }
                        val offPno9 = if (offPnoDigits.isNotEmpty() && offPnoDigits.length <= 9) offPnoDigits.padStart(9, '0') else offPnoDigits
                        if (offPno9.isNotEmpty()) {
                            assessmentsByPno[offPno9]?.let { matchedSelectedAssessments.addAll(it) }
                        }
                        if (officerUserIdNorm.isNotEmpty()) {
                            assessmentsByUserId[officerUserIdNorm]?.let { matchedSelectedAssessments.addAll(it) }
                        }
                        if (phone10.isNotEmpty()) {
                            assessmentsByPhone[phone10]?.let { matchedSelectedAssessments.addAll(it) }
                        }
                        if (offPno9.isEmpty() && officerUserIdNorm.isEmpty() && phone10.isEmpty() && baseLearner.name.isNotBlank()) {
                            assessmentsByName[baseLearner.name.trim().lowercase()]?.let { matchedSelectedAssessments.addAll(it) }
                        }

                        var passedCount = 0
                        var failedCount = 0
                        var totalScore = 0.0
                        val distinctAssessments = matchedSelectedAssessments.distinctBy {
                            "${it.courseName.lowercase().trim()}:::${it.assessmentName.lowercase().trim()}"
                        }
                        for (a in distinctAssessments) {
                            val p = a.pass.trim().lowercase()
                            if (p in listOf("yes", "pass", "passed", "true", "1", "y")) passedCount++
                            else if (p in listOf("no", "fail", "failed", "false", "0", "n")) failedCount++
                            totalScore += a.latestPercentage
                        }
                        val totalAssessed = passedCount + failedCount
                        val passRate = if (totalAssessed > 0) ((passedCount.toFloat() / totalAssessed) * 100).toInt() else 0
                        val avgScore = if (distinctAssessments.isNotEmpty()) (totalScore / distinctAssessments.size).toFloat() else 0f
                        val perfScore = (completedInSelected * 10f) + (passedCount * 15f) - (failedCount * 5f) + (avgScore * 0.2f)

                        baseLearner.copy(
                            posting = actualPosting,
                            completedCount = completedInSelected,
                            passedCount = passedCount,
                            failedCount = failedCount,
                            passRate = passRate,
                            avgScore = if (avgScore.isNaN()) 0f else avgScore,
                            performanceScore = perfScore
                        )
                    } else {
                        // Reflect status tiles filter (e.g. In-Progress, Not Started) with O(1) pre-computed count
                        if (state.activeStatusTiles.isNotEmpty() && !state.activeStatusTiles.contains("Completed")) {
                            val statusMatchingCount = statusCountsByOfficer?.get(uKey) ?: 0
                            baseLearner.copy(
                                posting = actualPosting,
                                completedCount = if (statusMatchingCount > 0) statusMatchingCount else baseLearner.completedCount
                            )
                        } else {
                            baseLearner.copy(posting = actualPosting)
                        }
                    }
                }

                // Re-rank officers based on performance in selected course(s) / filtered scope
                val distinctMappedLearners = mappedLearners.distinctBy { getCanonicalLearnerKey(it) }
                if (isSelectedCourseFilter) {
                    distinctMappedLearners.sortedWith(
                        compareByDescending<LearnerStat> { it.completedCount }
                            .thenByDescending { it.passedCount }
                            .thenByDescending { it.avgScore }
                            .thenByDescending { it.passRate }
                            .thenByDescending { it.performanceScore }
                            .thenBy { it.name }
                    )
                } else {
                    distinctMappedLearners.sortedWith(
                        compareByDescending<LearnerStat> { it.completedCount }
                            .thenByDescending { it.passedCount }
                            .thenByDescending { it.avgScore }
                            .thenByDescending { it.passRate }
                            .thenByDescending { it.performanceScore }
                            .thenBy { it.name }
                    )
                }
            } else {
                state.allTopLearners
            }

            _uiState.update {
                it.copy(
                    kpiMetrics = metrics,
                    filteredStandardRecords = sortedStandard,
                    matrixRows = matrix,
                    topLearners = activeTopLearners,
                    selectedCoursesCompletedOfficersCount = completedOfficersCount,
                    selectedPostingsOfficersCount = postingsOfficersCount
                )
            }
        }
    }

    private fun calculateFilteredAndMatrix(
        progress: List<TrainingRecord>,
        masters: List<MasterOfficer>,
        selectedCourses: Set<String>,
        selectedPostings: Set<String>,
        activeStatusTiles: Set<String>,
        searchQuery: String,
        matrixSearchQuery: String,
        sortColumn: SortColumn,
        sortOrder: SortOrder,
        matrixSortColumn: SortColumn,
        matrixSortOrder: SortOrder
    ): Triple<KpiMetrics, List<TrainingRecord>, List<MatrixOfficerRow>> {
        val profileStatusByOfficerKey = HashMap<String, String>()
        for (i in 0 until masters.size) {
            val prof = masters[i].profileStatus
            if (prof.isNotEmpty()) profileStatusByOfficerKey[masters[i].canonicalKey] = prof
        }
        for (i in 0 until progress.size) {
            val prof = progress[i].profileStatus
            if (prof.isNotEmpty() && !profileStatusByOfficerKey.containsKey(progress[i].userKey)) {
                profileStatusByOfficerKey[progress[i].userKey] = prof
            }
        }

        var rows = if (profileStatusByOfficerKey.isNotEmpty()) {
            progress.map { r ->
                if (r.profileStatus.isEmpty() && profileStatusByOfficerKey.containsKey(r.userKey)) {
                    r.copy(profileStatus = profileStatusByOfficerKey[r.userKey] ?: "")
                } else r
            }
        } else progress

        // 1. Course Filter
        if (selectedCourses.isNotEmpty()) {
            val selectedCoursesLower = selectedCourses.map { it.lowercase().trim() }.filter { it.isNotEmpty() }.toSet()
            rows = rows.filter { selectedCoursesLower.contains(it.courseName.lowercase().trim()) }
        }

        // 2. Posting Filter
        if (selectedPostings.isNotEmpty()) {
            val selectedPostingsLower = selectedPostings.map { it.lowercase().trim() }.filter { it.isNotEmpty() }.toSet()
            rows = rows.filter { selectedPostingsLower.contains(it.posting.lowercase().trim()) }
        }

        // 3. Compute Live Metrics
        var compCount = 0
        var inProgCount = 0
        var notStCount = 0
        val totalEnrolled = rows.size

        for (i in 0 until rows.size) {
            val r = rows[i]
            val st = r.status.lowercase().trim()
            val pct = r.progressPct
            if (st == "completed" || pct >= 100f) compCount++
            else if (st == "in-progress" || (pct > 0f && pct < 100f)) inProgCount++
            else notStCount++
        }

        val totalMasterInScope = if (selectedPostings.isNotEmpty()) {
            masters.filter { selectedPostings.contains(it.posting) }.distinctBy { it.canonicalKey }.size
        } else {
            masters.distinctBy { it.canonicalKey }.size
        }.coerceAtLeast(1)

        val notEnrolledCount: Int
        val notEnrolledPct: Int
        if (selectedCourses.isNotEmpty()) {
            var sumMissing = 0
            val courseEnrolledMap = HashMap<String, HashSet<String>>()
            for (i in 0 until rows.size) {
                val r = rows[i]
                courseEnrolledMap.getOrPut(r.courseName) { HashSet() }.add(r.userKey)
            }
            selectedCourses.forEach { cName ->
                val enrolledInC = courseEnrolledMap[cName]?.size ?: 0
                sumMissing += (totalMasterInScope - enrolledInC).coerceAtLeast(0)
            }
            notEnrolledCount = sumMissing
            val totalPossible = totalMasterInScope * selectedCourses.size
            notEnrolledPct = if (totalPossible > 0) ((sumMissing.toFloat() / totalPossible) * 100).toInt() else 0
        } else {
            val allEnrolledKeys = HashSet<String>(progress.size)
            for (i in 0 until progress.size) {
                allEnrolledKeys.add(progress[i].userKey)
            }
            val officersWithZeroCourses = masters
                .distinctBy { it.canonicalKey }
                .filter { if (selectedPostings.isNotEmpty()) selectedPostings.contains(it.posting) else true }
                .count { !allEnrolledKeys.contains(it.canonicalKey) }
            notEnrolledCount = officersWithZeroCourses
            notEnrolledPct = if (totalMasterInScope > 0) ((officersWithZeroCourses.toFloat() / totalMasterInScope) * 100).toInt() else 0
        }

        // Duplicate calculation in Master
        val pnoCounts = HashMap<String, Int>()
        val phoneCounts = HashMap<String, Int>()
        for (i in 0 until masters.size) {
            val m = masters[i]
            if (m.pno.isNotEmpty()) pnoCounts[m.pno] = (pnoCounts[m.pno] ?: 0) + 1
            if (m.phone.isNotEmpty()) phoneCounts[m.phone] = (phoneCounts[m.phone] ?: 0) + 1
        }
        val duplicateOfficers = masters.filter { m ->
            (m.pno.isNotEmpty() && (pnoCounts[m.pno] ?: 0) > 1) ||
            (m.phone.isNotEmpty() && (phoneCounts[m.phone] ?: 0) > 1)
        }
        val duplicateInScope = if (selectedPostings.isNotEmpty()) {
            duplicateOfficers.filter { selectedPostings.contains(it.posting) }.size
        } else {
            duplicateOfficers.size
        }

        // Profile Status computation: Count Verified & Not-Verified
        var verCount = 0
        var notVerCount = 0
        if (masters.isNotEmpty()) {
            val inScopeMasters = if (selectedPostings.isNotEmpty()) {
                masters.filter { selectedPostings.contains(it.posting) }.distinctBy { it.canonicalKey }
            } else {
                masters.distinctBy { it.canonicalKey }
            }
            for (i in 0 until inScopeMasters.size) {
                val prof = (inScopeMasters[i].profileStatus.ifEmpty { profileStatusByOfficerKey[inScopeMasters[i].canonicalKey] ?: "" }).uppercase().trim()
                if (prof == "VERIFIED") verCount++
                else if (prof.contains("NOT-VERIFIED") || prof.contains("NOT_VERIFIED") || prof.contains("NOT VERIFIED") || prof.contains("UNVERIFIED") || prof.contains("UN-VERIFIED") || prof.contains("NON-VERIFIED") || prof == "NO" || prof == "FALSE") notVerCount++
            }
        } else {
            val distinctUsers = rows.distinctBy { it.userKey }
            for (i in 0 until distinctUsers.size) {
                val prof = distinctUsers[i].profileStatus.uppercase().trim()
                if (prof == "VERIFIED") verCount++
                else if (prof.contains("NOT-VERIFIED") || prof.contains("NOT_VERIFIED") || prof.contains("NOT VERIFIED") || prof.contains("UNVERIFIED") || prof.contains("UN-VERIFIED") || prof.contains("NON-VERIFIED") || prof == "NO" || prof == "FALSE") notVerCount++
            }
        }
        val totalProfilesInScope = if (masters.isNotEmpty()) totalMasterInScope else rows.distinctBy { it.userKey }.size.coerceAtLeast(1)
        val verPct = if (totalProfilesInScope > 0) ((verCount.toFloat() / totalProfilesInScope) * 100).toInt() else 0
        val notVerPct = if (totalProfilesInScope > 0) ((notVerCount.toFloat() / totalProfilesInScope) * 100).toInt() else 0

        val metrics = KpiMetrics(
            totalEnrolled = totalEnrolled,
            completed = compCount,
            completedPct = if (totalEnrolled > 0) ((compCount.toFloat() / totalEnrolled) * 100).toInt() else 0,
            inProgress = inProgCount,
            inProgressPct = if (totalEnrolled > 0) ((inProgCount.toFloat() / totalEnrolled) * 100).toInt() else 0,
            notStarted = notStCount,
            notStartedPct = if (totalEnrolled > 0) ((notStCount.toFloat() / totalEnrolled) * 100).toInt() else 0,
            notEnrolled = notEnrolledCount,
            notEnrolledPct = notEnrolledPct,
            duplicates = duplicateInScope,
            duplicatesPct = if (masters.isNotEmpty()) ((duplicateInScope.toFloat() / masters.size) * 100).toInt() else 0,
            totalMasterOfficers = totalMasterInScope,
            verified = verCount,
            verifiedPct = verPct,
            notVerified = notVerCount,
            notVerifiedPct = notVerPct
        )

        // 4. Multi-Tile Status Filtering
        var finalRows = rows
        if (activeStatusTiles.isNotEmpty()) {
            val active = activeStatusTiles
            val hasProfileFilter = active.contains("Verified") || active.contains("Not-Verified")
            val hasStatusFilter = active.any { it != "Verified" && it != "Not-Verified" }
            val synthesized = ArrayList<TrainingRecord>()

            fun matchesProfileFilter(profRaw: String): Boolean {
                if (!hasProfileFilter) return true
                val p = profRaw.uppercase().trim()
                val isVer = p == "VERIFIED"
                val isNotVer = p.contains("NOT-VERIFIED") || p.contains("NOT_VERIFIED") || p.contains("NOT VERIFIED") || p.contains("UNVERIFIED") || p.contains("UN-VERIFIED") || p.contains("NON-VERIFIED") || p == "NO" || p == "FALSE"
                return (active.contains("Verified") && isVer) || (active.contains("Not-Verified") && isNotVer)
            }

            if (active.contains("Not Enrolled")) {
                val enrolledKeys = HashSet<String>(rows.size)
                for (i in 0 until rows.size) enrolledKeys.add(rows[i].userKey)
                masters.distinctBy { it.canonicalKey }
                    .filter { if (selectedPostings.isNotEmpty()) selectedPostings.contains(it.posting) else true }
                    .filter { !enrolledKeys.contains(it.canonicalKey) }
                    .forEach { m ->
                        val mProf = m.profileStatus.ifEmpty { profileStatusByOfficerKey[m.canonicalKey] ?: "" }
                        synthesized.add(
                            TrainingRecord(
                                id = "SYN_NOT_ENR_${m.id}",
                                userKey = m.canonicalKey,
                                fullName = m.name,
                                designation = m.designation,
                                posting = m.posting,
                                pno = m.pno,
                                phone = m.phone,
                                email = m.email,
                                courseName = if (selectedCourses.isNotEmpty()) selectedCourses.joinToString(", ") else "Not Enrolled (0 Course)",
                                progressPct = 0f,
                                status = "Not Enrolled",
                                profileStatus = mProf
                            )
                        )
                    }
            }

            if (active.contains("Duplicate")) {
                duplicateOfficers
                    .filter { if (selectedPostings.isNotEmpty()) selectedPostings.contains(it.posting) else true }
                    .forEach { m ->
                        val mProf = m.profileStatus.ifEmpty { profileStatusByOfficerKey[m.canonicalKey] ?: "" }
                        synthesized.add(
                            TrainingRecord(
                                id = "SYN_DUP_${m.id}",
                                userKey = m.canonicalKey,
                                fullName = m.name,
                                designation = m.designation,
                                posting = m.posting,
                                pno = m.pno,
                                phone = m.phone,
                                email = m.email,
                                courseName = "Master Duplicate Entry",
                                progressPct = 0f,
                                status = "Duplicate User",
                                duplicateReason = "Duplicate PNO/Phone registered in master",
                                profileStatus = mProf
                            )
                        )
                    }
            }

            val standardFiltered = rows.filter { r ->
                val st = r.status.lowercase().trim()
                val pct = r.progressPct
                val matchesStatus = if (!hasStatusFilter) true
                else if (active.contains("Total Enrolled")) true
                else if (active.contains("Completed") && (st == "completed" || pct >= 100f)) true
                else if (active.contains("In-Progress") && (st == "in-progress" || (pct > 0f && pct < 100f))) true
                else if (active.contains("Not Started") && (st == "not started" || pct == 0f)) true
                else false

                matchesStatus && matchesProfileFilter(r.profileStatus)
            }

            val filteredSynthesized = synthesized.filter { matchesProfileFilter(it.profileStatus) }

            finalRows = standardFiltered + filteredSynthesized
        }

        // 5. Universal Search
        if (searchQuery.isNotBlank()) {
            val q = searchQuery.lowercase().trim()
            finalRows = finalRows.filter { r ->
                r.fullName.contains(q, ignoreCase = true) ||
                r.designation.contains(q, ignoreCase = true) ||
                r.posting.contains(q, ignoreCase = true) ||
                r.pno.contains(q) ||
                r.phone.contains(q) ||
                r.courseName.contains(q, ignoreCase = true)
            }
        }

        // 6. Sort Standard Records
        val sortedStandard = sortStandardRecords(finalRows, sortColumn, sortOrder)

        // 7. Compute Matrix Rows
        val matrix = computeMatrixData(
            progressRecords = progress,
            masterOfficers = masters,
            selectedCourses = selectedCourses,
            selectedPostings = selectedPostings,
            activeStatusTiles = activeStatusTiles,
            duplicateOfficers = duplicateOfficers,
            matrixSearchQuery = matrixSearchQuery,
            matrixSortColumn = matrixSortColumn,
            matrixSortOrder = matrixSortOrder
        )

        return Triple(metrics, sortedStandard, matrix)
    }

    private fun sortStandardRecords(
        rows: List<TrainingRecord>,
        col: SortColumn,
        order: SortOrder
    ): List<TrainingRecord> {
        val comparator = when (col) {
            SortColumn.NAME -> compareBy(String.CASE_INSENSITIVE_ORDER, TrainingRecord::fullName)
            SortColumn.DESIGNATION -> compareBy(String.CASE_INSENSITIVE_ORDER, TrainingRecord::designation)
            SortColumn.POSTING -> compareBy(String.CASE_INSENSITIVE_ORDER, TrainingRecord::posting)
            SortColumn.COURSE -> compareBy(String.CASE_INSENSITIVE_ORDER, TrainingRecord::courseName)
            SortColumn.PROGRESS -> compareBy(TrainingRecord::progressPct)
            SortColumn.STATUS -> compareBy(String.CASE_INSENSITIVE_ORDER, TrainingRecord::status)
            SortColumn.SCORE -> compareBy(TrainingRecord::progressPct)
        }
        return if (order == SortOrder.ASC) rows.sortedWith(comparator) else rows.sortedWith(comparator.reversed())
    }

    private fun computeMatrixData(
        progressRecords: List<TrainingRecord>,
        masterOfficers: List<MasterOfficer>,
        selectedCourses: Set<String>,
        selectedPostings: Set<String>,
        activeStatusTiles: Set<String> = emptySet(),
        duplicateOfficers: List<MasterOfficer> = emptyList(),
        matrixSearchQuery: String,
        matrixSortColumn: SortColumn,
        matrixSortOrder: SortOrder
    ): List<MatrixOfficerRow> {
        if (selectedCourses.isEmpty()) return emptyList()

        val coursesList = selectedCourses.toList()
        val targetCourseLowerSet = coursesList.map { it.lowercase().trim() }.toSet()

        val masterOfficersInScope = masterOfficers
            .distinctBy { it.canonicalKey }
            .filter { if (selectedPostings.isNotEmpty()) selectedPostings.contains(it.posting) else true }

        // Cache single shared unenrolled state per course to save millions of allocations
        val notEnrolledCache = HashMap<String, CourseProgressState>(coursesList.size)
        for (cName in coursesList) {
            notEnrolledCache[cName] = CourseProgressState(
                courseName = cName,
                completed = false,
                progressPct = 0f,
                status = "Not Enrolled"
            )
        }

        // Flat map for user records restricted only to selected courses, with multi-level indices for non-PNO officers
        val recordsByUserCourse = HashMap<String, TrainingRecord>(progressRecords.size.coerceAtMost(32768))
        val recordsByUserIdCourse = HashMap<String, TrainingRecord>()
        val recordsByEmailCourse = HashMap<String, TrainingRecord>()
        val recordsByPhoneCourse = HashMap<String, TrainingRecord>()
        val recordsByNameCourse = HashMap<String, TrainingRecord>()

        for (i in 0 until progressRecords.size) {
            val r = progressRecords[i]
            val cLower = r.courseName.lowercase().trim()
            if (targetCourseLowerSet.contains(cLower)) {
                recordsByUserCourse["${r.userKey}:::$cLower"] = r

                val uId = r.userId.trim().lowercase()
                if (uId.isNotEmpty()) recordsByUserIdCourse["$uId:::$cLower"] = r

                val em = r.email.trim().lowercase()
                if (em.isNotEmpty()) recordsByEmailCourse["$em:::$cLower"] = r

                val ph = r.phone.trim()
                if (ph.isNotEmpty()) {
                    val p10 = if (ph.length >= 10) ph.takeLast(10) else ph
                    recordsByPhoneCourse["$p10:::$cLower"] = r
                }

                val nm = r.fullName.trim().lowercase().filterNot { it.isWhitespace() }
                if (nm.isNotEmpty()) recordsByNameCourse["$nm:::$cLower"] = r
            }
        }

        val rows = ArrayList<MatrixOfficerRow>(masterOfficersInScope.size)
        for (i in 0 until masterOfficersInScope.size) {
            val officer = masterOfficersInScope[i]
            val courseMap = HashMap<String, CourseProgressState>(coursesList.size)
            var completedCount = 0

            val offUserId = officer.id.trim().lowercase()
            val offEmail = officer.email.trim().lowercase()
            val offPhone = officer.phone.trim()
            val offP10 = if (offPhone.length >= 10) offPhone.takeLast(10) else offPhone
            val offNameNorm = officer.name.trim().lowercase().filterNot { it.isWhitespace() }

            for (j in 0 until coursesList.size) {
                val cName = coursesList[j]
                val cLower = cName.lowercase().trim()

                // Multi-level lookup: Primary key -> User ID -> Email -> Phone -> Name
                val rec = recordsByUserCourse["${officer.canonicalKey}:::$cLower"]
                    ?: (if (offUserId.isNotEmpty()) recordsByUserIdCourse["$offUserId:::$cLower"] else null)
                    ?: (if (offEmail.isNotEmpty()) recordsByEmailCourse["$offEmail:::$cLower"] else null)
                    ?: (if (offP10.isNotEmpty()) recordsByPhoneCourse["$offP10:::$cLower"] else null)
                    ?: (if (offNameNorm.isNotEmpty()) recordsByNameCourse["$offNameNorm:::$cLower"] else null)

                if (rec != null) {
                    val isComp = rec.status.equals("completed", true) || rec.progressPct >= 100f
                    if (isComp) completedCount++
                    courseMap[cName] = CourseProgressState(
                        courseName = cName,
                        completed = isComp,
                        progressPct = rec.progressPct,
                        status = rec.status,
                        completedOn = rec.completedOn
                    )
                } else {
                    courseMap[cName] = notEnrolledCache[cName] ?: CourseProgressState(
                        courseName = cName,
                        completed = false,
                        progressPct = 0f,
                        status = "Not Enrolled"
                    )
                }
            }

            rows.add(
                MatrixOfficerRow(
                    key = officer.canonicalKey,
                    name = officer.name,
                    designation = officer.designation,
                    pno = officer.pno,
                    posting = officer.posting,
                    email = officer.email,
                    phone = officer.phone,
                    courseMap = courseMap,
                    completedCount = completedCount,
                    totalCourses = coursesList.size,
                    scoreRatio = if (coursesList.isNotEmpty()) completedCount.toFloat() / coursesList.size else 0f,
                    profileStatus = officer.profileStatus.ifEmpty { recordsByUserCourse.values.find { it.userKey == officer.canonicalKey }?.profileStatus ?: "" }
                )
            )
        }

        var filtered: List<MatrixOfficerRow> = rows

        // Multi-Tile Status Filtering on Completion Matrix
        if (activeStatusTiles.isNotEmpty()) {
            val duplicateKeys = if (activeStatusTiles.contains("Duplicate")) {
                duplicateOfficers.map { it.canonicalKey }.toSet()
            } else emptySet()

            val hasProfileFilter = activeStatusTiles.contains("Verified") || activeStatusTiles.contains("Not-Verified")
            val hasStatusFilter = activeStatusTiles.any { it != "Verified" && it != "Not-Verified" }

            filtered = filtered.filter { officer ->
                val matchesStatus = if (!hasStatusFilter) true
                else {
                    var matches = false
                    if (activeStatusTiles.contains("Total Enrolled") && officer.courseMap.values.any { it.status != "Not Enrolled" }) {
                        matches = true
                    }
                    if (activeStatusTiles.contains("Completed") && officer.courseMap.values.any { it.completed || it.status.equals("completed", true) || it.progressPct >= 100f }) {
                        matches = true
                    }
                    if (activeStatusTiles.contains("In-Progress") && officer.courseMap.values.any { it.status.equals("in-progress", true) || (it.progressPct > 0f && it.progressPct < 100f) }) {
                        matches = true
                    }
                    if (activeStatusTiles.contains("Not Started") && officer.courseMap.values.any { it.status.equals("not started", true) || (it.status != "Not Enrolled" && it.progressPct == 0f) }) {
                        matches = true
                    }
                    if (activeStatusTiles.contains("Not Enrolled") && officer.courseMap.values.all { it.status == "Not Enrolled" }) {
                        matches = true
                    }
                    if (activeStatusTiles.contains("Duplicate") && duplicateKeys.contains(officer.key)) {
                        matches = true
                    }
                    matches
                }

                val matchesProfile = if (!hasProfileFilter) true
                else {
                    val p = officer.profileStatus.uppercase().trim()
                    val isVer = p == "VERIFIED"
                    val isNotVer = p.contains("NOT-VERIFIED") || p.contains("NOT_VERIFIED") || p.contains("NOT VERIFIED") || p.contains("UNVERIFIED") || p.contains("UN-VERIFIED") || p.contains("NON-VERIFIED") || p == "NO" || p == "FALSE"
                    (activeStatusTiles.contains("Verified") && isVer) || (activeStatusTiles.contains("Not-Verified") && isNotVer)
                }

                matchesStatus && matchesProfile
            }
        }
        if (matrixSearchQuery.isNotBlank()) {
            val q = matrixSearchQuery.lowercase().trim()
            filtered = filtered.filter {
                it.name.contains(q, ignoreCase = true) ||
                it.designation.contains(q, ignoreCase = true) ||
                it.pno.contains(q) ||
                it.posting.contains(q, ignoreCase = true)
            }
        }

        val comparator = when (matrixSortColumn) {
            SortColumn.NAME -> compareBy(String.CASE_INSENSITIVE_ORDER, MatrixOfficerRow::name)
            SortColumn.DESIGNATION -> compareBy(String.CASE_INSENSITIVE_ORDER, MatrixOfficerRow::designation)
            SortColumn.POSTING -> compareBy(String.CASE_INSENSITIVE_ORDER, MatrixOfficerRow::posting)
            SortColumn.SCORE -> compareBy(MatrixOfficerRow::completedCount).thenBy(MatrixOfficerRow::scoreRatio)
            else -> compareBy(MatrixOfficerRow::completedCount)
        }

        return if (matrixSortOrder == SortOrder.ASC) filtered.sortedWith(comparator) else filtered.sortedWith(comparator.reversed())
    }

    fun generateCustomCsvExport(selectedColumns: Set<String>, records: List<TrainingRecord>): String {
        val sb = StringBuilder()
        // Add UTF-8 BOM so Microsoft Excel opens it correctly with proper formatting
        sb.append("\uFEFF")

        val headers = mutableListOf<String>()
        if (selectedColumns.contains("name")) headers.add("Officer Full Name")
        if (selectedColumns.contains("desig")) headers.add("Designation")
        if (selectedColumns.contains("posting")) headers.add("Place of Posting")
        if (selectedColumns.contains("pno")) headers.add("PNO / Employee ID")
        if (selectedColumns.contains("phone")) headers.add("Mobile Number")
        if (selectedColumns.contains("email")) headers.add("Email Address")
        if (selectedColumns.contains("course")) headers.add("Course Name")
        if (selectedColumns.contains("progress")) headers.add("Progress %")
        if (selectedColumns.contains("status")) headers.add("Training Status")
        if (selectedColumns.contains("comp_date")) headers.add("Completed On")
        if (selectedColumns.contains("enr_date")) headers.add("Enrolled On")
        if (selectedColumns.contains("batch")) headers.add("Batch Name")
        if (selectedColumns.contains("cert_gen")) headers.add("Certificate Issued")
        if (selectedColumns.contains("cert_id")) headers.add("Certificate ID")

        sb.append(headers.joinToString(",") { "\"${escapeCsv(it)}\"" })
        sb.append("\n")

        records.forEach { r ->
            val rowValues = mutableListOf<String>()
            if (selectedColumns.contains("name")) rowValues.add("\"${escapeCsv(r.fullName)}\"")
            if (selectedColumns.contains("desig")) rowValues.add("\"${escapeCsv(r.designation)}\"")
            if (selectedColumns.contains("posting")) rowValues.add("\"${escapeCsv(r.posting)}\"")
            if (selectedColumns.contains("pno")) rowValues.add("\"${escapeCsv(r.pno)}\"")
            if (selectedColumns.contains("phone")) rowValues.add("\"${escapeCsv(r.phone)}\"")
            if (selectedColumns.contains("email")) rowValues.add("\"${escapeCsv(r.email)}\"")
            if (selectedColumns.contains("course")) rowValues.add("\"${escapeCsv(r.courseName)}\"")
            if (selectedColumns.contains("progress")) rowValues.add("${r.progressPct.toInt()}%")
            if (selectedColumns.contains("status")) rowValues.add("\"${escapeCsv(r.status)}\"")
            if (selectedColumns.contains("comp_date")) rowValues.add("\"${escapeCsv(r.completedOn)}\"")
            if (selectedColumns.contains("enr_date")) rowValues.add("\"${escapeCsv(r.enrolledOn)}\"")
            if (selectedColumns.contains("batch")) rowValues.add("\"${escapeCsv(r.batchName)}\"")
            if (selectedColumns.contains("cert_gen")) rowValues.add("\"${escapeCsv(r.certificateGenerated)}\"")
            if (selectedColumns.contains("cert_id")) rowValues.add("\"${escapeCsv(r.certificateId)}\"")

            sb.append(rowValues.joinToString(","))
            sb.append("\n")
        }

        return sb.toString()
    }

    private fun escapeCsv(value: String): String {
        return value.replace("\"", "\"\"")
    }
}

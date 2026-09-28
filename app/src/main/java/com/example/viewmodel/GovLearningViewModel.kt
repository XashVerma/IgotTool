package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CloudSyncService
import com.example.data.CsvParser
import com.example.data.DataPersistenceManager
import com.example.data.IngestResult
import com.example.data.SampleData
import com.example.model.*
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
    val isFullScreenMode: Boolean = false,
    val isDarkMode: Boolean = false,
    val isSlicersSheetOpen: Boolean = false,
    val isCloudSyncOpen: Boolean = false,
    val isOfficerModalOpen: Boolean = false,
    val isImportDialogOpen: Boolean = false,
    val isExportDialogOpen: Boolean = false,
    val isCreditsDialogOpen: Boolean = false
)

class GovLearningViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    init {
        restoreOrLoadInitialData()
    }

    private fun restoreOrLoadInitialData() {
        viewModelScope.launch {
            val cached = DataPersistenceManager.loadDataset(getApplication())
            if (cached != null && (cached.first.isNotEmpty() || cached.second.isNotEmpty())) {
                val timestamp = cached.third.ifEmpty { DataPersistenceManager.generateCurrentTimestamp() }
                recomputeCompleteDataset(
                    newProgress = cached.first,
                    newMasters = cached.second,
                    statusMsg = "Restored saved data from local memory (${cached.first.size} records • as of $timestamp)",
                    timestamp = timestamp
                )
            } else {
                loadSampleData()
            }
        }
    }

    fun loadSampleData() {
        val sampleMasters = SampleData.getSampleMasterOfficers()
        val sampleProgress = SampleData.getSampleTrainingRecords(sampleMasters)
        val timestamp = DataPersistenceManager.generateCurrentTimestamp()
        recomputeCompleteDataset(
            newProgress = sampleProgress,
            newMasters = sampleMasters,
            statusMsg = "Loaded demo dataset (${sampleProgress.size} records • Date: $timestamp)",
            timestamp = timestamp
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
                            is IngestResult.Error -> {
                                errors.add("$fileName: ${result.message}")
                            }
                        }
                    } catch (e: Exception) {
                        errors.add("$fileName: ${e.localizedMessage}")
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
            val timestamp = DataPersistenceManager.generateCurrentTimestamp()

            val msg = buildString {
                if (progressCount > 0 && masterCount > 0) {
                    append("Imported BOTH files: $progressCount records & $masterCount officers • Data Date: $timestamp")
                } else if (progressCount > 0) {
                    append("Imported $progressCount records (auto-indexed) • Data Date: $timestamp")
                } else if (masterCount > 0) {
                    append("Imported $masterCount officers • Data Date: $timestamp")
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
                timestamp = timestamp
            )
        }
    }

    fun syncFromCloud(progressUrl: String, masterUrl: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, loadingMessage = "Connecting to Google Drive / Sheets...", isCloudSyncOpen = false) }
            val errors = mutableListOf<String>()
            var fetchedProgress: List<TrainingRecord>? = null
            var fetchedMasters: List<MasterOfficer>? = null

            // Persist URLs for next time
            DataPersistenceManager.saveUrls(getApplication(), progressUrl, masterUrl)

            withContext(Dispatchers.IO) {
                // Sequential streaming download and parse to minimize memory usage
                if (progressUrl.isNotBlank()) {
                    _uiState.update { it.copy(loadingMessage = "Downloading Course Progress data from Cloud...") }
                    val pFileRes = CloudSyncService.downloadToFile(getApplication(), progressUrl)
                    if (pFileRes.isSuccess) {
                        val pFile = pFileRes.getOrThrow()
                        try {
                            _uiState.update { it.copy(loadingMessage = "Processing Course Progress records...") }
                            when (val ingest = CsvParser.parseFile(pFile)) {
                                is IngestResult.ProgressData -> fetchedProgress = ingest.records
                                is IngestResult.MasterData -> fetchedMasters = ingest.officers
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
                    val mFileRes = CloudSyncService.downloadToFile(getApplication(), masterUrl)
                    if (mFileRes.isSuccess) {
                        val mFile = mFileRes.getOrThrow()
                        try {
                            _uiState.update { it.copy(loadingMessage = "Processing Master Officers directory...") }
                            when (val ingest = CsvParser.parseFile(mFile)) {
                                is IngestResult.MasterData -> fetchedMasters = ingest.officers
                                is IngestResult.ProgressData -> if (fetchedProgress == null) fetchedProgress = ingest.records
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

            val successCount = (if (fetchedProgress != null) 1 else 0) + (if (fetchedMasters != null) 1 else 0)
            val timestamp = DataPersistenceManager.generateCurrentTimestamp()

            val statusMsg = if (successCount > 0) {
                val pCount = finalProgress.size
                val mCount = finalMasters.size
                "Cloud Sync Complete: $pCount records & $mCount officers synced! Data Date: $timestamp" + (if (errors.isNotEmpty()) " (${errors.joinToString("; ")})" else "")
            } else {
                "Cloud Sync Failed: ${errors.joinToString("; ")}. Check Google link sharing is 'Anyone with the link can view'."
            }

            recomputeCompleteDataset(
                newProgress = finalProgress,
                newMasters = finalMasters,
                statusMsg = statusMsg,
                timestamp = if (successCount > 0) timestamp else _uiState.value.dataTimestamp
            )
        }
    }

    private fun recomputeCompleteDataset(
        newProgress: List<TrainingRecord>,
        newMasters: List<MasterOfficer>,
        statusMsg: String?,
        timestamp: String = ""
    ) {
        viewModelScope.launch(Dispatchers.Default) {
            val progress = newProgress
            val masters = newMasters

            // Save dataset in local background cache
            val actualTimestamp = timestamp.ifEmpty { DataPersistenceManager.generateCurrentTimestamp() }
            DataPersistenceManager.saveDataset(getApplication(), progress, masters, actualTimestamp)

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
                userMetaMap[uKey] = Pair(r.fullName, r.designation)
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

            val courseStatsList = allCourses.map { (courseName, total) ->
                val comp = courseCompMap[courseName] ?: 0
                val inProg = courseInProgMap[courseName] ?: 0
                val notSt = courseNotStMap[courseName] ?: 0
                val pct = if (total > 0) ((comp.toFloat() / total) * 100).toInt() else 0
                CourseStat(courseName, total, comp, inProg, notSt, pct)
            }

            val topLearnersList = userCompletedMap.entries
                .map { (key, count) ->
                    val meta = userMetaMap[key] ?: Pair("Officer", "—")
                    LearnerStat(key, meta.first, meta.second, count)
                }
                .sortedByDescending { it.completedCount }
                .take(15)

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
                    kpiMetrics = metrics,
                    filteredStandardRecords = sortedStandard,
                    matrixRows = matrix,
                    isLoading = false,
                    isImportDialogOpen = false,
                    statusMessage = statusMsg,
                    dataTimestamp = actualTimestamp,
                    standardPage = 1,
                    matrixPage = 1,
                    visibleItemLimit = 40
                )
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
                    filteredStandardRecords = emptyList(),
                    matrixRows = emptyList(),
                    standardPage = 1,
                    matrixPage = 1,
                    dataTimestamp = "",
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

    fun exportMatrixToXlsx(context: android.content.Context): String {
        val courses = if (_uiState.value.selectedCourses.isNotEmpty()) {
            _uiState.value.selectedCourses.toList()
        } else {
            _uiState.value.allCourseNames.map { it.first }
        }
        return com.example.util.ExcelExporter.exportMatrixToXlsx(
            context = context,
            fileName = "IgotTool_Compliance_Matrix.xlsx",
            rows = _uiState.value.matrixRows,
            courses = courses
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
        val allUserRecords = state.progressRecords.filter { it.userKey == userKey }
        val master = state.masterOfficers.find { it.canonicalKey == userKey }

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

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun getStoredCloudUrls(): Pair<String, String> {
        return DataPersistenceManager.getUrls(getApplication())
    }

    private fun recomputeFilteredData() {
        viewModelScope.launch(Dispatchers.Default) {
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

            _uiState.update {
                it.copy(
                    kpiMetrics = metrics,
                    filteredStandardRecords = sortedStandard,
                    matrixRows = matrix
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
        var rows = progress

        // 1. Course Filter
        if (selectedCourses.isNotEmpty()) {
            rows = rows.filter { selectedCourses.contains(it.courseName) }
        }

        // 2. Posting Filter
        if (selectedPostings.isNotEmpty()) {
            rows = rows.filter { selectedPostings.contains(it.posting) }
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
            totalMasterOfficers = totalMasterInScope
        )

        // 4. Multi-Tile Status Filtering
        var finalRows = rows
        if (activeStatusTiles.isNotEmpty()) {
            val active = activeStatusTiles
            val synthesized = ArrayList<TrainingRecord>()

            if (active.contains("Not Enrolled")) {
                val enrolledKeys = HashSet<String>(rows.size)
                for (i in 0 until rows.size) enrolledKeys.add(rows[i].userKey)
                masters.distinctBy { it.canonicalKey }
                    .filter { if (selectedPostings.isNotEmpty()) selectedPostings.contains(it.posting) else true }
                    .filter { !enrolledKeys.contains(it.canonicalKey) }
                    .forEach { m ->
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
                                status = "Not Enrolled"
                            )
                        )
                    }
            }

            if (active.contains("Duplicate")) {
                duplicateOfficers
                    .filter { if (selectedPostings.isNotEmpty()) selectedPostings.contains(it.posting) else true }
                    .forEach { m ->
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
                                duplicateReason = "Duplicate PNO/Phone registered in master"
                            )
                        )
                    }
            }

            val standardFiltered = rows.filter { r ->
                val st = r.status.lowercase().trim()
                val pct = r.progressPct
                if (active.contains("Total Enrolled")) true
                else if (active.contains("Completed") && (st == "completed" || pct >= 100f)) true
                else if (active.contains("In-Progress") && (st == "in-progress" || (pct > 0f && pct < 100f))) true
                else if (active.contains("Not Started") && (st == "not started" || pct == 0f)) true
                else false
            }

            finalRows = standardFiltered + synthesized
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
        matrixSearchQuery: String,
        matrixSortColumn: SortColumn,
        matrixSortOrder: SortOrder
    ): List<MatrixOfficerRow> {
        if (selectedCourses.isEmpty()) return emptyList()

        val coursesList = selectedCourses.toList()
        val masterOfficersInScope = masterOfficers
            .distinctBy { it.canonicalKey }
            .filter { if (selectedPostings.isNotEmpty()) selectedPostings.contains(it.posting) else true }

        val recordsByUser = HashMap<String, HashMap<String, TrainingRecord>>()
        for (i in 0 until progressRecords.size) {
            val r = progressRecords[i]
            val userMap = recordsByUser.getOrPut(r.userKey) { HashMap() }
            userMap[r.courseName.lowercase().trim()] = r
        }

        val rows = ArrayList<MatrixOfficerRow>(masterOfficersInScope.size)
        for (i in 0 until masterOfficersInScope.size) {
            val officer = masterOfficersInScope[i]
            val userCourseMap = recordsByUser[officer.canonicalKey]
            val courseMap = HashMap<String, CourseProgressState>(coursesList.size)
            var completedCount = 0

            for (j in 0 until coursesList.size) {
                val cName = coursesList[j]
                val rec = userCourseMap?.get(cName.lowercase().trim())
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
                    courseMap[cName] = CourseProgressState(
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
                    courseMap = courseMap,
                    completedCount = completedCount,
                    totalCourses = coursesList.size,
                    scoreRatio = if (coursesList.isNotEmpty()) completedCount.toFloat() / coursesList.size else 0f
                )
            )
        }

        var filtered: List<MatrixOfficerRow> = rows
        if (matrixSearchQuery.isNotBlank()) {
            val q = matrixSearchQuery.lowercase().trim()
            filtered = rows.filter {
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

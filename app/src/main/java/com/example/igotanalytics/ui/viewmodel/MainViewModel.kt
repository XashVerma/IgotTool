package com.example.igotanalytics.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.igotanalytics.data.model.DashboardMetrics
import com.example.igotanalytics.data.model.Officer
import com.example.igotanalytics.data.repository.OfficerRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = OfficerRepository()

    private val _allOfficers = MutableStateFlow<List<Officer>>(emptyList())
    val allOfficers: StateFlow<List<Officer>> = _allOfficers.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedTag = MutableStateFlow<String?>(null)
    val selectedTag: StateFlow<String?> = _selectedTag.asStateFlow()

    private val _selectedGroup = MutableStateFlow<String?>(null)
    val selectedGroup: StateFlow<String?> = _selectedGroup.asStateFlow()

    // "ALL", "VERIFIED", "NOT-VERIFIED", "DUPLICATE"
    private val _selectedStatus = MutableStateFlow("ALL")
    val selectedStatus: StateFlow<String> = _selectedStatus.asStateFlow()

    private val _selectedOfficer = MutableStateFlow<Officer?>(null)
    val selectedOfficer: StateFlow<Officer?> = _selectedOfficer.asStateFlow()

    private val _isExportDialogOpen = MutableStateFlow(false)
    val isExportDialogOpen: StateFlow<Boolean> = _isExportDialogOpen.asStateFlow()

    private val _availableTags = MutableStateFlow<List<String>>(emptyList())
    val availableTags: StateFlow<List<String>> = _availableTags.asStateFlow()

    private val _availableGroups = MutableStateFlow<List<String>>(emptyList())
    val availableGroups: StateFlow<List<String>> = _availableGroups.asStateFlow()

    init {
        loadData()
    }

    fun loadData() {
        viewModelScope.launch {
            _isLoading.value = true
            val list = repository.loadOfficers(getApplication())
            _allOfficers.value = list
            _availableTags.value = list.map { it.tag.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
            _availableGroups.value = list.map { it.group.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
            _isLoading.value = false
        }
    }

    val duplicatePnos: StateFlow<Set<String>> = _allOfficers.map { officers ->
        repository.getDuplicatePnos(officers)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    val metrics: StateFlow<DashboardMetrics> = _allOfficers.map { officers ->
        repository.computeMetrics(officers)
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        DashboardMetrics(0, 0, 0, 0, 0, 0, 0.0, 0)
    )

    @Suppress("UNCHECKED_CAST")
    val filteredOfficers: StateFlow<List<Officer>> = combine(
        listOf(
            _allOfficers,
            _searchQuery,
            _selectedTag,
            _selectedGroup,
            _selectedStatus,
            duplicatePnos
        )
    ) { args ->
        val officers = args[0] as List<Officer>
        val query = args[1] as String
        val tag = args[2] as? String
        val group = args[3] as? String
        val status = args[4] as String
        val dups = args[5] as Set<String>

        officers.filter { officer ->
            val q = query.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                    officer.fullName.lowercase().contains(q) ||
                    officer.employeeId.lowercase().contains(q) ||
                    officer.phoneNumber.contains(q) ||
                    officer.email.lowercase().contains(q)

            val matchesTag = tag == null || officer.tag.equals(tag, ignoreCase = true)
            val matchesGroup = group == null || officer.group.equals(group, ignoreCase = true)

            val matchesStatus = when (status) {
                "VERIFIED" -> officer.profileStatus.equals("VERIFIED", ignoreCase = true)
                "NOT-VERIFIED" -> officer.profileStatus.equals("NOT-VERIFIED", ignoreCase = true)
                "DUPLICATE" -> officer.employeeId.trim() in dups
                else -> true
            }

            matchesQuery && matchesTag && matchesGroup && matchesStatus
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun onSearchQueryChanged(newQuery: String) {
        _searchQuery.value = newQuery
    }

    fun onTagSelected(tag: String?) {
        _selectedTag.value = tag
    }

    fun onGroupSelected(group: String?) {
        _selectedGroup.value = group
    }

    fun onStatusSelected(status: String) {
        _selectedStatus.value = status
    }

    fun onSelectOfficer(officer: Officer?) {
        _selectedOfficer.value = officer
    }

    fun setExportDialogOpen(open: Boolean) {
        _isExportDialogOpen.value = open
    }

    fun getExportCsv(): String {
        return repository.generateCsvExport(filteredOfficers.value)
    }
}

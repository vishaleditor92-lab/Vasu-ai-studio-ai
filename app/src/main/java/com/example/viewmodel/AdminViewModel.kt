package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AdminAccessState
import com.example.data.model.AdminAuditLog
import com.example.data.model.AdminDashboardMetrics
import com.example.data.model.AdminDateFilter
import com.example.data.model.AdminSection
import com.example.data.model.Announcement
import com.example.data.model.AppConfig
import com.example.data.model.DailyAnalytics
import com.example.data.model.DataUiState
import com.example.data.model.ToolType
import com.example.data.model.UserProfile
import com.example.data.model.Video3DJob
import com.example.data.repository.AdminRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class AdminViewModel(
    private val adminRepository: AdminRepository
) : ViewModel() {

    private val _accessState = MutableStateFlow<AdminAccessState>(AdminAccessState.Checking)
    val accessState: StateFlow<AdminAccessState> = _accessState.asStateFlow()

    private val _selectedSection = MutableStateFlow(AdminSection.DASHBOARD)
    val selectedSection: StateFlow<AdminSection> = _selectedSection.asStateFlow()

    private val _selectedDateFilter = MutableStateFlow(AdminDateFilter.LAST_7_DAYS)
    val selectedDateFilter: StateFlow<AdminDateFilter> = _selectedDateFilter.asStateFlow()

    private val _userSearchQuery = MutableStateFlow("")
    val userSearchQuery: StateFlow<String> = _userSearchQuery.asStateFlow()

    private val _appConfig = MutableStateFlow(AppConfig())
    val appConfig: StateFlow<AppConfig> = _appConfig.asStateFlow()

    private val _usersState = MutableStateFlow<DataUiState<List<UserProfile>>>(DataUiState.Loading)
    val usersState: StateFlow<DataUiState<List<UserProfile>>> = _usersState.asStateFlow()

    private val _announcementsState = MutableStateFlow<DataUiState<List<Announcement>>>(DataUiState.Loading)
    val announcementsState: StateFlow<DataUiState<List<Announcement>>> = _announcementsState.asStateFlow()

    private val _analyticsState = MutableStateFlow<DataUiState<List<DailyAnalytics>>>(DataUiState.Loading)
    val analyticsState: StateFlow<DataUiState<List<DailyAnalytics>>> = _analyticsState.asStateFlow()

    private val _video3DJobsState = MutableStateFlow<DataUiState<List<Video3DJob>>>(DataUiState.Loading)
    val video3DJobsState: StateFlow<DataUiState<List<Video3DJob>>> = _video3DJobsState.asStateFlow()

    private val _auditLogsState = MutableStateFlow<DataUiState<List<AdminAuditLog>>>(DataUiState.Loading)
    val auditLogsState: StateFlow<DataUiState<List<AdminAuditLog>>> = _auditLogsState.asStateFlow()

    private val _isMutating = MutableStateFlow(false)
    val isMutating: StateFlow<Boolean> = _isMutating.asStateFlow()

    private val _toastMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastMessages: SharedFlow<String> = _toastMessages.asSharedFlow()

    val filteredUsers: StateFlow<List<UserProfile>> = combine(
        _usersState,
        _userSearchQuery
    ) { state, query ->
        val all = (state as? DataUiState.Success)?.data ?: emptyList()
        val trimmed = query.trim().lowercase(Locale.ROOT)
        if (trimmed.isEmpty()) {
            all
        } else {
            all.filter { user ->
                user.displayName.lowercase(Locale.ROOT).contains(trimmed) ||
                    user.email.orEmpty().lowercase(Locale.ROOT).contains(trimmed) ||
                    user.userId.lowercase(Locale.ROOT).contains(trimmed) ||
                    user.accountStatus.lowercase(Locale.ROOT).contains(trimmed)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val filteredAnalytics: StateFlow<List<DailyAnalytics>> = combine(
        _analyticsState,
        _selectedDateFilter
    ) { state, filter ->
        val all = (state as? DataUiState.Success)?.data ?: emptyList()
        val days = filter.days ?: return@combine all
        val cutoffKey = utcDateKeyDaysAgo(days - 1)
        all.filter { it.dateKey >= cutoffKey }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val dashboardMetrics: StateFlow<AdminDashboardMetrics> = combine(
        _usersState,
        _analyticsState,
        _video3DJobsState,
        _announcementsState,
        _appConfig
    ) { usersRes, analyticsRes, jobsRes, announcementsRes, config ->
        val users = (usersRes as? DataUiState.Success)?.data ?: emptyList()
        val analytics = (analyticsRes as? DataUiState.Success)?.data ?: emptyList()
        val jobs = (jobsRes as? DataUiState.Success)?.data ?: emptyList()
        val announcements = (announcementsRes as? DataUiState.Success)?.data ?: emptyList()

        val sevenDaysAgoSec = (System.currentTimeMillis() / 1000L) - (7L * 24L * 3600L)
        val active7d = users.count { user ->
            val lastSeen = user.lastActiveAt?.seconds ?: user.updatedAt?.seconds ?: 0L
            lastSeen >= sevenDaysAgoSec
        }
        val analyticsGens = analytics.sumOf { it.totalGenerations }
        val profileGens = users.sumOf { it.totalGenerations.toLong() }

        AdminDashboardMetrics(
            totalUsers = users.size,
            activeUsers7d = active7d,
            restrictedUsers = users.count { it.accountStatus == "restricted" },
            totalCreditsRemaining = users.sumOf { it.aiCredits.toLong() },
            totalGenerations = maxOf(analyticsGens, profileGens),
            failedGenerations = analytics.sumOf { it.failedGenerations },
            video3DTotalJobs = jobs.size,
            video3DQueuedJobs = jobs.count { it.status == "queued" },
            video3DCompletedJobs = jobs.count { it.status == "completed" },
            video3DFailedJobs = jobs.count { it.status == "failed" },
            video3DCancelledJobs = jobs.count { it.status == "cancelled" },
            activeAnnouncementsCount = announcements.count { it.active },
            disabledToolsCount = config.disabledTools.size
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AdminDashboardMetrics())

    private var streamJobs: List<Job> = emptyList()

    fun verifyAndStartStreams() {
        viewModelScope.launch {
            _accessState.value = AdminAccessState.Checking
            val result = adminRepository.verifyAdminAccess()
            _accessState.value = result
            if (result is AdminAccessState.Authorized) {
                startAdminStreams()
            } else {
                stopAdminStreams()
            }
        }
    }

    private fun stopAdminStreams() {
        streamJobs.forEach { it.cancel() }
        streamJobs = emptyList()
    }

    private fun startAdminStreams() {
        if (streamJobs.any { it.isActive }) return
        streamJobs = listOf(
            viewModelScope.launch {
                adminRepository.observeAppConfig().collect { _appConfig.value = it }
            },
            viewModelScope.launch {
                adminRepository.observeAllUsers()
                    .catch { e ->
                        handleStreamError(e) { _usersState.value = DataUiState.Error(it) }
                    }
                    .collect { _usersState.value = DataUiState.Success(it) }
            },
            viewModelScope.launch {
                adminRepository.observeAnnouncements(activeOnly = false)
                    .catch { e ->
                        handleStreamError(e) { _announcementsState.value = DataUiState.Error(it) }
                    }
                    .collect { _announcementsState.value = DataUiState.Success(it) }
            },
            viewModelScope.launch {
                adminRepository.observeDailyAnalytics()
                    .catch { e ->
                        handleStreamError(e) { _analyticsState.value = DataUiState.Error(it) }
                    }
                    .collect { _analyticsState.value = DataUiState.Success(it) }
            },
            viewModelScope.launch {
                adminRepository.observeVideo3DJobs()
                    .catch { e ->
                        handleStreamError(e) { _video3DJobsState.value = DataUiState.Error(it) }
                    }
                    .collect { _video3DJobsState.value = DataUiState.Success(it) }
            },
            viewModelScope.launch {
                adminRepository.observeAuditLogs()
                    .catch { e ->
                        handleStreamError(e) { _auditLogsState.value = DataUiState.Error(it) }
                    }
                    .collect { _auditLogsState.value = DataUiState.Success(it) }
            }
        )
    }

    private fun handleStreamError(error: Throwable, onMessage: (String) -> Unit) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        Log.w(TAG, "Admin stream error", firestoreError ?: error)
        onMessage(firestoreError?.localizedMessage ?: error.localizedMessage ?: "Failed to load admin data.")
    }

    fun selectSection(section: AdminSection) {
        _selectedSection.value = section
    }

    fun selectDateFilter(filter: AdminDateFilter) {
        _selectedDateFilter.value = filter
    }

    fun updateUserSearchQuery(query: String) {
        _userSearchQuery.value = query
    }

    fun toggleToolEnabled(tool: ToolType, enabled: Boolean) {
        val current = _appConfig.value
        val updatedDisabled = if (enabled) {
            current.disabledTools - tool.id
        } else {
            (current.disabledTools + tool.id).distinct()
        }
        saveConfig(
            updated = current.copy(disabledTools = updatedDisabled),
            auditSummary = "${if (enabled) "Enabled" else "Disabled"} tool: ${tool.title}",
            toastOnSuccess = "${tool.shortTitle} ${if (enabled) "enabled" else "disabled"}"
        )
    }

    fun saveConfig(updated: AppConfig, auditSummary: String, toastOnSuccess: String = "Configuration saved") {
        if (_accessState.value !is AdminAccessState.Authorized) {
            _toastMessages.tryEmit("Admin authorization required.")
            return
        }
        viewModelScope.launch {
            _isMutating.value = true
            val result = adminRepository.updateAppConfig(updated, auditSummary)
            _isMutating.value = false
            result.fold(
                onSuccess = { _toastMessages.tryEmit(toastOnSuccess) },
                onFailure = { _toastMessages.tryEmit(it.localizedMessage ?: "Failed to update configuration.") }
            )
        }
    }

    fun updateUserStatus(user: UserProfile, restrict: Boolean, reason: String?) {
        if (_accessState.value !is AdminAccessState.Authorized) return
        viewModelScope.launch {
            _isMutating.value = true
            val result = adminRepository.updateUserAccountStatus(
                targetUid = user.userId.ifBlank { user.id },
                targetName = user.displayName,
                newStatus = if (restrict) "restricted" else "active",
                reason = reason
            )
            _isMutating.value = false
            result.fold(
                onSuccess = {
                    _toastMessages.tryEmit(
                        if (restrict) "${user.displayName} restricted" else "${user.displayName} restored"
                    )
                },
                onFailure = { _toastMessages.tryEmit(it.localizedMessage ?: "Failed to update account status.") }
            )
        }
    }

    fun updateUserCredits(user: UserProfile, newCredits: Int, note: String = "") {
        if (_accessState.value !is AdminAccessState.Authorized) return
        viewModelScope.launch {
            _isMutating.value = true
            val result = adminRepository.updateUserAiCredits(
                targetUid = user.userId.ifBlank { user.id },
                targetName = user.displayName,
                newCredits = newCredits,
                note = note
            )
            _isMutating.value = false
            result.fold(
                onSuccess = { _toastMessages.tryEmit("Set ${user.displayName} credits to $newCredits") },
                onFailure = { _toastMessages.tryEmit(it.localizedMessage ?: "Failed to update AI credits.") }
            )
        }
    }

    fun saveAnnouncement(
        announcementId: String?,
        title: String,
        message: String,
        severity: String,
        active: Boolean
    ) {
        if (_accessState.value !is AdminAccessState.Authorized) return
        viewModelScope.launch {
            _isMutating.value = true
            val result = adminRepository.saveAnnouncement(
                announcementId = announcementId,
                title = title,
                message = message,
                severity = severity,
                active = active
            )
            _isMutating.value = false
            result.fold(
                onSuccess = {
                    _toastMessages.tryEmit(
                        if (announcementId == null) "Announcement published" else "Announcement updated"
                    )
                },
                onFailure = { _toastMessages.tryEmit(it.localizedMessage ?: "Could not save announcement.") }
            )
        }
    }

    fun toggleAnnouncement(announcement: Announcement, active: Boolean) {
        if (_accessState.value !is AdminAccessState.Authorized) return
        viewModelScope.launch {
            val result = adminRepository.toggleAnnouncementActive(announcement.id, active, announcement.title)
            result.fold(
                onSuccess = { _toastMessages.tryEmit(if (active) "Announcement activated" else "Announcement paused") },
                onFailure = { _toastMessages.tryEmit(it.localizedMessage ?: "Failed to update announcement.") }
            )
        }
    }

    fun deleteAnnouncement(announcement: Announcement) {
        if (_accessState.value !is AdminAccessState.Authorized) return
        viewModelScope.launch {
            val result = adminRepository.deleteAnnouncement(announcement.id, announcement.title)
            result.fold(
                onSuccess = { _toastMessages.tryEmit("Announcement deleted") },
                onFailure = { _toastMessages.tryEmit(it.localizedMessage ?: "Failed to delete announcement.") }
            )
        }
    }

    fun cancelQueued3DJob(job: Video3DJob) {
        if (_accessState.value !is AdminAccessState.Authorized) return
        viewModelScope.launch {
            val result = adminRepository.cancelQueuedVideo3DJob(job.id, "Cancelled by studio admin")
            result.fold(
                onSuccess = { _toastMessages.tryEmit("Queued 3D job cancelled") },
                onFailure = { _toastMessages.tryEmit(it.localizedMessage ?: "Could not cancel 3D job.") }
            )
        }
    }

    fun buildExportableReport(): String {
        val users = (_usersState.value as? DataUiState.Success)?.data ?: emptyList()
        val jobs = (_video3DJobsState.value as? DataUiState.Success)?.data ?: emptyList()
        return adminRepository.formatAggregateReport(
            filteredAnalytics = filteredAnalytics.value,
            dateFilter = _selectedDateFilter.value,
            users = users,
            jobs = jobs,
            config = _appConfig.value
        )
    }

    private fun utcDateKeyDaysAgo(daysAgo: Int): String {
        val calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        calendar.add(Calendar.DAY_OF_YEAR, -daysAgo)
        val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        formatter.timeZone = TimeZone.getTimeZone("UTC")
        return formatter.format(calendar.time)
    }

    override fun onCleared() {
        stopAdminStreams()
        super.onCleared()
    }

    companion object {
        private const val TAG = "AdminViewModel"
    }
}

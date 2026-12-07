package com.creator54.dualapps.hybrid.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.creator54.dualapps.hybrid.data.AndroidUser
import com.creator54.dualapps.hybrid.data.AppEntry
import com.creator54.dualapps.hybrid.data.DualAppRepository
import com.creator54.dualapps.hybrid.data.InstallScope
import com.creator54.dualapps.hybrid.data.LogEntry
import com.creator54.dualapps.hybrid.shizuku.ShizukuManager
import com.creator54.dualapps.hybrid.shizuku.ShizukuState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppFilter(val label: String) {
    USER("User Apps"),
    DUAL("Dual Installed"),
    ALL("All Packages")
}

data class OperationStatus(
    val packageName: String,
    val appLabel: String,
    val isUninstall: Boolean,
    val inProgress: Boolean,
    val succeeded: Boolean? = null,
    val summary: String = ""
)

data class DualAppsUiState(
    val shizukuState: ShizukuState = ShizukuState.NotRunning,
    val users: List<AndroidUser> = emptyList(),
    val targetUserId: Int = 95,
    val dualUserDetected: Boolean = true,
    val installScope: InstallScope = InstallScope.ALL_USERS,
    val apps: List<AppEntry> = emptyList(),
    val filteredApps: List<AppEntry> = emptyList(),
    val dualCount: Int = 0,
    val userAppsCount: Int = 0,
    val allAppsCount: Int = 0,
    val isLoadingApps: Boolean = false,
    val loadError: String? = null,
    val searchQuery: String = "",
    val selectedFilter: AppFilter = AppFilter.USER,
    val selectedApp: AppEntry? = null,
    val selectedAppApks: List<Pair<String, Long>> = emptyList(),
    val isLoadingApks: Boolean = false,
    val operation: OperationStatus? = null,
    val logs: List<LogEntry> = emptyList(),
    val showLogsSheet: Boolean = false,
    val showSettingsSheet: Boolean = false,
    val themeAccent: com.creator54.dualapps.hybrid.ui.theme.ThemeAccent =
        com.creator54.dualapps.hybrid.ui.theme.ThemeAccent.DYNAMIC
)

private data class InternalState(
    val users: List<AndroidUser> = emptyList(),
    val targetUserId: Int = 95,
    val dualUserDetected: Boolean = true,
    val installScope: InstallScope = InstallScope.ALL_USERS,
    val apps: List<AppEntry> = emptyList(),
    val isLoadingApps: Boolean = false,
    val loadError: String? = null,
    val searchQuery: String = "",
    val selectedFilter: AppFilter = AppFilter.USER,
    val selectedApp: AppEntry? = null,
    val selectedAppApks: List<Pair<String, Long>> = emptyList(),
    val isLoadingApks: Boolean = false,
    val operation: OperationStatus? = null,
    val logs: List<LogEntry> = emptyList(),
    val showLogsSheet: Boolean = false,
    val showSettingsSheet: Boolean = false,
    val themeAccent: com.creator54.dualapps.hybrid.ui.theme.ThemeAccent =
        com.creator54.dualapps.hybrid.ui.theme.ThemeAccent.DYNAMIC
)

class DualAppsViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("scamsung_cloner_prefs", android.content.Context.MODE_PRIVATE)
    val shizukuManager = ShizukuManager(application)
    private val repository = DualAppRepository(application, shizukuManager)

    private val initialAccent = runCatching {
        val saved = prefs.getString("theme_accent", null)
        if (saved != null) com.creator54.dualapps.hybrid.ui.theme.ThemeAccent.valueOf(saved)
        else com.creator54.dualapps.hybrid.ui.theme.ThemeAccent.DYNAMIC
    }.getOrDefault(com.creator54.dualapps.hybrid.ui.theme.ThemeAccent.DYNAMIC)

    private val internal = MutableStateFlow(InternalState(themeAccent = initialAccent))
    private var hasInitializedUserDetection = false

    val uiState: StateFlow<DualAppsUiState> = combine(
        shizukuManager.state,
        internal
    ) { shizukuState, state ->
        val query = state.searchQuery.trim().lowercase()
        val filtered = state.apps.filter { app ->
            val matchesFilter = when (state.selectedFilter) {
                AppFilter.USER -> !app.isSystemApp
                AppFilter.DUAL -> app.isDualInstalled
                AppFilter.ALL -> true
            }
            val matchesQuery = query.isEmpty() ||
                app.label.lowercase().contains(query) ||
                app.packageName.lowercase().contains(query)
            matchesFilter && matchesQuery
        }

        DualAppsUiState(
            shizukuState = shizukuState,
            users = state.users,
            targetUserId = state.targetUserId,
            dualUserDetected = state.dualUserDetected,
            installScope = state.installScope,
            apps = state.apps,
            filteredApps = filtered,
            dualCount = state.apps.count { it.isDualInstalled },
            userAppsCount = state.apps.count { !it.isSystemApp },
            allAppsCount = state.apps.size,
            isLoadingApps = state.isLoadingApps,
            loadError = state.loadError,
            searchQuery = state.searchQuery,
            selectedFilter = state.selectedFilter,
            selectedApp = state.selectedApp,
            selectedAppApks = state.selectedAppApks,
            isLoadingApks = state.isLoadingApks,
            operation = state.operation,
            logs = state.logs,
            showLogsSheet = state.showLogsSheet,
            showSettingsSheet = state.showSettingsSheet,
            themeAccent = state.themeAccent
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DualAppsUiState()
    )

    init {
        shizukuManager.register()
        viewModelScope.launch {
            shizukuManager.state.collect { state ->
                if (state is ShizukuState.Ready && internal.value.apps.isEmpty() && !internal.value.isLoadingApps) {
                    refreshAll()
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        shizukuManager.unregister()
    }

    fun requestShizukuPermission() {
        shizukuManager.requestPermission()
    }

    fun retryShizukuConnection() {
        shizukuManager.refreshStatus()
    }

    fun onActivityResumed() {
        if (shizukuManager.state.value !is ShizukuState.Ready) {
            shizukuManager.refreshStatus()
        }
    }

    fun refreshAll() {
        viewModelScope.launch {
            internal.update { it.copy(isLoadingApps = true, loadError = null) }

            val usersResult = repository.fetchUsers()
            var targetId = internal.value.targetUserId
            var dualDetected = internal.value.dualUserDetected
            val users = usersResult.getOrDefault(emptyList())

            if (users.isNotEmpty()) {
                val dualUser = users.firstOrNull { it.id == 95 }
                    ?: users.firstOrNull { it.name.contains("DUAL", ignoreCase = true) }
                dualDetected = dualUser != null
                if (!hasInitializedUserDetection && dualUser != null) {
                    targetId = dualUser.id
                    hasInitializedUserDetection = true
                }
            }

            val appsResult = repository.fetchApps(targetId)
            appsResult.onSuccess { apps ->
                internal.update {
                    it.copy(
                        users = users,
                        targetUserId = targetId,
                        dualUserDetected = dualDetected,
                        apps = apps,
                        isLoadingApps = false,
                        loadError = null
                    )
                }
            }.onFailure { err ->
                internal.update {
                    it.copy(
                        users = users,
                        targetUserId = targetId,
                        dualUserDetected = dualDetected,
                        isLoadingApps = false,
                        loadError = err.message ?: "Failed to load installed packages."
                    )
                }
            }
        }
    }

    fun onSearchQueryChange(query: String) {
        internal.update { it.copy(searchQuery = query) }
    }

    fun onSelectFilter(filter: AppFilter) {
        internal.update { it.copy(selectedFilter = filter) }
    }

    fun onSelectApp(app: AppEntry?) {
        internal.update {
            it.copy(
                selectedApp = app,
                selectedAppApks = emptyList(),
                isLoadingApks = app != null
            )
        }
        if (app != null) {
            viewModelScope.launch {
                val apks = repository.fetchPackageApks(app.packageName).getOrDefault(emptyList())
                internal.update { current ->
                    if (current.selectedApp?.packageName == app.packageName) {
                        current.copy(selectedAppApks = apks, isLoadingApks = false)
                    } else {
                        current
                    }
                }
            }
        }
    }

    fun installApp(app: AppEntry) {
        if (internal.value.operation?.inProgress == true) return
        val targetId = internal.value.targetUserId
        val scope = internal.value.installScope

        viewModelScope.launch {
            internal.update {
                it.copy(
                    selectedApp = null,
                    logs = emptyList(),
                    showLogsSheet = true,
                    operation = OperationStatus(
                        packageName = app.packageName,
                        appLabel = app.label,
                        isUninstall = false,
                        inProgress = true,
                        summary = "Installing ${app.label}..."
                    )
                )
            }

            val result = repository.installDualApp(
                packageName = app.packageName,
                dualUserId = targetId,
                scope = scope,
                onLog = { entry ->
                    internal.update { state ->
                        state.copy(logs = state.logs + entry)
                    }
                }
            )

            internal.update { state ->
                state.copy(
                    operation = state.operation?.copy(
                        inProgress = false,
                        succeeded = result.isSuccess,
                        summary = if (result.isSuccess) {
                            "${app.label} installed as Dual App"
                        } else {
                            result.exceptionOrNull()?.message ?: "Installation failed"
                        }
                    )
                )
            }
            refreshAll()
        }
    }

    fun uninstallApp(app: AppEntry) {
        if (internal.value.operation?.inProgress == true) return
        val targetId = internal.value.targetUserId

        viewModelScope.launch {
            internal.update {
                it.copy(
                    selectedApp = null,
                    logs = emptyList(),
                    showLogsSheet = true,
                    operation = OperationStatus(
                        packageName = app.packageName,
                        appLabel = app.label,
                        isUninstall = true,
                        inProgress = true,
                        summary = "Removing ${app.label} from user $targetId..."
                    )
                )
            }

            val result = repository.uninstallDualApp(
                packageName = app.packageName,
                dualUserId = targetId,
                onLog = { entry ->
                    internal.update { state ->
                        state.copy(logs = state.logs + entry)
                    }
                }
            )

            internal.update { state ->
                state.copy(
                    operation = state.operation?.copy(
                        inProgress = false,
                        succeeded = result.isSuccess,
                        summary = if (result.isSuccess) {
                            "${app.label} removed from user $targetId"
                        } else {
                            result.exceptionOrNull()?.message ?: "Uninstall failed"
                        }
                    )
                )
            }
            refreshAll()
        }
    }

    fun setShowLogsSheet(show: Boolean) {
        internal.update { it.copy(showLogsSheet = show) }
    }

    fun setShowSettingsSheet(show: Boolean) {
        internal.update { it.copy(showSettingsSheet = show) }
    }

    fun setTargetUserId(userId: Int) {
        internal.update { it.copy(targetUserId = userId) }
        refreshAll()
    }

    fun setInstallScope(scope: InstallScope) {
        internal.update { it.copy(installScope = scope) }
    }

    fun setThemeAccent(accent: com.creator54.dualapps.hybrid.ui.theme.ThemeAccent) {
        prefs.edit().putString("theme_accent", accent.name).apply()
        internal.update { it.copy(themeAccent = accent) }
    }

    fun launchApp(app: AppEntry) {
        val targetId = internal.value.targetUserId
        viewModelScope.launch {
            internal.update { it.copy(selectedApp = null) }
            val result = repository.launchDualApp(app.packageName, targetId)
            result.onFailure { err ->
                android.widget.Toast.makeText(
                    getApplication(),
                    err.message ?: "Failed to launch ${app.label}",
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            }
        }
    }
}

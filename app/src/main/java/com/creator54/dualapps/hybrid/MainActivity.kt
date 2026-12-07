package com.creator54.dualapps.hybrid

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import com.creator54.dualapps.hybrid.ui.DualAppsScreen
import com.creator54.dualapps.hybrid.ui.DualAppsViewModel
import com.creator54.dualapps.hybrid.ui.theme.DualAppsTheme

class MainActivity : ComponentActivity() {

    private val viewModel: DualAppsViewModel by viewModels()
    private val themeRefreshTick = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state by viewModel.uiState.collectAsState()
            DualAppsTheme(
                accent = state.themeAccent,
                refreshTick = themeRefreshTick.intValue
            ) {
                DualAppsScreen(
                    state = state,
                    onRequestPermission = viewModel::requestShizukuPermission,
                    onRetryConnection = viewModel::retryShizukuConnection,
                    onRefresh = viewModel::refreshAll,
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onSelectFilter = viewModel::onSelectFilter,
                    onSelectApp = viewModel::onSelectApp,
                    onInstallApp = viewModel::installApp,
                    onUninstallApp = viewModel::uninstallApp,
                    onLaunchApp = viewModel::launchApp,
                    onShowLogsSheet = viewModel::setShowLogsSheet,
                    onShowSettingsSheet = viewModel::setShowSettingsSheet,
                    onTargetUserChange = viewModel::setTargetUserId,
                    onInstallScopeChange = viewModel::setInstallScope,
                    onThemeAccentChange = viewModel::setThemeAccent
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        themeRefreshTick.intValue++
        viewModel.onActivityResumed()
    }
}

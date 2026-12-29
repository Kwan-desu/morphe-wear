/*
 * Copyright 2026 Morphe Wear Contributors.
 * Standalone Wear OS app for Morphe (GPL-3.0).
 */

package app.morphe.wear.ui

import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.morphe.wear.data.InstalledWatchApp
import app.morphe.wear.data.MorphePatchSourceClient
import app.morphe.wear.data.MorpheSourceSnapshot
import app.morphe.wear.data.WatchAppCatalog
import app.morphe.wear.data.WatchAppStatus
import app.morphe.wear.installer.InstallFeedback
import app.morphe.wear.installer.LocalWearApk
import app.morphe.wear.installer.WatchApkInstaller
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class WearHomeUiState(
    val bundleVersion: String? = null,
    val isRefreshing: Boolean = false,
    val syncError: String? = null,
    val localApks: List<LocalWearApk> = emptyList(),
    val apps: List<WatchAppStatus> = emptyList(),
    val installFeedback: InstallFeedback = InstallFeedback.Idle
)

class WearViewModel(application: Application) : AndroidViewModel(application) {

    private val sourceSnapshot = MutableStateFlow<MorpheSourceSnapshot?>(null)
    private val isRefreshing = MutableStateFlow(false)
    private val syncError = MutableStateFlow<String?>(null)
    private val localApks = MutableStateFlow<List<LocalWearApk>>(emptyList())
    private val installedApps = MutableStateFlow<Map<String, InstalledWatchApp>>(emptyMap())

    val uiState: StateFlow<WearHomeUiState> = combine(
        sourceSnapshot,
        isRefreshing,
        syncError,
        localApks,
        installedApps,
        WatchApkInstaller.feedback
    ) { values ->
        val snapshot = values[0] as MorpheSourceSnapshot?
        val refreshing = values[1] as Boolean
        val error = values[2] as String?
        @Suppress("UNCHECKED_CAST")
        val apks = values[3] as List<LocalWearApk>
        @Suppress("UNCHECKED_CAST")
        val installed = values[4] as Map<String, InstalledWatchApp>
        val feedback = values[5] as InstallFeedback

        WearHomeUiState(
            bundleVersion = snapshot?.bundleVersion?.takeIf { it.isNotBlank() },
            isRefreshing = refreshing,
            syncError = error,
            localApks = apks,
            apps = WatchAppCatalog.merge(snapshot, installed),
            installFeedback = feedback
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = WearHomeUiState()
    )

    init {
        refreshAll(fetchRemote = true)
    }

    fun refreshAll(fetchRemote: Boolean = false) {
        viewModelScope.launch {
            refreshLocalState()
            if (fetchRemote) {
                checkForUpdates()
            }
        }
    }

    fun checkForUpdates() {
        if (isRefreshing.value) return
        viewModelScope.launch {
            isRefreshing.value = true
            syncError.value = null
            try {
                refreshLocalState()
                MorphePatchSourceClient.fetchSnapshot()
                    .onSuccess { sourceSnapshot.value = it }
                    .onFailure { syncError.value = it.message ?: "Unable to reach Morphe sources" }
            } finally {
                isRefreshing.value = false
            }
        }
    }

    fun installApk(apk: LocalWearApk) {
        viewModelScope.launch {
            WatchApkInstaller.install(getApplication(), apk)
            refreshLocalState()
        }
    }

    fun launchApp(packageName: String) {
        val app = getApplication<Application>()
        val intent = app.packageManager.getLaunchIntentForPackage(packageName) ?: return
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        app.startActivity(intent)
    }

    fun clearInstallFeedback() {
        WatchApkInstaller.clearFeedback()
    }

    private suspend fun refreshLocalState() = withContext(Dispatchers.IO) {
        val context = getApplication<Application>()
        val pm = context.packageManager

        val packages = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledPackages(0)
            }
        }.getOrDefault(emptyList())

        installedApps.value = packages.associate { info ->
            val label = info.applicationInfo?.loadLabel(pm)?.toString() ?: info.packageName
            info.packageName to InstalledWatchApp(
                packageName = info.packageName,
                label = label,
                versionName = info.versionName.orEmpty(),
                launchable = pm.getLaunchIntentForPackage(info.packageName) != null
            )
        }

        localApks.value = WatchApkInstaller.discoverLocalApks(context)
    }
}

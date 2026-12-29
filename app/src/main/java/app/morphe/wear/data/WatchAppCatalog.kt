/*
 * Copyright 2026 Morphe Wear Contributors.
 * Standalone Wear OS app for Morphe (GPL-3.0).
 */

package app.morphe.wear.data

data class InstalledWatchApp(
    val packageName: String,
    val label: String,
    val versionName: String,
    val launchable: Boolean
)

data class WatchAppStatus(
    val packageName: String,
    val appName: String,
    val installedVersion: String?,
    val recommendedVersion: String?,
    val patchCount: Int,
    val updateAvailable: Boolean,
    val launchable: Boolean
) {
    val isInstalled: Boolean get() = installedVersion != null
}

/**
 * Merges installed packages on the watch with the Morphe patch source snapshot to flag available
 * updates and surface Morphe-supported apps first.
 */
object WatchAppCatalog {

    fun merge(
        source: MorpheSourceSnapshot?,
        installed: Map<String, InstalledWatchApp>
    ): List<WatchAppStatus> {
        val supported = source?.supportedApps.orEmpty()
        val result = mutableListOf<WatchAppStatus>()

        for (app in supported) {
            val local = installed[app.packageName]
            val updateAvailable = local != null &&
                app.recommendedVersion != null &&
                local.versionName.isNotBlank() &&
                local.versionName != app.recommendedVersion

            result += WatchAppStatus(
                packageName = app.packageName,
                appName = app.displayName.ifBlank { local?.label ?: app.packageName },
                installedVersion = local?.versionName,
                recommendedVersion = app.recommendedVersion,
                patchCount = app.patchCount,
                updateAvailable = updateAvailable,
                launchable = local?.launchable == true
            )
        }

        return result.sortedWith(
            compareByDescending<WatchAppStatus> { it.updateAvailable }
                .thenByDescending { it.isInstalled }
                .thenBy { it.appName.lowercase() }
        )
    }
}

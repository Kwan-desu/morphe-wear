/*
 * Copyright 2026 Morphe Wear Contributors.
 * Standalone Wear OS app for Morphe (GPL-3.0).
 */

package app.morphe.wear.installer

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream

private const val TAG = "WatchApkInstaller"

data class LocalWearApk(
    val file: File,
    val packageName: String,
    val appName: String,
    val versionName: String,
    val sizeBytes: Long
)

sealed interface InstallFeedback {
    data object Idle : InstallFeedback
    data class Installing(val packageName: String, val appName: String) : InstallFeedback
    data class Succeeded(val packageName: String, val appName: String) : InstallFeedback
    data class Failed(val packageName: String, val message: String) : InstallFeedback
}

/**
 * Discovers local `.apk` files on the watch and installs them directly via [PackageInstaller].
 */
object WatchApkInstaller {

    const val EXTRA_PACKAGE_NAME = "app.morphe.wear.EXTRA_PACKAGE_NAME"
    const val EXTRA_APP_NAME = "app.morphe.wear.EXTRA_APP_NAME"

    private val _feedback = MutableStateFlow<InstallFeedback>(InstallFeedback.Idle)
    val feedback: StateFlow<InstallFeedback> = _feedback.asStateFlow()

    fun setFeedback(value: InstallFeedback) {
        _feedback.value = value
    }

    fun clearFeedback() {
        _feedback.value = InstallFeedback.Idle
    }

    /**
     * Scans watch-local APK directories: app external `apks/`, app cache `apks/`, and `Download/`.
     */
    suspend fun discoverLocalApks(context: Context): List<LocalWearApk> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val dirs = listOfNotNull(
            context.getExternalFilesDir("apks")?.apply { mkdirs() },
            File(context.cacheDir, "apks").apply { mkdirs() },
            runCatching {
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            }.getOrNull()
        )

        dirs.asSequence()
            .filter { it.exists() && it.isDirectory && it.canRead() }
            .flatMap { dir -> dir.listFiles { f -> f.isFile && f.extension.equals("apk", ignoreCase = true) }.orEmpty().asSequence() }
            .distinctBy { it.canonicalPath }
            .sortedByDescending { it.lastModified() }
            .map { file -> inspectApk(pm, file) }
            .toList()
    }

    private fun inspectApk(pm: PackageManager, file: File): LocalWearApk {
        val info = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(file.absolutePath, PackageManager.PackageInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(file.absolutePath, 0)
            }
        }.getOrNull()

        val pkg = info?.packageName ?: file.nameWithoutExtension
        val appName = info?.applicationInfo?.apply {
            sourceDir = file.absolutePath
            publicSourceDir = file.absolutePath
        }?.let { runCatching { pm.getApplicationLabel(it).toString() }.getOrNull() }
            ?.takeIf { it.isNotBlank() }
            ?: file.nameWithoutExtension

        return LocalWearApk(
            file = file,
            packageName = pkg,
            appName = appName,
            versionName = info?.versionName.orEmpty(),
            sizeBytes = file.length()
        )
    }

    suspend fun install(context: Context, apk: LocalWearApk) = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        setFeedback(InstallFeedback.Installing(apk.packageName, apk.appName))

        val installer = appContext.packageManager.packageInstaller
        var session: PackageInstaller.Session? = null
        try {
            val params = PackageInstaller.SessionParams(
                PackageInstaller.SessionParams.MODE_FULL_INSTALL
            ).apply {
                setAppPackageName(apk.packageName)
                setSize(apk.file.length())
            }
            val sessionId = installer.createSession(params)
            session = installer.openSession(sessionId)

            session.openWrite("base.apk", 0, apk.file.length()).use { out ->
                FileInputStream(apk.file).use { input ->
                    input.copyTo(out, bufferSize = 64 * 1024)
                }
                session.fsync(out)
            }

            val intent = Intent(appContext, InstallResultReceiver::class.java).apply {
                putExtra(EXTRA_PACKAGE_NAME, apk.packageName)
                putExtra(EXTRA_APP_NAME, apk.appName)
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
            val pendingIntent = PendingIntent.getBroadcast(appContext, sessionId, intent, flags)
            session.commit(pendingIntent.intentSender)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to install ${apk.packageName}", e)
            session?.abandon()
            setFeedback(InstallFeedback.Failed(apk.packageName, e.message ?: "Install failed"))
        } finally {
            session?.close()
        }
    }
}

class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val packageName = intent.getStringExtra(WatchApkInstaller.EXTRA_PACKAGE_NAME).orEmpty()
        val appName = intent.getStringExtra(WatchApkInstaller.EXTRA_APP_NAME).orEmpty()
            .ifBlank { packageName }

        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val confirmIntent = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
                if (confirmIntent != null) {
                    confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(confirmIntent)
                }
            }

            PackageInstaller.STATUS_SUCCESS -> {
                WatchApkInstaller.setFeedback(InstallFeedback.Succeeded(packageName, appName))
            }

            else -> {
                val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                    ?: "Install failed ($status)"
                WatchApkInstaller.setFeedback(InstallFeedback.Failed(packageName, message))
            }
        }
    }
}

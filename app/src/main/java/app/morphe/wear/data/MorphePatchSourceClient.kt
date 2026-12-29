/*
 * Copyright 2026 Morphe Wear Contributors.
 * Standalone Wear OS app for Morphe (GPL-3.0).
 */

package app.morphe.wear.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL

@Serializable
data class MorphePatchesListResponse(
    val version: String = "",
    val patches: List<MorphePatchDescriptor> = emptyList()
)

@Serializable
data class MorphePatchDescriptor(
    val name: String,
    val description: String? = null,
    val default: Boolean = true,
    val compatiblePackages: List<MorpheCompatiblePackage> = emptyList()
)

@Serializable
data class MorpheCompatiblePackage(
    val packageName: String,
    val name: String? = null,
    val formFactor: String? = null,
    val targets: List<MorpheAppTarget> = emptyList()
)

@Serializable
data class MorpheAppTarget(
    val version: String? = null,
    val isExperimental: Boolean = false,
    val minSdk: Int? = null
)

/**
 * Summarized Morphe patch metadata for one target Android/Wear OS package.
 */
data class MorpheSupportedApp(
    val packageName: String,
    val displayName: String,
    val formFactors: Set<String>,
    val patchCount: Int,
    val recommendedVersion: String?
)

data class MorpheSourceSnapshot(
    val bundleVersion: String,
    val supportedApps: List<MorpheSupportedApp>
)

/**
 * Fetches Morphe's official patch index directly from GitHub over the watch's network connection.
 */
object MorphePatchSourceClient {

    const val DEFAULT_PATCHES_LIST_URL =
        "https://raw.githubusercontent.com/MorpheApp/morphe-patches/main/patches-list.json"

    private val json = Json {
        ignoreUnknownKeys = true
    }

    suspend fun fetchSnapshot(
        url: String = DEFAULT_PATCHES_LIST_URL
    ): Result<MorpheSourceSnapshot> = withContext(Dispatchers.IO) {
        runCatching {
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("Accept", "application/json")
            }
            try {
                val code = connection.responseCode
                if (code !in 200..299) {
                    error("HTTP $code")
                }
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                parsePatchesList(body)
            } finally {
                connection.disconnect()
            }
        }
    }

    fun parsePatchesList(rawJson: String): MorpheSourceSnapshot {
        val response = json.decodeFromString<MorphePatchesListResponse>(rawJson)
        val byPackage = linkedMapOf<String, MutableList<MorpheCompatiblePackage>>()
        val patchCounts = linkedMapOf<String, Int>()

        for (patch in response.patches) {
            val seenInPatch = mutableSetOf<String>()
            for (compat in patch.compatiblePackages) {
                byPackage.getOrPut(compat.packageName) { mutableListOf() }.add(compat)
                if (seenInPatch.add(compat.packageName)) {
                    patchCounts[compat.packageName] = (patchCounts[compat.packageName] ?: 0) + 1
                }
            }
        }

        val apps = byPackage.map { (pkg, entries) ->
            val displayName = entries.firstNotNullOfOrNull { it.name?.takeIf(String::isNotBlank) } ?: pkg
            val formFactors = entries.mapNotNull { it.formFactor?.uppercase() }.toSet()
            val allTargets = entries.flatMap { it.targets }.filter { !it.version.isNullOrBlank() }
            val stableTarget = allTargets.firstOrNull { !it.isExperimental }
            val recommended = (stableTarget ?: allTargets.firstOrNull())?.version

            MorpheSupportedApp(
                packageName = pkg,
                displayName = displayName,
                formFactors = formFactors,
                patchCount = patchCounts[pkg] ?: 0,
                recommendedVersion = recommended
            )
        }

        return MorpheSourceSnapshot(
            bundleVersion = response.version,
            supportedApps = apps
        )
    }
}

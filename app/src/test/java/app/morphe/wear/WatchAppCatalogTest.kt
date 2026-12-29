/*
 * Copyright 2026 Morphe Wear Contributors.
 * Standalone Wear OS app for Morphe (GPL-3.0).
 */

package app.morphe.wear

import app.morphe.wear.data.InstalledWatchApp
import app.morphe.wear.data.MorphePatchSourceClient
import app.morphe.wear.data.WatchAppCatalog
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WatchAppCatalogTest {

    @Test
    fun parsesPatchesListAndDetectsUpdates() {
        val sampleJson = """
            {
              "version": "2.8.0",
              "patches": [
                {
                  "name": "Hide ads",
                  "compatiblePackages": [
                    {
                      "packageName": "com.google.android.apps.youtube.music",
                      "name": "YouTube Music",
                      "formFactor": "MOBILE",
                      "targets": [
                        { "version": "9.51.51", "isExperimental": true },
                        { "version": "9.35.54", "isExperimental": false }
                      ]
                    }
                  ]
                },
                {
                  "name": "Background playback",
                  "compatiblePackages": [
                    {
                      "packageName": "com.google.android.apps.youtube.music",
                      "name": "YouTube Music",
                      "formFactor": "MOBILE",
                      "targets": [
                        { "version": "9.35.54", "isExperimental": false }
                      ]
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        val snapshot = MorphePatchSourceClient.parsePatchesList(sampleJson)
        assertEquals("2.8.0", snapshot.bundleVersion)
        assertEquals(1, snapshot.supportedApps.size)
        val ytm = snapshot.supportedApps.single()
        assertEquals("9.35.54", ytm.recommendedVersion)
        assertEquals(2, ytm.patchCount)

        val installedOutdated = mapOf(
            "com.google.android.apps.youtube.music" to InstalledWatchApp(
                packageName = "com.google.android.apps.youtube.music",
                label = "YT Music",
                versionName = "9.15.51",
                launchable = true
            )
        )
        val mergedOutdated = WatchAppCatalog.merge(snapshot, installedOutdated)
        assertTrue(mergedOutdated.single().updateAvailable)
        assertTrue(mergedOutdated.single().launchable)

        val installedCurrent = mapOf(
            "com.google.android.apps.youtube.music" to InstalledWatchApp(
                packageName = "com.google.android.apps.youtube.music",
                label = "YT Music",
                versionName = "9.35.54",
                launchable = true
            )
        )
        val mergedCurrent = WatchAppCatalog.merge(snapshot, installedCurrent)
        assertFalse(mergedCurrent.single().updateAvailable)
    }
}

/*
 * Copyright 2026 Morphe Wear Contributors.
 * Standalone Wear OS app for Morphe (GPL-3.0).
 */

package app.morphe.wear.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.CircularProgressIndicator
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.ListHeader
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import androidx.wear.compose.material.Vignette
import androidx.wear.compose.material.VignettePosition
import app.morphe.wear.R
import app.morphe.wear.data.WatchAppStatus
import app.morphe.wear.installer.InstallFeedback
import app.morphe.wear.installer.LocalWearApk
import com.composables.icons.materialsymbols.MaterialSymbols
import com.composables.icons.materialsymbols.rounded.Check_circle
import com.composables.icons.materialsymbols.rounded.Download
import com.composables.icons.materialsymbols.rounded.Error
import com.composables.icons.materialsymbols.rounded.Open_in_new
import com.composables.icons.materialsymbols.rounded.Refresh
import com.composables.icons.materialsymbols.rounded.System_update
import com.composables.icons.materialsymbols.rounded.Watch

@Composable
fun WearHomeScreen(viewModel: WearViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val listState = rememberScalingLazyListState()

    Scaffold(
        timeText = { TimeText() },
        vignette = { Vignette(vignettePosition = VignettePosition.TopAndBottom) },
        positionIndicator = { PositionIndicator(scalingLazyListState = listState) }
    ) {
        ScalingLazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(
                top = 28.dp,
                bottom = 36.dp,
                start = 10.dp,
                end = 10.dp
            ),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.wear_app_name),
                        style = MaterialTheme.typography.title3,
                        color = MaterialTheme.colors.primary
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = MaterialSymbols.Rounded.Watch,
                            contentDescription = null,
                            modifier = Modifier.size(12.dp),
                            tint = MaterialTheme.colors.secondary
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = state.bundleVersion?.let {
                                stringResource(R.string.wear_patches_version, it)
                            } ?: stringResource(R.string.wear_patches_unloaded),
                            style = MaterialTheme.typography.caption3,
                            color = MaterialTheme.colors.onSurfaceVariant
                        )
                    }
                }
            }

            if (state.installFeedback !is InstallFeedback.Idle) {
                item {
                    InstallFeedbackChip(
                        feedback = state.installFeedback,
                        onDismiss = viewModel::clearInstallFeedback
                    )
                }
            }

            state.syncError?.let { error ->
                item {
                    Text(
                        text = stringResource(R.string.wear_sync_error, error),
                        style = MaterialTheme.typography.caption3,
                        color = MaterialTheme.colors.error,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Local APKs on the watch ready to install
            item {
                ListHeader {
                    Text(text = stringResource(R.string.wear_section_local_apks))
                }
            }
            if (state.localApks.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.wear_empty_apks),
                        style = MaterialTheme.typography.caption2,
                        color = MaterialTheme.colors.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else {
                items(state.localApks, key = { it.file.absolutePath }) { apk ->
                    LocalApkChip(apk = apk, onInstall = { viewModel.installApk(apk) })
                }
            }

            // Morphe-supported apps & installed watch status
            item {
                ListHeader {
                    Text(text = stringResource(R.string.wear_section_apps))
                }
            }
            if (state.apps.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.wear_empty_apps),
                        style = MaterialTheme.typography.caption2,
                        color = MaterialTheme.colors.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else {
                items(state.apps, key = { it.packageName }) { app ->
                    WatchAppChip(
                        app = app,
                        onOpen = { viewModel.launchApp(app.packageName) }
                    )
                }
            }

            // Refresh / Check updates button
            item {
                Spacer(Modifier.height(4.dp))
                Chip(
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !state.isRefreshing,
                    onClick = viewModel::checkForUpdates,
                    label = {
                        Text(
                            text = stringResource(
                                if (state.isRefreshing) {
                                    R.string.wear_checking_updates
                                } else {
                                    R.string.wear_check_updates
                                }
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    icon = {
                        if (state.isRefreshing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = MaterialSymbols.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    },
                    colors = ChipDefaults.primaryChipColors()
                )
            }
        }
    }
}

@Composable
private fun LocalApkChip(
    apk: LocalWearApk,
    onInstall: () -> Unit
) {
    val subtitle = if (apk.versionName.isNotBlank()) {
        "v${apk.versionName} · ${stringResource(R.string.wear_install_tap)}"
    } else {
        stringResource(R.string.wear_install_tap)
    }

    Chip(
        modifier = Modifier.fillMaxWidth(),
        onClick = onInstall,
        label = {
            Text(
                text = apk.appName,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        secondaryLabel = {
            Text(
                text = subtitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        icon = {
            Icon(
                imageVector = MaterialSymbols.Rounded.Download,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
        },
        colors = ChipDefaults.primaryChipColors()
    )
}

@Composable
private fun WatchAppChip(
    app: WatchAppStatus,
    onOpen: () -> Unit
) {
    val secondary = when {
        app.updateAvailable && app.installedVersion != null && app.recommendedVersion != null ->
            stringResource(
                R.string.wear_version_transition,
                app.installedVersion,
                app.recommendedVersion
            )
        app.updateAvailable -> stringResource(R.string.wear_update_available)
        app.installedVersion != null -> "v${app.installedVersion} · ${stringResource(R.string.wear_up_to_date)}"
        app.patchCount > 0 -> stringResource(R.string.wear_patch_count, app.patchCount)
        else -> stringResource(R.string.wear_not_installed)
    }

    Chip(
        modifier = Modifier.fillMaxWidth(),
        enabled = app.launchable,
        onClick = onOpen,
        label = {
            Text(
                text = app.appName,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        secondaryLabel = {
            Text(
                text = secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (app.updateAvailable) {
                    MaterialTheme.colors.primary
                } else {
                    MaterialTheme.colors.onSurfaceVariant
                }
            )
        },
        icon = {
            Icon(
                imageVector = when {
                    app.updateAvailable -> MaterialSymbols.Rounded.System_update
                    app.launchable -> MaterialSymbols.Rounded.Open_in_new
                    else -> MaterialSymbols.Rounded.Watch
                },
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = if (app.updateAvailable) {
                    MaterialTheme.colors.primary
                } else {
                    MaterialTheme.colors.onSurface
                }
            )
        },
        colors = ChipDefaults.secondaryChipColors()
    )
}

@Composable
private fun InstallFeedbackChip(
    feedback: InstallFeedback,
    onDismiss: () -> Unit
) {
    val (title, icon) = when (feedback) {
        is InstallFeedback.Installing ->
            stringResource(R.string.wear_installing) to MaterialSymbols.Rounded.Download
        is InstallFeedback.Succeeded ->
            "${feedback.appName}: ${stringResource(R.string.wear_installed)}" to MaterialSymbols.Rounded.Check_circle
        is InstallFeedback.Failed ->
            feedback.message to MaterialSymbols.Rounded.Error
        InstallFeedback.Idle -> return
    }
    Chip(
        modifier = Modifier.fillMaxWidth(),
        onClick = onDismiss,
        label = {
            Text(
                text = title,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        },
        icon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
        },
        colors = ChipDefaults.secondaryChipColors()
    )
}

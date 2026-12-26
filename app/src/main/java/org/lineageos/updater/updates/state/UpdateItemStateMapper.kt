/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.updater.updates.state

import android.content.Context
import android.icu.text.NumberFormat
import android.os.Build
import android.text.format.Formatter
import org.lineageos.updater.R
import org.lineageos.updater.controller.UpdaterController
import org.lineageos.updater.data.Update
import org.lineageos.updater.data.UpdateStatus
import org.lineageos.updater.deviceinfo.DeviceInfoUtils
import org.lineageos.updater.updates.action.UpdateAction
import org.lineageos.updater.updates.action.UpdateActionType
import org.lineageos.updater.updates.action.UpdateActions
import org.lineageos.updater.util.InstallUtils
import org.lineageos.updater.util.NetworkMonitor.NetworkState
import org.lineageos.updater.util.StringUtil

private const val CAPTION_SEPARATOR = " · "

class UpdateItemStateMapper(
    private val context: Context,
    private val updaterController: UpdaterController,
    private val streamUpdatesEnabled: Boolean,
) {

    fun map(update: Update, networkState: NetworkState): UpdateItemState {
        val state = UpdateOperationState.from(updaterController, update)
        val canStreamUpdate = InstallUtils.canStreamUpdate(update, streamUpdatesEnabled)

        val fileSize = Formatter.formatShortFileSize(context, update.fileSize)
        val downloadPercent = update.progress.toFloat()
        val installPercent = update.installProgress.toFloat()
        // A streamed update is still being downloaded while it installs
        val needsNetwork = state.isDownloading || state.isDownloadPaused ||
                (state.isInstalling && update.isAvailableOnline && !state.isFullyDownloaded)
        val holdReason = when {
            needsNetwork && !networkState.isOnline ->
                context.getString(R.string.check_your_internet_connection)

            state.phase == UpdateOperationPhase.DOWNLOAD_ERROR ->
                context.getString(R.string.download_paused_error_notification)

            else -> null
        }

        val progress = when {
            // Always a caption, or the text below would move once the download starts
            state.isVerifying ||
                    (state.isDownloading && update.status == UpdateStatus.STARTING) ->
                ProgressState.Indeterminate(caption = fileSize)

            state.isFinalizing -> ProgressState.Indeterminate(
                caption = context.getString(R.string.finalizing_package),
            )

            state.isDownloading || state.isDownloadPaused -> progress(
                percent = downloadPercent,
                caption = listOfNotNull(
                    context.getString(
                        R.string.list_download_progress_newer,
                        formatPercent(downloadPercent),
                        fileSize,
                    ),
                    update.eta.takeIf { state.isDownloading && it > 0 }
                        ?.let { StringUtil.formatETA(context, it * 1000).toString() },
                ).joinToString(CAPTION_SEPARATOR),
                isMoving = state.isDownloading,
                holdReason = holdReason,
            )

            state.isInstalling -> progress(
                percent = installPercent,
                caption = formatPercent(installPercent),
                isMoving = state.phase != UpdateOperationPhase.INSTALLATION_SUSPENDED,
                holdReason = holdReason,
            )

            else -> null
        }

        val buttonActions = when (state.phase) {
            UpdateOperationPhase.DOWNLOADING -> ActionButtons(
                primary = action(UpdateActionType.PAUSE_DOWNLOAD),
                secondary = action(UpdateActionType.CANCEL_DOWNLOAD),
            )

            UpdateOperationPhase.DOWNLOAD_PAUSED,
            UpdateOperationPhase.DOWNLOAD_ERROR -> ActionButtons(
                primary = action(
                    type = UpdateActionType.RESUME_DOWNLOAD,
                    enabled = networkState.isOnline,
                ),
                secondary = action(UpdateActionType.CANCEL_DOWNLOAD),
            )

            UpdateOperationPhase.VERIFYING -> ActionButtons(
                primary = action(
                    type = UpdateActionType.START_INSTALL,
                    enabled = false,
                ),
            )

            UpdateOperationPhase.VERIFIED -> ActionButtons(
                primary = when {
                    state.requiresManualInstall -> action(
                        type = UpdateActionType.OPEN_GUIDE,
                    )

                    state.canInstall -> action(
                        type = UpdateActionType.START_INSTALL,
                        enabled = !state.isBusy,
                    )

                    state.canDelete -> action(
                        type = UpdateActionType.DELETE,
                        enabled = !state.isBusy,
                    )

                    else -> action(
                        type = UpdateActionType.SHOW_INFO,
                        enabled = !state.isBusy,
                    )
                },
            )

            UpdateOperationPhase.INSTALLING_RECOVERY -> ActionButtons(
                primary = action(UpdateActionType.CANCEL_INSTALL),
            )

            UpdateOperationPhase.INSTALLING,
            UpdateOperationPhase.FINALIZING -> ActionButtons(
                primary = action(UpdateActionType.PAUSE_INSTALL),
                secondary = action(UpdateActionType.CANCEL_INSTALL),
            )

            UpdateOperationPhase.INSTALLATION_SUSPENDED -> ActionButtons(
                primary = action(UpdateActionType.RESUME_INSTALL),
                secondary = action(UpdateActionType.CANCEL_INSTALL),
            )

            UpdateOperationPhase.WAITING_FOR_REBOOT -> ActionButtons(
                primary = action(UpdateActionType.REBOOT),
            )

            else -> ActionButtons(
                primary = when {
                    state.requiresManualInstall -> action(
                        type = UpdateActionType.OPEN_GUIDE,
                    )

                    !state.canInstall -> action(
                        type = UpdateActionType.SHOW_INFO,
                        enabled = !state.isBusy,
                    )

                    canStreamUpdate -> action(
                        type = UpdateActionType.START_INSTALL,
                        enabled = networkState.isOnline && !state.isBusy,
                    )

                    else -> action(
                        type = UpdateActionType.START_DOWNLOAD,
                        enabled = networkState.isOnline && update.downloadUrl != null,
                    )
                },
            )
        }
        val actions = UpdateActions(
            primary = buttonActions.primary,
            secondary = buttonActions.secondary,
            overflow = buildList {
                if (state.canExport) {
                    add(action(UpdateActionType.EXPORT, enabled = !state.isBusy))
                }
                if (state.canDelete) {
                    add(action(type = UpdateActionType.DELETE, enabled = !state.isBusy))
                }
                if (update.downloadUrl != null) {
                    add(action(UpdateActionType.VIEW_DOWNLOADS))
                }
            },
        )

        return UpdateItemState(
            downloadId = update.downloadId,
            isLocal = state.isFullyDownloaded,
            buildDate = StringUtil.formatBuildDate(context, update.timestamp),
            buildVersion = context.getString(
                R.string.list_build_version,
                update.version,
            ),
            status = state.titleRes?.let { context.getString(it) } ?: "",
            fileSize = fileSize,
            androidUpdateInfo = when {
                update.osSdkLevel > DeviceInfoUtils.sdkLevel ->
                    context.getString(R.string.list_major_android_upgrade)
                update.osSdkLevel == DeviceInfoUtils.sdkLevel ->
                    context.getString(
                        R.string.header_android_version,
                        Build.VERSION.RELEASE_OR_PREVIEW_DISPLAY,
                    )
                else -> ""
            },
            securityUpdate = update.osPatchLevel?.let {
                StringUtil.formatSecurityPatch(context, it)
            } ?: "",
            installNote = when (state.installBlockedReason) {
                InstallUtils.BlockedReason.DOWNGRADE -> R.string.list_downgrade_blocked
                InstallUtils.BlockedReason.VERSION_UNSUPPORTED -> R.string.list_major_upgrade_recovery_install
                InstallUtils.BlockedReason.NONE -> R.string.list_full_install
            },
            progress = progress,
            actions = actions,
        )
    }

    private fun progress(
        percent: Float,
        caption: String,
        isMoving: Boolean,
        holdReason: String?,
    ) = ProgressState.Determinate(
        percent = percent,
        caption = if (holdReason != null) {
            formatPercent(percent) + CAPTION_SEPARATOR + holdReason
        } else {
            caption
        },
        isMoving = isMoving && holdReason == null,
        isOnHold = holdReason != null,
    )

    private fun formatPercent(percent: Float): String =
        NumberFormat.getPercentInstance(StringUtil.getCurrentLocale(context))
            .format(percent / 100.0)

    private data class ActionButtons(
        val primary: UpdateAction,
        val secondary: UpdateAction? = null,
    )

    private fun action(
        type: UpdateActionType,
        enabled: Boolean = true,
    ) = UpdateAction(
        type = type,
        enabled = enabled,
    )
}

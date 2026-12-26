/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.updater.updates.state

import androidx.annotation.StringRes
import org.lineageos.updater.updates.action.UpdateActions

data class UpdateItemState(
    val downloadId: String,
    val isLocal: Boolean,

    val buildDate: String,
    val buildVersion: String,
    val status: String,

    val fileSize: String,
    val androidUpdateInfo: String,
    val securityUpdate: String,
    @param:StringRes val installNote: Int,

    val progress: ProgressState?,
    val actions: UpdateActions,
)

sealed interface ProgressState {
    /** Shown below the progress. */
    val caption: String

    data class Determinate(
        val percent: Float,
        override val caption: String,
        val isMoving: Boolean,
        /** Whether [caption] says what the update waits for. */
        val isOnHold: Boolean = false,
    ) : ProgressState

    data class Indeterminate(override val caption: String) : ProgressState
}

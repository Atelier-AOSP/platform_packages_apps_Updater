/*
 * SPDX-FileCopyrightText: The Atelier Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.updater.ui

/** How to use the space of a window. All sizes are in dp, and those of GLIF Expressive. */
data class ScreenLayout(
    /** Whether the headline is beside the rest instead of above it. */
    val hasTwoPanes: Boolean,
    val margin: Int,
    /** Between the panes. */
    val gap: Int,
    /** Whether the headline has to be smaller. */
    val isShort: Boolean,
) {
    companion object {
        fun of(width: Int, height: Int) =
            ScreenLayout(
                hasTwoPanes =
                    when {
                        width < 600 -> false
                        height < 900 -> true
                        width < 840 -> false
                        height < 1200 -> true
                        else -> width >= 1200
                    },
                margin =
                    when {
                        width >= 840 && height >= 480 -> 48
                        width >= 600 && height >= 900 -> 72
                        else -> 24
                    },
                gap = if (width >= 840 && height >= 480) 72 else 24,
                isShort = height < 480,
            )
    }
}

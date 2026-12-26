/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package org.lineageos.updater.ui

import android.content.Intent
import android.text.format.DateFormat
import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.android.settingslib.spa.debug.UiModePreviews
import com.android.settingslib.spa.framework.theme.SettingsTheme
import org.lineageos.updater.R
import org.lineageos.updater.data.ChangelogState
import org.lineageos.updater.deviceinfo.DeviceInfoUtils
import org.lineageos.updater.updates.action.UpdateAction
import org.lineageos.updater.updates.action.UpdateActionType
import org.lineageos.updater.updates.state.ProgressState
import org.lineageos.updater.updates.state.UpdateItemState
import org.lineageos.updater.util.StringUtil
import java.util.Date

private val IconSize = 48.dp
private val SectionSpacing = 24.dp
private val ButtonHeight = 56.dp
private val ButtonPadding = 16.dp
/** How much wider buttons are than text on each side. */
private val ButtonOverhang = 4.dp
/** Per second, as in the Google Play system update screen. The one of GMS stands still. */
private val WaveSpeed = 30.dp

@Composable
fun SystemUpdateScreen(
    headline: String,
    supportingText: String?,
    supportingTextIsError: Boolean = false,
    isBusy: Boolean,
    canCheckForUpdates: Boolean,
    showDeviceInfo: Boolean,
    lastCheckedTimestamp: Long,
    onBackClick: () -> Unit,
    onCheckClick: () -> Unit,
    onLocalUpdateClick: () -> Unit,
    onPreferencesClick: () -> Unit,
    modifier: Modifier = Modifier,
    updateItem: UpdateItemState? = null,
    changelogState: ChangelogState = ChangelogState.Idle,
    onUpdateAction: (UpdateAction) -> Unit = {},
) {
    // The button at the bottom only offers a check while no update is displayed.
    val showCheckButton = !isBusy && updateItem == null
    val window = LocalWindowInfo.current.containerSize
    val layout = with(LocalDensity.current) {
        ScreenLayout.of(window.width.toDp().value.toInt(), window.height.toDp().value.toInt())
    }
    val margin = layout.margin.dp

    @Composable
    fun Content(
        padding: PaddingValues,
        modifier: Modifier,
        header: @Composable () -> Unit = {},
    ) {
        if (isBusy) {
            Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                UpdateCheckAnimation()
            }
            return
        }

        val scroll = rememberScrollState()
        // The headline has to be visible when it changes
        LaunchedEffect(headline) { scroll.scrollTo(0) }
        Column(
            modifier
                .fillMaxWidth()
                .verticalScroll(scroll)
                .padding(padding)
        ) {
            header()
            Column(
                modifier = Modifier.padding(bottom = SectionSpacing),
                verticalArrangement = Arrangement.spacedBy(SectionSpacing),
            ) {
                supportingText?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (supportingTextIsError) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        // Different ones share a headline
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                if (showDeviceInfo) DeviceInfoText()
                if (lastCheckedTimestamp > 0) LastCheckedText(lastCheckedTimestamp)
                updateItem?.let { UpdateDetails(it, changelogState) }
            }
        }
    }

    @Composable
    fun Buttons(sides: PaddingValues) {
        if (showCheckButton) {
            CheckForUpdateButton(
                enabled = canCheckForUpdates,
                onClick = onCheckClick,
                sides = sides,
            )
        } else if (!isBusy && updateItem != null) {
            UpdateActionButtons(
                item = updateItem,
                onAction = onUpdateAction,
                sides = sides,
            )
        }
    }

    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.safeDrawingPadding()) {
            SystemUpdateTopBar(
                layout = layout,
                onBackClick = onBackClick,
                showCheckAction = !showCheckButton,
                canCheckForUpdates = canCheckForUpdates,
                onCheckClick = onCheckClick,
                onLocalUpdateClick = onLocalUpdateClick,
                onPreferencesClick = onPreferencesClick,
                updateOverflowActions = updateItem?.actions?.overflow ?: emptyList(),
                onUpdateAction = onUpdateAction,
            )
            if (layout.hasTwoPanes) {
                val gap = layout.gap.dp / 2
                Row {
                    Column(
                        Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(start = margin, end = gap)
                    ) {
                        ScreenHeader(headline, layout)
                    }
                    Column(Modifier.weight(1f)) {
                        Content(
                            // As far down as the headline
                            padding = PaddingValues(start = gap, top = 16.dp, end = margin),
                            modifier = Modifier.weight(1f),
                        )
                        Buttons(PaddingValues(start = gap, end = margin))
                    }
                }
            } else {
                val sides = PaddingValues(horizontal = margin)
                if (isBusy) ScreenHeader(headline, layout, Modifier.padding(sides))
                Content(sides, Modifier.weight(1f)) {
                    ScreenHeader(headline, layout)
                    // Text keeps more distance from the headline than progress does
                    if (updateItem?.progress == null) Spacer(Modifier.height(8.dp))
                }
                Buttons(sides)
            }
        }
    }
}

@Composable
private fun UpdateDetails(item: UpdateItemState, changelogState: ChangelogState) {
    item.progress?.let { UpdateProgress(it) }

    val showsInstallInfo = item.progress == null &&
            item.actions.primary.type in setOf(
        UpdateActionType.START_DOWNLOAD,
        UpdateActionType.START_INSTALL,
    )
    // The rest was there before installing
    if (item.progress == null) {
        Column {
            Text(
                text = "${item.buildVersion} - ${item.buildDate}",
                style = MaterialTheme.typography.titleMedium,
                fontFamily = TitleMediumEmphasizedFontFamily,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (showsInstallInfo) {
                if (item.securityUpdate.isNotEmpty()) {
                    InfoLine(stringResource(R.string.list_security_update, item.securityUpdate))
                }
                if (item.fileSize.isNotEmpty()) {
                    InfoLine(stringResource(R.string.list_update_size, item.fileSize))
                }
            }
        }
    }

    when (changelogState) {
        ChangelogState.Idle -> Unit
        ChangelogState.Loading -> Text(
            text = stringResource(R.string.changelog_loading),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ChangelogState.Error -> Text(
            text = stringResource(R.string.changelog_failed),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
        is ChangelogState.Loaded -> if (changelogState.markdown.isEmpty()) {
            Text(
                text = stringResource(R.string.changelog_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            MarkdownText(markdown = changelogState.markdown)
        }
    }

    if (showsInstallInfo) {
        Row {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.metered_warning_footnote),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
}

@Composable
private fun UpdateProgress(progress: ProgressState) {
    val isOnHold = progress is ProgressState.Determinate && progress.isOnHold

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(23.dp),
    ) {
        when (progress) {
            is ProgressState.Determinate -> LinearWavyProgressIndicator(
                progress = { progress.percent / 100f },
                modifier = Modifier.fillMaxWidth(),
                // Flat at both ends, and while nothing moves
                amplitude = { if (progress.isMoving && it > 0.1f && it < 0.9f) 1f else 0f },
                waveSpeed = WaveSpeed,
            )

            is ProgressState.Indeterminate -> LinearWavyProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                wavelength = 30.dp,
                waveSpeed = WaveSpeed,
            )
        }
        Text(
            text = progress.caption,
            style = MaterialTheme.typography.labelLarge,
            color = if (isOnHold) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            textAlign = TextAlign.Center,
            // Reads out the reason, but not every percent
            modifier = if (isOnHold) {
                Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            } else {
                Modifier
            },
        )
    }
}

@Composable
private fun UpdateActionButtons(
    item: UpdateItemState,
    onAction: (UpdateAction) -> Unit,
    sides: PaddingValues,
) {
    val context = LocalContext.current
    val primary = item.actions.primary
    val primaryLabel = when (primary.type) {
        UpdateActionType.START_DOWNLOAD -> stringResource(R.string.action_download_install)
        else -> primary.type.title(context)
    }

    val buttons = listOfNotNull(
        item.actions.secondary?.let { it to it.type.title(context) },
        primary to primaryLabel,
    )
    val style = MaterialTheme.typography.titleMedium

    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .buttonPadding(sides)
    ) {
        val spacing = 8.dp
        val measurer = rememberTextMeasurer()
        val textWidth = with(LocalDensity.current) {
            buttons.maxOf { (_, label) ->
                measurer.measure(label, style, maxLines = 1).size.width
            }.toDp()
        }
        val fits = textWidth <= (maxWidth - spacing) / 2 - ButtonPadding * 2

        if (buttons.size == 1 || fits) {
            Row(horizontalArrangement = Arrangement.spacedBy(spacing)) {
                buttons.forEach { (action, label) ->
                    ActionButton(
                        label = label,
                        action = action,
                        isPrimary = action == primary,
                        onClick = { onAction(action) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
                // The primary one comes first when reading from the top
                buttons.reversed().forEach { (action, label) ->
                    ActionButton(
                        label = label,
                        action = action,
                        isPrimary = action == primary,
                        onClick = { onAction(action) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun Modifier.buttonPadding(sides: PaddingValues): Modifier {
    val direction = LocalLayoutDirection.current
    return padding(
        start = sides.calculateStartPadding(direction) - ButtonOverhang,
        top = 16.dp,
        end = sides.calculateEndPadding(direction) - ButtonOverhang,
        bottom = 8.dp,
    )
}

@Composable
private fun ActionButton(
    label: String,
    action: UpdateAction,
    isPrimary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val buttonModifier = modifier.heightIn(min = ButtonHeight)
    val padding = PaddingValues(horizontal = ButtonPadding, vertical = 8.dp)
    val content: @Composable RowScope.() -> Unit = {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
    }

    when {
        !isPrimary -> OutlinedButton(
            onClick = onClick,
            modifier = buttonModifier,
            enabled = action.enabled,
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.primary,
            ),
            contentPadding = padding,
            content = content,
        )

        // Nothing the user is expected to do
        action.type == UpdateActionType.PAUSE_DOWNLOAD ||
                action.type == UpdateActionType.PAUSE_INSTALL -> FilledTonalButton(
            onClick = onClick,
            modifier = buttonModifier,
            enabled = action.enabled,
            contentPadding = padding,
            content = content,
        )

        else -> Button(
            onClick = onClick,
            modifier = buttonModifier,
            enabled = action.enabled,
            contentPadding = padding,
            content = content,
        )
    }
}

@Composable
private fun ScreenHeader(
    headline: String,
    layout: ScreenLayout,
    modifier: Modifier = Modifier,
) {
    val style = MaterialTheme.typography.displaySmall
    Text(
        text = headline,
        style = if (layout.isShort) style.copy(fontSize = 32.sp, lineHeight = 40.sp) else style,
        fontFamily = DisplaySmallEmphasizedFontFamily,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp)
            .semantics {
                heading()
                // Reads out a change of state
                liveRegion = LiveRegionMode.Polite
            },
    )
}

@Composable
private fun SystemUpdateTopBar(
    layout: ScreenLayout,
    onBackClick: () -> Unit,
    showCheckAction: Boolean,
    canCheckForUpdates: Boolean,
    onCheckClick: () -> Unit,
    onLocalUpdateClick: () -> Unit,
    onPreferencesClick: () -> Unit,
    updateOverflowActions: List<UpdateAction> = emptyList(),
    onUpdateAction: (UpdateAction) -> Unit = {},
) {
    val context = LocalContext.current
    var menuExpanded by remember { mutableStateOf(false) }

    val margin = layout.margin.dp
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = margin, top = 8.dp, end = margin, bottom = 8.dp),
    ) {
        FilledTonalIconButton(
            onClick = onBackClick,
            modifier = Modifier.align(Alignment.CenterStart),
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.action_back),
            )
        }

        // The icon belongs to the headline
        Box(
            modifier = Modifier
                .fillMaxWidth(if (layout.hasTwoPanes) 0.5f else 1f)
                .padding(end = if (layout.hasTwoPanes) layout.gap.dp / 2 else 0.dp)
                .align(Alignment.CenterStart),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = SystemUpdateIcon,
                contentDescription = null,
                modifier = Modifier.size(IconSize),
                tint = MaterialTheme.colorScheme.primary,
            )
        }

        Box(modifier = Modifier.align(Alignment.CenterEnd)) {
            FilledTonalIconButton(
                onClick = { menuExpanded = true },
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            ) {
                Icon(
                    imageVector = Icons.Filled.MoreVert,
                    contentDescription = stringResource(R.string.menu_more_options),
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                // The default blends into the screen in the dark, where shadows don't show
                containerColor = MaterialTheme.colorScheme.surfaceBright,
            ) {
                if (showCheckAction) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.check_for_update)) },
                        enabled = canCheckForUpdates,
                        onClick = {
                            menuExpanded = false
                            onCheckClick()
                        },
                    )
                }
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.local_update_import)) },
                    onClick = {
                        menuExpanded = false
                        onLocalUpdateClick()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.menu_preferences)) },
                    onClick = {
                        menuExpanded = false
                        onPreferencesClick()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.report_issues)) },
                    onClick = {
                        menuExpanded = false
                        val url = context.getString(R.string.report_issue_url)
                        context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
                    },
                )
                updateOverflowActions.forEach { action ->
                    DropdownMenuItem(
                        text = { Text(action.type.title(context)) },
                        enabled = action.enabled,
                        onClick = {
                            menuExpanded = false
                            onUpdateAction(action)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun CheckForUpdateButton(
    enabled: Boolean,
    onClick: () -> Unit,
    sides: PaddingValues,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .buttonPadding(sides)
            .heightIn(min = ButtonHeight),
    ) {
        Text(
            text = stringResource(R.string.check_for_update),
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

@Composable
private fun DeviceInfoText(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val locale = remember(context, configuration.locales) { StringUtil.getCurrentLocale(context) }
    val securityPatch = remember(locale) {
        runCatching {
            StringUtil.formatSecurityPatchFullDate(context, DeviceInfoUtils.buildSecurityPatch)
        }.getOrDefault(DeviceInfoUtils.buildSecurityPatch)
    }

    Column(modifier = modifier) {
        InfoLine(stringResource(R.string.header_lineage_version, DeviceInfoUtils.buildVersion))
        InfoLine(stringResource(R.string.header_android_version_full, DeviceInfoUtils.androidVersion))
        InfoLine(stringResource(R.string.header_security_update_full, securityPatch))
    }
}

@Composable
private fun LastCheckedText(
    timestampMillis: Long,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val dateText = remember(timestampMillis) {
        val date = DateUtils.formatDateTime(
            context,
            timestampMillis,
            DateUtils.FORMAT_SHOW_DATE or
                    DateUtils.FORMAT_ABBREV_MONTH or
                    DateUtils.FORMAT_NO_YEAR,
        )
        val time = DateFormat.getTimeFormat(context).format(Date(timestampMillis))
        "$date ($time)"
    }

    Column(modifier = modifier) {
        InfoLine(stringResource(R.string.header_last_check))
        InfoLine(dateText)
    }
}

@Composable
private fun InfoLine(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurface,
    )
}

@UiModePreviews
@Composable
private fun SystemUpdateScreenUpToDatePreview() {
    SettingsTheme {
        SystemUpdateScreen(
            headline = "Your system is up to date",
            supportingText = null,
            isBusy = false,
            canCheckForUpdates = true,
            showDeviceInfo = false,
            lastCheckedTimestamp = 1_754_000_000_000L,
            onBackClick = {},
            onCheckClick = {},
            onLocalUpdateClick = {},
            onPreferencesClick = {},
        )
    }
}

@UiModePreviews
@Composable
private fun SystemUpdateScreenCheckingPreview() {
    SettingsTheme {
        SystemUpdateScreen(
            headline = "Checking for update…",
            supportingText = null,
            isBusy = true,
            canCheckForUpdates = false,
            showDeviceInfo = false,
            lastCheckedTimestamp = 0L,
            onBackClick = {},
            onCheckClick = {},
            onLocalUpdateClick = {},
            onPreferencesClick = {},
        )
    }
}

package com.example.ui.browser

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import com.example.R
import com.example.downloads.FoxDownloadManager
import com.example.ui.theme.AuroraViolet
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElevatedSlate
import com.example.ui.theme.EmberOrange
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.MidnightSlate
import com.example.ui.theme.ObsidianMidnight
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.tv.TvActionPill
import com.example.ui.tv.TvIconButton
import com.example.viewmodel.DownloadStatus
import com.example.viewmodel.DownloadUiItem
import com.example.viewmodel.PendingDownloadRequest

private enum class DownloadFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    COMPLETED("Completed"),
}

@Composable
fun DownloadsPanelContent(
    downloads: List<DownloadUiItem>,
    threadCount: Int,
    isAbdmInstalled: Boolean,
    onStartManualDownload: (String) -> Unit,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onOpenFile: (DownloadUiItem) -> Unit,
    onSendToAbdm: (DownloadUiItem) -> Unit,
    onDelete: (DownloadUiItem) -> Unit,
    onClearCompleted: () -> Unit,
    onShowStatus: (String) -> Unit,
) {
    val context = LocalContext.current
    var urlInput by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(DownloadFilter.ALL) }
    val keyboardController = LocalSoftwareKeyboardController.current

    val filtered = remember(downloads, filter) {
        when (filter) {
            DownloadFilter.ALL -> downloads
            DownloadFilter.ACTIVE -> downloads.filter {
                it.status == DownloadStatus.DOWNLOADING ||
                    it.status == DownloadStatus.QUEUED ||
                    it.status == DownloadStatus.PAUSED
            }
            DownloadFilter.COMPLETED -> downloads.filter {
                it.status == DownloadStatus.COMPLETED || it.status == DownloadStatus.SENT_TO_ABDM
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("downloads_panel_list"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Filter row + Clear completed
        item(key = "downloads_filter_row") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DownloadFilter.entries.forEach { tab ->
                    TvActionPill(
                        label = tab.label,
                        selected = filter == tab,
                        onClick = { filter = tab },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (downloads.any {
                        it.status == DownloadStatus.COMPLETED ||
                            it.status == DownloadStatus.FAILED ||
                            it.status == DownloadStatus.SENT_TO_ABDM
                    }
                ) {
                    TvIconButton(
                        icon = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.downloads_clear_completed),
                        onClick = onClearCompleted,
                        size = 42.dp,
                        focusColor = CrimsonAlert,
                        modifier = Modifier.testTag("downloads_clear_completed_btn"),
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item(key = "downloads_empty_state") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp, horizontal = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier.size(38.dp),
                    )
                    Text(
                        text = stringResource(R.string.downloads_empty_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.downloads_empty_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                    )
                }
            }
        } else {
            items(filtered, key = { "dl_${it.id}" }) { item ->
                DownloadItemCard(
                    item = item,
                    isAbdmInstalled = isAbdmInstalled,
                    onPause = { onPause(item.id) },
                    onResume = { onResume(item.id) },
                    onOpen = { onOpenFile(item) },
                    onSendToAbdm = { onSendToAbdm(item) },
                    onDelete = { onDelete(item) },
                )
            }
        }

        // Manual direct URL turbo downloader box (placed below downloaded/downloading files)
        item(key = "downloads_manual_input") {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ElevatedSlate,
                border = BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ObsidianMidnight.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                            .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = null,
                            tint = EmberOrange,
                            modifier = Modifier.size(18.dp),
                        )
                        BasicTextField(
                            value = urlInput,
                            onValueChange = { urlInput = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                            cursorBrush = SolidColor(EmberOrange),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Go,
                            ),
                            keyboardActions = KeyboardActions(
                                onGo = {
                                    keyboardController?.hide()
                                    if (urlInput.isNotBlank()) {
                                        onStartManualDownload(urlInput)
                                        urlInput = ""
                                    }
                                },
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("download_url_input"),
                            decorationBox = { inner ->
                                Box {
                                    if (urlInput.isEmpty()) {
                                        Text(
                                            text = stringResource(R.string.downloads_add_url_hint),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    inner()
                                }
                            },
                        )
                        if (urlInput.isNotEmpty()) {
                            TvIconButton(
                                icon = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.downloads_clear_link),
                                onClick = { urlInput = "" },
                                size = 38.dp,
                                focusColor = TextSecondary,
                                modifier = Modifier.testTag("download_clear_url_button"),
                            )
                        }
                        TvIconButton(
                            icon = Icons.Rounded.ContentPaste,
                            contentDescription = stringResource(R.string.downloads_paste_link),
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                val clipText = clipboard?.primaryClip
                                    ?.takeIf { it.itemCount > 0 }
                                    ?.getItemAt(0)
                                    ?.coerceToText(context)
                                    ?.toString()
                                    ?.trim()
                                    .orEmpty()
                                if (clipText.isNotEmpty()) {
                                    urlInput = clipText
                                    onShowStatus("Link pasted from clipboard")
                                } else {
                                    onShowStatus("Clipboard is empty")
                                }
                            },
                            size = 38.dp,
                            focusColor = EmberOrange,
                            modifier = Modifier.testTag("download_paste_url_button"),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TvActionPill(
                            label = "${stringResource(R.string.downloads_start_button)} (${threadCount}x)",
                            icon = Icons.Rounded.Bolt,
                            selected = urlInput.isNotBlank(),
                            onClick = {
                                keyboardController?.hide()
                                if (urlInput.isNotBlank()) {
                                    onStartManualDownload(urlInput)
                                    urlInput = ""
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("download_start_url_button"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DownloadItemCard(
    item: DownloadUiItem,
    isAbdmInstalled: Boolean,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onOpen: () -> Unit,
    onSendToAbdm: () -> Unit,
    onDelete: () -> Unit,
) {
    val statusColor = when (item.status) {
        DownloadStatus.COMPLETED -> EmeraldSafe
        DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> EmberOrange
        DownloadStatus.PAUSED -> SolarAmber
        DownloadStatus.FAILED -> CrimsonAlert
        DownloadStatus.SENT_TO_ABDM -> AuroraViolet
    }

    val statusSummary = buildString {
        append(item.status.label)
        if (item.status == DownloadStatus.DOWNLOADING && item.partCount > 1) {
            append(" • ${item.partCount} parts")
        }
        val speed = FoxDownloadManager.formatSpeed(item.speedBytesPerSec)
        if (item.status == DownloadStatus.DOWNLOADING && speed.isNotEmpty()) {
            append(" • $speed")
        }
        if (item.totalBytes > 0L) {
            append(" • ${FoxDownloadManager.formatBytes(item.downloadedBytes)} / ${FoxDownloadManager.formatBytes(item.totalBytes)}")
        } else if (item.downloadedBytes > 0L) {
            append(" • ${FoxDownloadManager.formatBytes(item.downloadedBytes)}")
        }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ElevatedSlate.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("download_card_${item.id}"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = when (item.status) {
                        DownloadStatus.COMPLETED -> Icons.Rounded.CheckCircle
                        DownloadStatus.FAILED -> Icons.Rounded.ErrorOutline
                        DownloadStatus.SENT_TO_ABDM -> Icons.Rounded.OpenInNew
                        else -> Icons.Rounded.Download
                    },
                    contentDescription = null,
                    tint = statusColor,
                    modifier = Modifier.size(20.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.fileName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = item.errorMessage?.takeIf { item.status == DownloadStatus.FAILED }
                            ?: statusSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (item.status == DownloadStatus.FAILED) CrimsonAlert else TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (item.status == DownloadStatus.DOWNLOADING || item.status == DownloadStatus.PAUSED || item.status == DownloadStatus.QUEUED) {
                if (item.totalBytes > 0L) {
                    LinearProgressIndicator(
                        progress = { item.progressFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp),
                        color = statusColor,
                        trackColor = ObsidianMidnight,
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp),
                        color = statusColor,
                        trackColor = ObsidianMidnight,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                when (item.status) {
                    DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> {
                        TvActionPill(
                            label = stringResource(R.string.download_pause),
                            icon = Icons.Rounded.Pause,
                            onClick = onPause,
                            focusColor = SolarAmber,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    DownloadStatus.PAUSED -> {
                        TvActionPill(
                            label = stringResource(R.string.download_resume),
                            icon = Icons.Rounded.PlayArrow,
                            onClick = onResume,
                            selected = true,
                            focusColor = EmberOrange,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    DownloadStatus.FAILED -> {
                        TvActionPill(
                            label = stringResource(R.string.download_retry),
                            icon = Icons.Rounded.Refresh,
                            onClick = onResume,
                            focusColor = EmberOrange,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    DownloadStatus.COMPLETED -> {
                        TvActionPill(
                            label = stringResource(R.string.download_open_file),
                            icon = Icons.Rounded.FolderOpen,
                            selected = true,
                            onClick = onOpen,
                            focusColor = EmeraldSafe,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    DownloadStatus.SENT_TO_ABDM -> {
                        TvActionPill(
                            label = "Re-send ABDM",
                            icon = Icons.Rounded.OpenInNew,
                            onClick = onSendToAbdm,
                            focusColor = AuroraViolet,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                if (item.status != DownloadStatus.COMPLETED && item.status != DownloadStatus.SENT_TO_ABDM && isAbdmInstalled) {
                    TvIconButton(
                        icon = Icons.Rounded.OpenInNew,
                        contentDescription = stringResource(R.string.download_prompt_abdm),
                        onClick = onSendToAbdm,
                        size = 42.dp,
                        focusColor = AuroraViolet,
                    )
                }

                TvIconButton(
                    icon = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete ${item.fileName}",
                    onClick = onDelete,
                    size = 42.dp,
                    focusColor = CrimsonAlert,
                )
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun DownloadPromptDialog(
    request: PendingDownloadRequest,
    threadCount: Int,
    isAbdmInstalled: Boolean,
    onDownloadBuiltIn: () -> Unit,
    onSendToAbdm: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val builtInFocusRequester = remember { FocusRequester() }
    val abdmFocusRequester = remember { FocusRequester() }
    val cancelFocusRequester = remember { FocusRequester() }
    var hasFocusInside by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
        ),
    ) {
        LaunchedEffect(request) {
            withFrameNanos { }
            runCatching { builtInFocusRequester.requestFocus() }
            delay(120L)
            if (!hasFocusInside) {
                runCatching { builtInFocusRequester.requestFocus() }
            }
        }

        Surface(
            modifier = modifier
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .widthIn(min = 310.dp, max = 500.dp)
                .fillMaxWidth(0.9f)
                .testTag("download_prompt_dialog")
                .onFocusChanged { hasFocusInside = it.hasFocus }
                .focusProperties {
                    exit = { FocusRequester.Cancel }
                }
                .focusGroup()
                .onPreviewKeyEvent { keyEvent ->
                    if (keyEvent.key == Key.Back || keyEvent.key == Key.Escape) {
                        if (keyEvent.type == KeyEventType.KeyUp) {
                            onCancel()
                        }
                        return@onPreviewKeyEvent true
                    }
                    if (!hasFocusInside && keyEvent.type == KeyEventType.KeyDown) {
                        val isDpad = keyEvent.key == Key.DirectionUp ||
                            keyEvent.key == Key.DirectionDown ||
                            keyEvent.key == Key.DirectionLeft ||
                            keyEvent.key == Key.DirectionRight
                        if (isDpad) {
                            runCatching { builtInFocusRequester.requestFocus() }
                            return@onPreviewKeyEvent true
                        }
                    }
                    false
                },
            shape = RoundedCornerShape(24.dp),
            color = MidnightSlate,
            border = BorderStroke(1.5.dp, EmberOrange.copy(alpha = 0.65f)),
            shadowElevation = 24.dp,
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .background(EmberOrange.copy(alpha = 0.16f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            tint = EmberOrange,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.download_prompt_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                        )
                        Text(
                            text = "${FoxDownloadManager.formatBytes(request.contentLength)} • ${request.mimeType}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ElevatedSlate,
                    border = BorderStroke(1.dp, BorderSubtle),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = request.fileName,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = request.url,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TvActionPill(
                        label = "${stringResource(R.string.download_prompt_turbo)} (${threadCount} Parts)",
                        icon = Icons.Rounded.Bolt,
                        selected = true,
                        focusColor = EmberOrange,
                        onClick = onDownloadBuiltIn,
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(builtInFocusRequester)
                            .focusProperties {
                                up = builtInFocusRequester
                                down = abdmFocusRequester
                                left = FocusRequester.Cancel
                                right = FocusRequester.Cancel
                            }
                            .testTag("download_prompt_builtin_btn"),
                    )
                    TvActionPill(
                        label = if (isAbdmInstalled) {
                            stringResource(R.string.download_prompt_abdm)
                        } else {
                            "${stringResource(R.string.download_prompt_abdm)} (Not Detected)"
                        },
                        icon = Icons.Rounded.OpenInNew,
                        focusColor = AuroraViolet,
                        onClick = onSendToAbdm,
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(abdmFocusRequester)
                            .focusProperties {
                                up = builtInFocusRequester
                                down = cancelFocusRequester
                                left = FocusRequester.Cancel
                                right = FocusRequester.Cancel
                            }
                            .testTag("download_prompt_abdm_btn"),
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    TvActionPill(
                        label = stringResource(R.string.extension_prompt_cancel),
                        onClick = onCancel,
                        focusColor = TextSecondary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(cancelFocusRequester)
                            .focusProperties {
                                up = abdmFocusRequester
                                down = cancelFocusRequester
                                left = FocusRequester.Cancel
                                right = FocusRequester.Cancel
                            }
                            .testTag("download_prompt_cancel_btn"),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun DownloadDeleteConfirmDialog(
    item: DownloadUiItem,
    onDeleteHistoryOnly: () -> Unit,
    onDeletePermanent: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val historyOnlyFocusRequester = remember { FocusRequester() }
    val permanentFocusRequester = remember { FocusRequester() }
    val cancelFocusRequester = remember { FocusRequester() }
    var hasFocusInside by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
        ),
    ) {
        LaunchedEffect(item.id) {
            withFrameNanos { }
            runCatching { historyOnlyFocusRequester.requestFocus() }
            delay(120L)
            if (!hasFocusInside) {
                runCatching { historyOnlyFocusRequester.requestFocus() }
            }
        }

        Surface(
            modifier = modifier
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .widthIn(min = 300.dp, max = 460.dp)
                .fillMaxWidth(0.9f)
                .testTag("download_delete_dialog")
                .onFocusChanged { hasFocusInside = it.hasFocus }
                .focusProperties {
                    exit = { FocusRequester.Cancel }
                }
                .focusGroup()
                .onPreviewKeyEvent { keyEvent ->
                    if (keyEvent.key == Key.Back || keyEvent.key == Key.Escape) {
                        if (keyEvent.type == KeyEventType.KeyUp) {
                            onCancel()
                        }
                        return@onPreviewKeyEvent true
                    }
                    if (!hasFocusInside && keyEvent.type == KeyEventType.KeyDown) {
                        val isDpad = keyEvent.key == Key.DirectionUp ||
                            keyEvent.key == Key.DirectionDown ||
                            keyEvent.key == Key.DirectionLeft ||
                            keyEvent.key == Key.DirectionRight
                        if (isDpad) {
                            runCatching { historyOnlyFocusRequester.requestFocus() }
                            return@onPreviewKeyEvent true
                        }
                    }
                    false
                },
            shape = RoundedCornerShape(24.dp),
            color = MidnightSlate,
            border = BorderStroke(1.5.dp, CrimsonAlert.copy(alpha = 0.6f)),
            shadowElevation = 24.dp,
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .background(CrimsonAlert.copy(alpha = 0.16f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = CrimsonAlert,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.download_delete_dialog_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                        )
                        Text(
                            text = item.fileName,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TvActionPill(
                        label = stringResource(R.string.download_delete_history_btn),
                        selected = true,
                        focusColor = EmberOrange,
                        onClick = onDeleteHistoryOnly,
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(historyOnlyFocusRequester)
                            .focusProperties {
                                up = historyOnlyFocusRequester
                                down = permanentFocusRequester
                                left = FocusRequester.Cancel
                                right = FocusRequester.Cancel
                            }
                            .testTag("download_delete_history_btn"),
                    )
                    TvActionPill(
                        label = stringResource(R.string.download_delete_permanent_btn),
                        icon = Icons.Rounded.DeleteOutline,
                        focusColor = CrimsonAlert,
                        onClick = onDeletePermanent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(permanentFocusRequester)
                            .focusProperties {
                                up = historyOnlyFocusRequester
                                down = cancelFocusRequester
                                left = FocusRequester.Cancel
                                right = FocusRequester.Cancel
                            }
                            .testTag("download_delete_permanent_btn"),
                    )
                    TvActionPill(
                        label = stringResource(R.string.extension_prompt_cancel),
                        focusColor = TextSecondary,
                        onClick = onCancel,
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(cancelFocusRequester)
                            .focusProperties {
                                up = permanentFocusRequester
                                down = cancelFocusRequester
                                left = FocusRequester.Cancel
                                right = FocusRequester.Cancel
                            }
                            .testTag("download_delete_cancel_btn"),
                    )
                }
            }
        }
    }
}

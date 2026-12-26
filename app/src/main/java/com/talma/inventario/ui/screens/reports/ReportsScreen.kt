package com.talma.inventario.ui.screens.reports

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.talma.inventario.TalmaApp
import com.talma.inventario.domain.model.Inventory
import com.talma.inventario.domain.util.DateTimeUtils
import com.talma.inventario.pdf.GeneratedReport
import com.talma.inventario.pdf.ReportFormat
import com.talma.inventario.ui.navigation.AirlineBadge
import com.talma.inventario.ui.navigation.MainTab
import com.talma.inventario.ui.navigation.TalmaBottomBar
import com.talma.inventario.ui.navigation.TalmaLogoBadge
import com.talma.inventario.ui.navigation.TalmaTopBar
import com.talma.inventario.ui.navigation.formatFileSize
import com.talma.inventario.ui.navigation.launchShareChooser
import com.talma.inventario.ui.navigation.responsiveContent
import com.talma.inventario.ui.navigation.responsiveHorizontalPadding
import com.talma.inventario.ui.settings.LocalDisplaySettings
import com.talma.inventario.ui.settings.S
import com.talma.inventario.ui.theme.TalmaColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ReportsScreen(
    onSelectTab: (MainTab) -> Unit,
    onPreviewReport: (GeneratedReport) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    val app = remember(context) { context.applicationContext as TalmaApp }
    val repository = app.repository
    val reportExporter = app.reportExporter
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val strings = S
    val display = LocalDisplaySettings.current
    val hPad = responsiveHorizontalPadding()
    val vGap = if (display.compactDensity) 8.dp else 12.dp
    val cardPad = if (display.compactDensity) 9.dp else 12.dp

    val inventories by repository.observeAllInventories().collectAsState(initial = emptyList())
    var savedReports by remember { mutableStateOf<List<GeneratedReport>>(emptyList()) }
    var busyKey by remember { mutableStateOf<String?>(null) }
    var reportToDelete by remember { mutableStateOf<GeneratedReport?>(null) }

    suspend fun refreshReports() {
        savedReports = withContext(Dispatchers.IO) {
            runCatching { reportExporter.listSavedReports() }.getOrDefault(emptyList())
        }
    }

    LaunchedEffect(Unit) { refreshReports() }

    val recentInventories = remember(inventories) { inventories.take(4) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TalmaTopBar(
                title = strings.tabReports,
                actions = {
                    IconButton(onClick = { scope.launch { refreshReports() } }) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = strings.retry,
                            tint = Color.White,
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = strings.settings,
                            tint = Color.White,
                        )
                    }
                },
            )
        },
        bottomBar = {
            TalmaBottomBar(
                currentTab = MainTab.REPORTS,
                onSelectTab = onSelectTab,
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier.responsiveContent().fillMaxSize(),
                contentPadding = PaddingValues(horizontal = hPad, vertical = if (display.compactDensity) 10.dp else 14.dp),
                verticalArrangement = Arrangement.spacedBy(vGap),
            ) {
                item {
                    Text(
                        text = strings.quickReportTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = strings.quickReportSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (recentInventories.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .border(1.dp, TalmaColors.divider, RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(20.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = strings.noInventoriesToExport,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                } else {
                    val quickRows = if (display.listColumns == 2) recentInventories.chunked(2) else recentInventories.map { listOf(it) }
                    items(quickRows, key = { row -> "quick_${row.joinToString("_") { it.id }}" }) { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(vGap),
                        ) {
                            row.forEach { inv ->
                                QuickExportCard(
                                    inventory = inv,
                                    busyKey = busyKey,
                                    cardPadding = cardPad,
                                    compact = display.listColumns == 2 || display.compactDensity,
                                    modifier = Modifier.weight(1f),
                                    onExportPdf = {
                                        if (busyKey != null) return@QuickExportCard
                                        busyKey = "pdf_${inv.id}"
                                        scope.launch {
                                            runCatching { reportExporter.exportPdf(inv) }
                                                .onSuccess { report ->
                                                    busyKey = null
                                                    refreshReports()
                                                    onPreviewReport(report)
                                                }
                                                .onFailure {
                                                    busyKey = null
                                                    snackbarHostState.showSnackbar(strings.previewError)
                                                }
                                        }
                                    },
                                    onExportPng = {
                                        if (busyKey != null) return@QuickExportCard
                                        busyKey = "png_${inv.id}"
                                        scope.launch {
                                            runCatching { reportExporter.exportImage(inv) }
                                                .onSuccess { report ->
                                                    busyKey = null
                                                    refreshReports()
                                                    onPreviewReport(report)
                                                }
                                                .onFailure {
                                                    busyKey = null
                                                    snackbarHostState.showSnackbar(strings.previewError)
                                                }
                                        }
                                    },
                                )
                            }
                            if (display.listColumns == 2 && row.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${strings.savedReportsTitle} (${savedReports.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                if (savedReports.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, TalmaColors.divider, RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(vertical = 26.dp, horizontal = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            TalmaLogoBadge(width = 124.dp, height = 48.dp, alpha = 0.85f)
                            Text(
                                text = strings.noSavedReports,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                } else {
                    val reportRows = if (display.listColumns == 2) savedReports.chunked(2) else savedReports.map { listOf(it) }
                    items(reportRows, key = { row -> row.joinToString("_") { it.file.absolutePath } }) { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(vGap),
                        ) {
                            row.forEach { report ->
                                SavedReportCard(
                                    report = report,
                                    cardPadding = cardPad,
                                    compact = display.listColumns == 2 || display.compactDensity,
                                    modifier = Modifier.weight(1f),
                                    onView = { onPreviewReport(report) },
                                    onShare = {
                                        runCatching {
                                            launchShareChooser(context, reportExporter.getShareIntent(report), strings.share)
                                        }.onFailure {
                                            scope.launch { snackbarHostState.showSnackbar(strings.retry) }
                                        }
                                    },
                                    onSaveDownloads = {
                                        scope.launch {
                                            val uri = runCatching { reportExporter.saveToDownloads(report) }.getOrNull()
                                            snackbarHostState.showSnackbar(
                                                if (uri != null) strings.savedInDownloads else strings.errorSavingDownloads,
                                            )
                                        }
                                    },
                                    onDelete = { reportToDelete = report },
                                )
                            }
                            if (display.listColumns == 2 && row.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }

    val deleting = reportToDelete
    if (deleting != null) {
        AlertDialog(
            onDismissRequest = { reportToDelete = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(strings.deleteReportTitle, color = MaterialTheme.colorScheme.onSurface) },
            text = { Text("${deleting.name}\n${strings.deleteReportMsg}", color = MaterialTheme.colorScheme.onSurfaceVariant) },
            dismissButton = {
                TextButton(onClick = { reportToDelete = null }) {
                    Text(strings.cancel, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        reportToDelete = null
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) {
                                runCatching { reportExporter.deleteReport(deleting) }.getOrDefault(false)
                            }
                            if (ok) refreshReports() else snackbarHostState.showSnackbar(strings.retry)
                        }
                    },
                ) {
                    Text(strings.confirmDelete, color = TalmaColors.damageText, fontWeight = FontWeight.SemiBold)
                }
            },
        )
    }
}

@Composable
private fun QuickExportCard(
    inventory: Inventory,
    busyKey: String?,
    cardPadding: androidx.compose.ui.unit.Dp,
    compact: Boolean,
    onExportPdf: () -> Unit,
    onExportPng: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = S
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, TalmaColors.divider),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(cardPadding),
            verticalArrangement = Arrangement.spacedBy(if (compact) 7.dp else 10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AirlineBadge(airline = inventory.airline, compact = true)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = inventory.airline.displayName,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${DateTimeUtils.formatDateTime(inventory.dateTimeMillis)} · ${strings.containersCountShort(inventory.totalCount)}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onExportPdf,
                    enabled = busyKey == null,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f).height(36.dp),
                ) {
                    if (busyKey == "pdf_${inventory.id}") {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.pdfTalma, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                OutlinedButton(
                    onClick = onExportPng,
                    enabled = busyKey == null,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    border = BorderStroke(1.dp, TalmaColors.border),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = TalmaColors.accent,
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f).height(36.dp),
                ) {
                    if (busyKey == "png_${inventory.id}") {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), color = TalmaColors.accent, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.pngImage, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun SavedReportCard(
    report: GeneratedReport,
    cardPadding: androidx.compose.ui.unit.Dp,
    compact: Boolean,
    onView: () -> Unit,
    onShare: () -> Unit,
    onSaveDownloads: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = S
    val isPdf = report.format == ReportFormat.PDF
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, TalmaColors.divider),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(cardPadding),
            verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    color = if (isPdf) TalmaColors.damageBg else MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(6.dp),
                ) {
                    Text(
                        text = report.format.name,
                        color = if (isPdf) TalmaColors.damageText else MaterialTheme.colorScheme.onPrimaryContainer,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = report.name,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.sp),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${formatFileSize(report.sizeBytes)} · ${DateTimeUtils.formatDateTime(report.modifiedAtMillis)}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ReportActionTextButton(strings.view, Icons.Outlined.Visibility, TalmaColors.accent, onView, Modifier.weight(0.9f))
                ReportActionTextButton(strings.share, Icons.Outlined.Share, TalmaColors.accent, onShare, Modifier.weight(1.1f))
                ReportActionTextButton(strings.saveToDownloads, Icons.Outlined.Download, TalmaColors.accent, onSaveDownloads, Modifier.weight(1.25f))
                IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = strings.delete,
                        tint = TalmaColors.damageText,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ReportActionTextButton(
    label: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TextButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
        modifier = modifier,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
        Spacer(modifier = Modifier.width(3.dp))
        Text(label, fontSize = 11.sp, color = tint, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

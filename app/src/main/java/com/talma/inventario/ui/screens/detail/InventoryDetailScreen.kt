package com.talma.inventario.ui.screens.detail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Share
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.talma.inventario.TalmaApp
import com.talma.inventario.domain.model.ContainerItem
import com.talma.inventario.domain.util.DateTimeUtils
import com.talma.inventario.pdf.GeneratedReport
import com.talma.inventario.ui.components.DateTimePickerDialog
import com.talma.inventario.ui.components.PhotoPreviewDialog
import com.talma.inventario.ui.navigation.AirlineBadge
import com.talma.inventario.ui.navigation.ConditionBadge
import com.talma.inventario.ui.navigation.HairlineDivider
import com.talma.inventario.ui.navigation.LocalPhotoThumbnail
import com.talma.inventario.ui.navigation.TalmaTopBar
import com.talma.inventario.ui.navigation.launchShareChooser
import com.talma.inventario.ui.navigation.responsiveContent
import com.talma.inventario.ui.navigation.responsiveHorizontalPadding
import com.talma.inventario.ui.settings.S
import com.talma.inventario.ui.theme.TalmaColors
import kotlinx.coroutines.launch

@Composable
fun InventoryDetailScreen(
    inventoryId: String,
    onNavigateBack: () -> Unit,
    onEditInventory: () -> Unit,
    onAddContainer: () -> Unit,
    onEditContainer: (String) -> Unit,
    onPreviewReport: (GeneratedReport) -> Unit,
) {
    val context = LocalContext.current
    val app = remember(context) { context.applicationContext as TalmaApp }
    val repository = app.repository
    val photoStorage = app.photoStorage
    val reportExporter = app.reportExporter
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val strings = S
    val hPad = responsiveHorizontalPadding()

    val inventory by repository.observeInventory(inventoryId).collectAsState(initial = null)

    var showDatePicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var previewPhoto by remember { mutableStateOf<Pair<String, String>?>(null) }
    var busyAction by remember { mutableStateOf<String?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TalmaTopBar(
                title = strings.detailTitle,
                onNavigateBack = onNavigateBack,
                actions = {
                    if (inventory != null) {
                        IconButton(onClick = onEditInventory) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = strings.edit,
                                tint = Color.White,
                            )
                        }
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = strings.delete,
                                tint = Color.White,
                            )
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        val current = inventory
        if (current == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = TalmaColors.accent, modifier = Modifier.size(28.dp))
            }
            return@Scaffold
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier.responsiveContent().fillMaxSize(),
                contentPadding = PaddingValues(horizontal = hPad, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Header card
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, TalmaColors.divider, RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(11.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            AirlineBadge(airline = current.airline)
                            Text(
                                text = current.airline.displayName,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .border(1.dp, TalmaColors.border, RoundedCornerShape(8.dp))
                                .clickable { showDatePicker = true }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CalendarToday,
                                contentDescription = null,
                                tint = TalmaColors.accent,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = DateTimeUtils.formatDateTime(current.dateTimeMillis),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = strings.change,
                                fontSize = 12.sp,
                                color = TalmaColors.accent,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                            )
                        }

                        if (current.notes.isNotBlank()) {
                            Text(
                                text = current.notes,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            KpiChip(
                                label = strings.kpiTotal,
                                value = "${current.totalCount}",
                                background = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f),
                            )
                            KpiChip(
                                label = strings.kpiGood,
                                value = "${current.goodCount}",
                                background = TalmaColors.goodBg,
                                contentColor = TalmaColors.goodText,
                                modifier = Modifier.weight(1f),
                            )
                            KpiChip(
                                label = strings.kpiDamaged,
                                value = "${current.damagedCount}",
                                background = TalmaColors.damageBg,
                                contentColor = TalmaColors.damageText,
                                modifier = Modifier.weight(1f),
                            )
                            KpiChip(
                                label = strings.kpiPhotos,
                                value = "${current.photoCount}",
                                background = MaterialTheme.colorScheme.surface,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                // Action buttons grid (symmetric)
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = {
                                    if (busyAction != null) return@Button
                                    busyAction = "PDF"
                                    scope.launch {
                                        runCatching { reportExporter.exportPdf(current) }
                                            .onSuccess { report ->
                                                busyAction = null
                                                onPreviewReport(report)
                                            }
                                            .onFailure {
                                                busyAction = null
                                                snackbarHostState.showSnackbar(strings.previewError)
                                            }
                                    }
                                },
                                enabled = busyAction == null,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                modifier = Modifier.weight(1f).height(42.dp),
                            ) {
                                if (busyAction == "PDF") {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(17.dp))
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.pdfTalma, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }

                            Button(
                                onClick = {
                                    if (busyAction != null) return@Button
                                    busyAction = "PNG"
                                    scope.launch {
                                        runCatching { reportExporter.exportImage(current) }
                                            .onSuccess { report ->
                                                busyAction = null
                                                onPreviewReport(report)
                                            }
                                            .onFailure {
                                                busyAction = null
                                                snackbarHostState.showSnackbar(strings.previewError)
                                            }
                                    }
                                },
                                enabled = busyAction == null,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                modifier = Modifier.weight(1f).height(42.dp),
                            ) {
                                if (busyAction == "PNG") {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(17.dp))
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.pngImage, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            DetailOutlinedAction(
                                label = strings.edit,
                                icon = Icons.Outlined.Edit,
                                tint = TalmaColors.accent,
                                borderColor = TalmaColors.border,
                                onClick = onEditInventory,
                                modifier = Modifier.weight(1f),
                            )
                            DetailOutlinedAction(
                                label = strings.share,
                                icon = Icons.Outlined.Share,
                                tint = TalmaColors.accent,
                                borderColor = TalmaColors.border,
                                enabled = busyAction == null,
                                isLoading = busyAction == "SHARE",
                                onClick = {
                                    if (busyAction != null) return@DetailOutlinedAction
                                    busyAction = "SHARE"
                                    scope.launch {
                                        runCatching { reportExporter.exportPdf(current) }
                                            .onSuccess { report ->
                                                busyAction = null
                                                launchShareChooser(context, reportExporter.getShareIntent(report), strings.share)
                                            }
                                            .onFailure {
                                                busyAction = null
                                                snackbarHostState.showSnackbar(strings.retry)
                                            }
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            )
                            DetailOutlinedAction(
                                label = strings.delete,
                                icon = Icons.Outlined.DeleteOutline,
                                tint = TalmaColors.damageText,
                                borderColor = TalmaColors.damageText.copy(alpha = 0.45f),
                                onClick = { showDeleteConfirm = true },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                // Containers section header
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = strings.containersHeader(current.totalCount),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = onAddContainer) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = null,
                                tint = TalmaColors.accent,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = strings.add,
                                color = TalmaColors.accent,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                            )
                        }
                    }
                }

                if (current.containers.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .border(1.dp, TalmaColors.divider, RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(vertical = 28.dp, horizontal = 16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = strings.noContainersHint,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                OutlinedButton(
                                    onClick = onAddContainer,
                                    border = BorderStroke(1.dp, TalmaColors.border),
                                ) {
                                    Text(strings.add, color = TalmaColors.accent)
                                }
                            }
                        }
                    }
                } else {
                    itemsIndexed(current.containers, key = { _, item -> item.id }) { _, item ->
                        DetailContainerCard(
                            item = item,
                            onEdit = { onEditContainer(item.id) },
                            onPreviewPhoto = { path -> previewPhoto = path to item.code },
                        )
                    }
                }
            }
        }
    }

    val activeInv = inventory
    if (showDatePicker && activeInv != null) {
        DateTimePickerDialog(
            initialMillis = activeInv.dateTimeMillis,
            onConfirm = { newMillis ->
                showDatePicker = false
                scope.launch {
                    runCatching {
                        repository.saveInventory(
                            activeInv.copy(
                                dateTimeMillis = newMillis,
                                updatedAtMillis = DateTimeUtils.nowMillis(),
                            ),
                        )
                    }.onFailure {
                        snackbarHostState.showSnackbar(strings.retry)
                    }
                }
            },
            onDismiss = { showDatePicker = false },
        )
    }

    if (showDeleteConfirm && activeInv != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(strings.deleteInventoryTitle, color = MaterialTheme.colorScheme.onSurface) },
            text = { Text("${activeInv.airline.displayName}\n${strings.deleteInventoryMsg}", color = MaterialTheme.colorScheme.onSurfaceVariant) },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(strings.cancel, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        scope.launch {
                            activeInv.containers.forEach { photoStorage.deletePhoto(it.photoPath) }
                            runCatching { repository.deleteInventory(activeInv.id) }
                                .onSuccess { onNavigateBack() }
                                .onFailure { snackbarHostState.showSnackbar(strings.retry) }
                        }
                    },
                ) {
                    Text(strings.confirmDelete, color = TalmaColors.damageText, fontWeight = FontWeight.SemiBold)
                }
            },
        )
    }

    val activePhoto = previewPhoto
    if (activePhoto != null) {
        PhotoPreviewDialog(
            photoPath = activePhoto.first,
            title = activePhoto.second,
            onDismiss = { previewPhoto = null },
        )
    }
}

@Composable
private fun KpiChip(
    label: String,
    value: String,
    background: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(background)
            .border(0.6.dp, TalmaColors.divider, RoundedCornerShape(8.dp))
            .padding(vertical = 8.dp, horizontal = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = contentColor,
            maxLines = 1,
        )
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DetailOutlinedAction(
    label: String,
    icon: ImageVector,
    tint: Color,
    borderColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, borderColor),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = tint,
        ),
        modifier = modifier.height(38.dp),
    ) {
        if (isLoading) {
            CircularProgressIndicator(modifier = Modifier.size(13.dp), color = tint, strokeWidth = 2.dp)
        } else {
            Icon(icon, contentDescription = null, modifier = Modifier.size(15.dp))
        }
        Spacer(modifier = Modifier.width(3.dp))
        Text(label, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun DetailContainerCard(
    item: ContainerItem,
    onEdit: () -> Unit,
    onPreviewPhoto: (String) -> Unit,
) {
    val strings = S
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, TalmaColors.divider),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val path = item.photoPath
            if (!path.isNullOrBlank()) {
                LocalPhotoThumbnail(
                    photoPath = path,
                    contentDescription = item.code,
                    size = 54.dp,
                    maxDecodeDimension = 300,
                    onClick = { onPreviewPhoto(path) },
                )
            } else {
                LocalPhotoThumbnail(
                    photoPath = null,
                    contentDescription = strings.noPhotoTitle,
                    size = 54.dp,
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = item.code,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                    )
                    ConditionBadge(condition = item.condition, compact = true)
                }
                Text(
                    text = "${strings.labelOf(item.flightType, full = true)} · ${DateTimeUtils.formatDateTime(item.recordedAtMillis)}",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (item.observation.isNotBlank()) {
                    HairlineDivider(modifier = Modifier.padding(vertical = 2.dp))
                    Text(
                        text = item.observation,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

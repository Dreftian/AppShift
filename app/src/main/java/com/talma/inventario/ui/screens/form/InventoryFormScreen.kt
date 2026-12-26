package com.talma.inventario.ui.screens.form

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.talma.inventario.TalmaApp
import com.talma.inventario.domain.model.Airline
import com.talma.inventario.domain.model.ContainerCondition
import com.talma.inventario.domain.model.ContainerItem
import com.talma.inventario.domain.model.FlightType
import com.talma.inventario.domain.model.Inventory
import com.talma.inventario.domain.util.DateTimeUtils
import com.talma.inventario.domain.util.UldCodeParser
import com.talma.inventario.ui.components.AirlinePickerDialog
import com.talma.inventario.ui.components.DateTimePickerDialog
import com.talma.inventario.ui.components.PhotoPreviewDialog
import com.talma.inventario.ui.navigation.AirlineBadge
import com.talma.inventario.ui.navigation.ConditionBadge
import com.talma.inventario.ui.navigation.HairlineDivider
import com.talma.inventario.ui.navigation.LocalPhotoThumbnail
import com.talma.inventario.ui.navigation.TalmaTopBar
import com.talma.inventario.ui.navigation.ThemedFormActionBar
import com.talma.inventario.ui.navigation.responsiveContent
import com.talma.inventario.ui.navigation.responsiveHorizontalPadding
import com.talma.inventario.ui.scanner.CodeScannerScreen
import com.talma.inventario.ui.settings.S
import com.talma.inventario.ui.theme.TalmaColors
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun InventoryFormScreen(
    inventoryId: String,
    isNew: Boolean,
    onNavigateBack: () -> Unit,
    onAddContainer: (initialCode: String) -> Unit,
    onEditContainer: (containerId: String) -> Unit,
) {
    val context = LocalContext.current
    val app = remember(context) { context.applicationContext as TalmaApp }
    val repository = app.repository
    val photoStorage = app.photoStorage
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val strings = S
    val hPad = responsiveHorizontalPadding()

    val existingInventory by repository.observeInventory(inventoryId).collectAsState(initial = null)
    val containers = existingInventory?.containers ?: emptyList()

    var headerInitialized by rememberSaveable(inventoryId) { mutableStateOf(false) }
    var draftPersisted by rememberSaveable(inventoryId) { mutableStateOf(!isNew) }
    var dateTimeMillis by rememberSaveable(inventoryId) { mutableLongStateOf(DateTimeUtils.nowMillis()) }
    var airlineName by rememberSaveable(inventoryId) { mutableStateOf(Airline.AIR_FRANCE.name) }
    var notes by rememberSaveable(inventoryId) { mutableStateOf("") }

    val selectedAirline = Airline.fromNameOrDefault(airlineName)

    LaunchedEffect(existingInventory, headerInitialized) {
        val inv = existingInventory
        if (inv != null && !headerInitialized) {
            dateTimeMillis = inv.dateTimeMillis
            airlineName = inv.airline.name
            notes = inv.notes
            headerInitialized = true
            draftPersisted = true
        }
    }

    var showDatePicker by remember { mutableStateOf(false) }
    var showAirlinePicker by remember { mutableStateOf(false) }
    var showScanner by remember { mutableStateOf(false) }
    var showBurstScanner by remember { mutableStateOf(false) }
    var burstCount by remember { mutableStateOf(0) }
    var lastBurstMessage by remember { mutableStateOf<String?>(null) }
    var lastBurstIsWarning by remember { mutableStateOf(false) }
    var showViewDialog by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var containerToDelete by remember { mutableStateOf<ContainerItem?>(null) }
    var previewPhoto by remember { mutableStateOf<Pair<String, String>?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    suspend fun persistCurrentInventory() {
        val currentContainers = repository.getInventory(inventoryId)?.containers ?: containers
        repository.saveInventory(
            Inventory(
                id = inventoryId,
                airline = selectedAirline,
                dateTimeMillis = dateTimeMillis,
                notes = notes.trim(),
                containers = currentContainers,
                updatedAtMillis = DateTimeUtils.nowMillis(),
            ),
        )
        draftPersisted = true
        headerInitialized = true
    }

    fun handleCancel() {
        if (isNew && draftPersisted && containers.isNotEmpty()) {
            showDiscardDialog = true
        } else if (isNew && draftPersisted) {
            scope.launch {
                runCatching { repository.deleteInventory(inventoryId) }
                onNavigateBack()
            }
        } else {
            onNavigateBack()
        }
    }

    fun handleSave() {
        if (isSaving) return
        isSaving = true
        scope.launch {
            runCatching { persistCurrentInventory() }
                .onSuccess {
                    isSaving = false
                    onNavigateBack()
                }
                .onFailure {
                    isSaving = false
                    snackbarHostState.showSnackbar(strings.retry)
                }
        }
    }

    BackHandler(enabled = !showScanner && !showBurstScanner) {
        handleCancel()
    }

    if (showScanner) {
        CodeScannerScreen(
            onCodeDetected = { raw ->
                val normalized = UldCodeParser.normalize(raw)
                showScanner = false
                scope.launch {
                    runCatching { persistCurrentInventory() }
                        .onSuccess { onAddContainer(normalized) }
                        .onFailure {
                            snackbarHostState.showSnackbar(strings.retry)
                        }
                }
            },
            onClose = { showScanner = false },
        )
        return
    }

    if (showBurstScanner) {
        CodeScannerScreen(
            continuousMode = true,
            burstCount = burstCount,
            lastBurstMessage = lastBurstMessage,
            lastBurstIsWarning = lastBurstIsWarning,
            onCodeDetected = { raw ->
                val normalized = UldCodeParser.normalize(raw)
                if (normalized.isBlank()) return@CodeScannerScreen
                scope.launch {
                    runCatching {
                        val currentList = repository.getInventory(inventoryId)?.containers ?: emptyList()
                        val exists = currentList.any { UldCodeParser.normalize(it.code) == normalized }
                        if (exists) {
                            lastBurstMessage = strings.burstDuplicateMsg(normalized)
                            lastBurstIsWarning = true
                        } else {
                            repository.upsertContainer(
                                ContainerItem(
                                    id = UUID.randomUUID().toString(),
                                    inventoryId = inventoryId,
                                    flightType = FlightType.LLEGADA,
                                    code = normalized,
                                    condition = ContainerCondition.BUEN_ESTADO,
                                    recordedAtMillis = DateTimeUtils.nowMillis(),
                                ),
                            )
                            burstCount += 1
                            lastBurstMessage = strings.burstAddedMsg(normalized, currentList.size + 1)
                            lastBurstIsWarning = false
                        }
                    }.onFailure {
                        lastBurstMessage = strings.retry
                        lastBurstIsWarning = true
                    }
                }
            },
            onClose = { showBurstScanner = false },
        )
        return
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TalmaTopBar(
                title = strings.containerInventoryTitle,
                onNavigateBack = ::handleCancel,
            )
        },
        bottomBar = {
            ThemedFormActionBar(
                cancelLabel = strings.cancel,
                saveLabel = strings.save,
                saveEnabled = !isSaving,
                onCancel = ::handleCancel,
                onSave = ::handleSave,
                modifier = Modifier.imePadding(),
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
            Column(
                modifier = Modifier
                    .responsiveContent()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = hPad, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // FECHA field
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = strings.dateLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        letterSpacing = 0.4.sp,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .border(1.dp, TalmaColors.border, RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .clickable { showDatePicker = true }
                            .padding(horizontal = 14.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = DateTimeUtils.formatDateTime(dateTimeMillis),
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = Icons.Outlined.CalendarToday,
                            contentDescription = strings.change,
                            tint = TalmaColors.accent,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                // Airline field
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = strings.airlineLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .border(1.dp, TalmaColors.border, RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .clickable { showAirlinePicker = true }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AirlineBadge(airline = selectedAirline)
                        Text(
                            text = selectedAirline.displayName,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = strings.change,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }

                // Containers table
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = strings.registerCodesLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .border(1.dp, TalmaColors.border, RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surface),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(horizontal = 8.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TableHeaderCell(strings.colDate, Modifier.weight(1.05f))
                            TableHeaderCell(strings.colCode, Modifier.weight(1.3f))
                            TableHeaderCell(strings.colStatus, Modifier.weight(1.0f))
                            TableHeaderCell(strings.colPhoto, Modifier.width(42.dp), TextAlign.Center)
                            Spacer(modifier = Modifier.width(28.dp))
                        }
                        HorizontalDivider(color = TalmaColors.border, thickness = 1.dp)

                        if (containers.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 22.dp, horizontal = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = strings.noContainersHint,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        } else {
                            containers.forEachIndexed { index, item ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            scope.launch {
                                                runCatching { persistCurrentInventory() }
                                                    .onSuccess { onEditContainer(item.id) }
                                            }
                                        }
                                        .padding(horizontal = 8.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1.05f)) {
                                        Text(
                                            text = DateTimeUtils.formatDateOnly(item.recordedAtMillis),
                                            fontSize = 10.5.sp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                        )
                                        Text(
                                            text = DateTimeUtils.formatTime24(item.recordedAtMillis),
                                            fontSize = 9.5.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1.3f).padding(end = 4.dp)) {
                                        Text(
                                            text = item.code,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = strings.labelOf(item.flightType),
                                            fontSize = 9.5.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Box(modifier = Modifier.weight(1.0f).padding(end = 4.dp)) {
                                        Text(
                                            text = strings.labelOf(item.condition),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (item.condition.isDamaged) TalmaColors.damageText else TalmaColors.goodText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Box(
                                        modifier = Modifier.width(42.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        val itemPhoto = item.photoPath
                                        if (!itemPhoto.isNullOrBlank()) {
                                            LocalPhotoThumbnail(
                                                photoPath = itemPhoto,
                                                contentDescription = item.code,
                                                size = 34.dp,
                                                onClick = { previewPhoto = itemPhoto to item.code },
                                            )
                                        } else {
                                            Text(
                                                text = "—",
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { containerToDelete = item },
                                        modifier = Modifier.size(28.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = strings.delete,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                                if (index < containers.lastIndex) {
                                    HairlineDivider()
                                }
                            }
                        }
                    }

                    // Symmetric 2x2 action grid: View (N) | New, Scan | Burst
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = { showViewDialog = true },
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, TalmaColors.border),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                ),
                                modifier = Modifier.weight(1f).height(38.dp),
                            ) {
                                Icon(Icons.Outlined.Visibility, contentDescription = null, tint = TalmaColors.accent, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("${strings.view} (${containers.size})", fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }

                            Button(
                                onClick = {
                                    scope.launch {
                                        runCatching { persistCurrentInventory() }
                                            .onSuccess { onAddContainer("") }
                                            .onFailure { snackbarHostState.showSnackbar(strings.retry) }
                                    }
                                },
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                                modifier = Modifier.weight(1f).height(38.dp),
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.newItem, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, TalmaColors.accent.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .clickable { showScanner = true },
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                ) {
                                    Icon(Icons.Outlined.QrCodeScanner, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(strings.scan, color = MaterialTheme.colorScheme.onPrimaryContainer, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }

                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .clickable {
                                        scope.launch {
                                            runCatching { persistCurrentInventory() }
                                                .onSuccess {
                                                    burstCount = 0
                                                    lastBurstMessage = null
                                                    lastBurstIsWarning = false
                                                    showBurstScanner = true
                                                }
                                                .onFailure { snackbarHostState.showSnackbar(strings.retry) }
                                        }
                                    },
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                ) {
                                    Icon(Icons.Outlined.Bolt, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(strings.burstScanLabel, color = MaterialTheme.colorScheme.onSecondaryContainer, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }

                // Optional general notes
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = strings.notesOptional,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        placeholder = { Text(strings.notesHint) },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(8.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = TalmaColors.accent,
                            unfocusedBorderColor = TalmaColors.border,
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    if (showDatePicker) {
        DateTimePickerDialog(
            initialMillis = dateTimeMillis,
            onConfirm = {
                dateTimeMillis = it
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false },
        )
    }

    if (showAirlinePicker) {
        AirlinePickerDialog(
            selected = selectedAirline,
            onSelect = {
                airlineName = it.name
                showAirlinePicker = false
            },
            onDismiss = { showAirlinePicker = false },
        )
    }

    if (showViewDialog) {
        AlertDialog(
            onDismissRequest = { showViewDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = strings.containersHeader(containers.size),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            },
            text = {
                if (containers.isEmpty()) {
                    Text(
                        text = strings.noContainersHint,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        containers.forEach { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .clickable {
                                        showViewDialog = false
                                        scope.launch {
                                            runCatching { persistCurrentInventory() }
                                                .onSuccess { onEditContainer(item.id) }
                                        }
                                    }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                val itemPhoto = item.photoPath
                                if (!itemPhoto.isNullOrBlank()) {
                                    LocalPhotoThumbnail(
                                        photoPath = itemPhoto,
                                        contentDescription = item.code,
                                        size = 40.dp,
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.code,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.5.sp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${strings.labelOf(item.flightType)} · ${DateTimeUtils.formatDateTime(item.recordedAtMillis)}",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (item.observation.isNotBlank()) {
                                        Text(
                                            text = item.observation,
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                ConditionBadge(condition = item.condition, compact = true)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showViewDialog = false }) {
                    Text(strings.close, color = TalmaColors.accent, fontWeight = FontWeight.SemiBold)
                }
            },
        )
    }

    val deletingItem = containerToDelete
    if (deletingItem != null) {
        AlertDialog(
            onDismissRequest = { containerToDelete = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(strings.deleteContainerTitle, color = MaterialTheme.colorScheme.onSurface) },
            text = { Text("${deletingItem.code}\n${strings.deleteContainerMsg}", color = MaterialTheme.colorScheme.onSurfaceVariant) },
            dismissButton = {
                TextButton(onClick = { containerToDelete = null }) {
                    Text(strings.cancel, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        containerToDelete = null
                        scope.launch {
                            runCatching {
                                repository.deleteContainer(deletingItem.id)
                                photoStorage.deletePhoto(deletingItem.photoPath)
                            }.onFailure {
                                snackbarHostState.showSnackbar(strings.retry)
                            }
                        }
                    },
                ) {
                    Text(strings.confirmDelete, color = TalmaColors.damageText, fontWeight = FontWeight.SemiBold)
                }
            },
        )
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(strings.discardInventoryTitle, color = MaterialTheme.colorScheme.onSurface) },
            text = { Text(strings.discardInventoryMsg, color = MaterialTheme.colorScheme.onSurfaceVariant) },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text(strings.keepEditing, color = TalmaColors.accent)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardDialog = false
                        scope.launch {
                            containers.forEach { photoStorage.deletePhoto(it.photoPath) }
                            runCatching { repository.deleteInventory(inventoryId) }
                            onNavigateBack()
                        }
                    },
                ) {
                    Text(strings.discard, color = TalmaColors.damageText, fontWeight = FontWeight.SemiBold)
                }
            },
        )
    }

    val activePreview = previewPhoto
    if (activePreview != null) {
        PhotoPreviewDialog(
            photoPath = activePreview.first,
            title = activePreview.second,
            onDismiss = { previewPhoto = null },
        )
    }
}

@Composable
private fun TableHeaderCell(
    text: String,
    modifier: Modifier = Modifier,
    textAlign: TextAlign = TextAlign.Start,
) {
    Text(
        text = text,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        letterSpacing = 0.3.sp,
        textAlign = textAlign,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

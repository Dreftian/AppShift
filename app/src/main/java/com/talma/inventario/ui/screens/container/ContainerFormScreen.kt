package com.talma.inventario.ui.screens.container

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.talma.inventario.TalmaApp
import com.talma.inventario.domain.model.ContainerCondition
import com.talma.inventario.domain.model.ContainerItem
import com.talma.inventario.domain.model.FlightType
import com.talma.inventario.domain.util.DateTimeUtils
import com.talma.inventario.domain.util.UldCodeParser
import com.talma.inventario.ui.components.PhotoPreviewDialog
import com.talma.inventario.ui.navigation.LocalPhotoThumbnail
import com.talma.inventario.ui.navigation.TalmaTopBar
import com.talma.inventario.ui.navigation.ThemedFormActionBar
import com.talma.inventario.ui.navigation.ThemedSegmentedChoice
import com.talma.inventario.ui.navigation.responsiveContent
import com.talma.inventario.ui.navigation.responsiveHorizontalPadding
import com.talma.inventario.ui.scanner.CodeScannerScreen
import com.talma.inventario.ui.settings.S
import com.talma.inventario.ui.theme.DamageRed
import com.talma.inventario.ui.theme.TalmaColors
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

private val QUICK_ULD_PREFIXES = listOf("AKE", "AKY", "AKX", "DPE")

@Composable
fun ContainerFormScreen(
    inventoryId: String,
    containerId: String?,
    initialCode: String,
    onNavigateBack: () -> Unit,
) {
    val context = LocalContext.current
    val app = remember(context) { context.applicationContext as TalmaApp }
    val repository = app.repository
    val photoStorage = app.photoStorage
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val strings = S
    val hPad = responsiveHorizontalPadding()

    val isEditing = !containerId.isNullOrBlank()
    val resolvedId = rememberSaveable { containerId ?: UUID.randomUUID().toString() }

    var loaded by rememberSaveable(resolvedId) { mutableStateOf(!isEditing) }
    var flightTypeName by rememberSaveable(resolvedId) { mutableStateOf(FlightType.LLEGADA.name) }
    var code by rememberSaveable(resolvedId) {
        mutableStateOf(if (initialCode.isNotBlank()) UldCodeParser.normalize(initialCode) else "")
    }
    var conditionName by rememberSaveable(resolvedId) { mutableStateOf(ContainerCondition.BUEN_ESTADO.name) }
    var observation by rememberSaveable(resolvedId) { mutableStateOf("") }
    var recordedAtMillis by rememberSaveable(resolvedId) { mutableLongStateOf(DateTimeUtils.nowMillis()) }
    var originalPhotoPath by rememberSaveable(resolvedId) { mutableStateOf<String?>(null) }
    var photoPath by rememberSaveable(resolvedId) { mutableStateOf<String?>(null) }
    var newlyPersistedPhotos by rememberSaveable(resolvedId) { mutableStateOf(ArrayList<String>()) }
    var pendingCameraPath by rememberSaveable(resolvedId) { mutableStateOf<String?>(null) }

    var showScanner by remember { mutableStateOf(false) }
    var showPhotoPreview by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }

    val flightType = FlightType.fromStored(flightTypeName)
    val condition = ContainerCondition.fromStored(conditionName)
    val parentInventory by repository.observeInventory(inventoryId).collectAsState(initial = null)
    val normalizedCode = UldCodeParser.normalize(code)
    val isCodeValid = UldCodeParser.isValidUldCode(normalizedCode)
    val suggestedAirline = remember(normalizedCode) { UldCodeParser.suggestAirlineFromCode(normalizedCode) }
    val isDuplicateCode = remember(normalizedCode, parentInventory, resolvedId) {
        normalizedCode.isNotBlank() && parentInventory?.containers?.any {
            it.id != resolvedId && UldCodeParser.normalize(it.code) == normalizedCode
        } == true
    }
    val isAirlineMismatch = remember(suggestedAirline, parentInventory) {
        val invAirline = parentInventory?.airline
        suggestedAirline != null && invAirline != null && suggestedAirline != invAirline
    }

    LaunchedEffect(containerId) {
        if (isEditing && !loaded) {
            val inv = repository.getInventory(inventoryId)
            val existing = inv?.containers?.firstOrNull { it.id == containerId }
            if (existing != null) {
                flightTypeName = existing.flightType.name
                code = existing.code
                conditionName = existing.condition.name
                observation = existing.observation
                recordedAtMillis = existing.recordedAtMillis
                originalPhotoPath = existing.photoPath
                photoPath = existing.photoPath
            }
            loaded = true
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { success ->
        val tempPath = pendingCameraPath
        pendingCameraPath = null
        if (success && !tempPath.isNullOrBlank()) {
            val source = File(tempPath)
            if (source.exists()) {
                scope.launch {
                    runCatching { photoStorage.persistPhotoFromFile(source) }
                        .onSuccess { savedPath ->
                            photoPath = savedPath
                            newlyPersistedPhotos = ArrayList(newlyPersistedPhotos).apply { add(savedPath) }
                        }
                        .onFailure {
                            snackbarHostState.showSnackbar(strings.photoLoadError)
                        }
                }
            }
        } else if (!tempPath.isNullOrBlank()) {
            runCatching { File(tempPath).delete() }
        }
    }

    fun launchCameraCapture() {
        runCatching {
            val tempFile = photoStorage.createTempCameraFile()
            pendingCameraPath = tempFile.absolutePath
            val uri = photoStorage.getCameraContentUri(tempFile)
            takePictureLauncher.launch(uri)
        }.onFailure {
            pendingCameraPath = null
            scope.launch { snackbarHostState.showSnackbar(strings.cameraPermissionNeeded) }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        } else {
            scope.launch { snackbarHostState.showSnackbar(strings.cameraPermissionNeeded) }
        }
    }

    fun requestCameraOrLaunch() {
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA,
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) launchCameraCapture() else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
    }

    val pickMediaLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching { photoStorage.persistPhotoFromUri(uri) }
                    .onSuccess { savedPath ->
                        photoPath = savedPath
                        newlyPersistedPhotos = ArrayList(newlyPersistedPhotos).apply { add(savedPath) }
                    }
                    .onFailure {
                        snackbarHostState.showSnackbar(strings.photoLoadError)
                    }
            }
        }
    }

    fun cleanupUnsavedPhotosAndExit() {
        newlyPersistedPhotos.forEach { created ->
            if (created != originalPhotoPath) {
                photoStorage.deletePhoto(created)
            }
        }
        onNavigateBack()
    }

    fun handleSave() {
        if (isSaving) return
        val finalCode = UldCodeParser.normalize(code)
        if (finalCode.isBlank()) {
            scope.launch { snackbarHostState.showSnackbar(strings.codeRequiredError) }
            return
        }
        isSaving = true
        scope.launch {
            runCatching {
                repository.upsertContainer(
                    ContainerItem(
                        id = resolvedId,
                        inventoryId = inventoryId,
                        flightType = flightType,
                        code = finalCode,
                        condition = condition,
                        photoPath = photoPath,
                        observation = observation.trim(),
                        recordedAtMillis = recordedAtMillis,
                    ),
                )
                if (originalPhotoPath != null && originalPhotoPath != photoPath) {
                    photoStorage.deletePhoto(originalPhotoPath)
                }
                newlyPersistedPhotos.forEach { created ->
                    if (created != photoPath) {
                        photoStorage.deletePhoto(created)
                    }
                }
            }.onSuccess {
                isSaving = false
                onNavigateBack()
            }.onFailure {
                isSaving = false
                snackbarHostState.showSnackbar(strings.retry)
            }
        }
    }

    BackHandler(enabled = !showScanner) {
        cleanupUnsavedPhotosAndExit()
    }

    if (showScanner) {
        CodeScannerScreen(
            onCodeDetected = { raw ->
                code = UldCodeParser.normalize(raw)
                showScanner = false
            },
            onClose = { showScanner = false },
        )
        return
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TalmaTopBar(
                title = strings.containerInventoryTitle,
                onNavigateBack = ::cleanupUnsavedPhotosAndExit,
                actions = {
                    if (isEditing) {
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
        bottomBar = {
            ThemedFormActionBar(
                cancelLabel = strings.cancel,
                saveLabel = strings.save,
                saveEnabled = normalizedCode.isNotBlank() && !isSaving,
                onCancel = ::cleanupUnsavedPhotosAndExit,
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
                // TIPO VLO
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionLabel(strings.flightTypeLabel)
                    ThemedSegmentedChoice(
                        options = listOf(FlightType.LLEGADA, FlightType.SALIDA),
                        selected = flightType,
                        labelOf = { strings.labelOf(it) },
                        onSelect = { flightTypeName = it.name },
                    )
                }

                // CÓDIGO
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionLabel(strings.codeLabel)
                    OutlinedTextField(
                        value = code,
                        onValueChange = { input -> code = input.uppercase() },
                        placeholder = { Text(strings.codePlaceholder) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                        trailingIcon = {
                            IconButton(onClick = { showScanner = true }) {
                                Icon(
                                    imageVector = Icons.Outlined.QrCodeScanner,
                                    contentDescription = strings.scanCodeCd,
                                    tint = TalmaColors.accent,
                                )
                            }
                        },
                        shape = RoundedCornerShape(8.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = TalmaColors.accent,
                            unfocusedBorderColor = TalmaColors.border,
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        isError = isDuplicateCode,
                        supportingText = {
                            if (normalizedCode.isNotBlank()) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    if (isDuplicateCode) {
                                        Text(
                                            text = strings.duplicateCodeWarning,
                                            color = TalmaColors.damageText,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                    if (isAirlineMismatch && suggestedAirline != null) {
                                        Text(
                                            text = strings.airlineMismatchWarning(suggestedAirline.displayName),
                                            color = TalmaColors.damageText.copy(alpha = 0.85f),
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Medium,
                                        )
                                    } else {
                                        val hint = when {
                                            isCodeValid && suggestedAirline != null -> "ULD · ${suggestedAirline.displayName}"
                                            isCodeValid -> "ULD OK"
                                            else -> strings.codeFormatWarning
                                        }
                                        Text(
                                            text = hint,
                                            color = if (isCodeValid) TalmaColors.goodText else MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontSize = 11.5.sp,
                                        )
                                    }
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        QUICK_ULD_PREFIXES.forEach { prefix ->
                            val isCurrent = normalizedCode.startsWith(prefix)
                            SuggestionChip(
                                onClick = {
                                    val rest = if (normalizedCode.length >= 3 && QUICK_ULD_PREFIXES.any { normalizedCode.startsWith(it) }) {
                                        normalizedCode.drop(3)
                                    } else {
                                        normalizedCode
                                    }
                                    code = prefix + rest
                                },
                                label = {
                                    Text(
                                        text = prefix,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        color = if (isCurrent) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                    )
                                },
                                colors = SuggestionChipDefaults.suggestionChipColors(
                                    containerColor = if (isCurrent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                ),
                                border = SuggestionChipDefaults.suggestionChipBorder(
                                    enabled = true,
                                    borderColor = if (isCurrent) TalmaColors.accent.copy(alpha = 0.5f) else TalmaColors.border,
                                ),
                                modifier = Modifier.weight(1f).height(34.dp),
                            )
                        }
                    }
                }

                // ESTADO
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionLabel(strings.statusLabel)
                    val primaryBg = MaterialTheme.colorScheme.primary
                    val primaryFg = MaterialTheme.colorScheme.onPrimary
                    ThemedSegmentedChoice(
                        options = listOf(ContainerCondition.MAL_ESTADO, ContainerCondition.BUEN_ESTADO),
                        selected = condition,
                        labelOf = { strings.labelOf(it) },
                        onSelect = { conditionName = it.name },
                        selectedColorsFor = { item ->
                            if (item.isDamaged) DamageRed to Color.White else primaryBg to primaryFg
                        },
                    )
                    AnimatedVisibility(visible = condition.isDamaged) {
                        Surface(
                            color = TalmaColors.damageBg,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.WarningAmber,
                                    contentDescription = null,
                                    tint = TalmaColors.damageText,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = strings.damagePhotoHint,
                                    color = TalmaColors.damageText,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }
                }

                // FOTO
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionLabel(strings.photoLabel)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .border(
                                width = 1.dp,
                                color = if (condition.isDamaged && photoPath.isNullOrBlank()) {
                                    TalmaColors.damageText.copy(alpha = 0.6f)
                                } else {
                                    TalmaColors.border
                                },
                                shape = RoundedCornerShape(10.dp),
                            )
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            val currentPhoto = photoPath
                            if (!currentPhoto.isNullOrBlank()) {
                                LocalPhotoThumbnail(
                                    photoPath = currentPhoto,
                                    contentDescription = strings.containerPhotoTitle,
                                    size = 80.dp,
                                    maxDecodeDimension = 480,
                                    onClick = { showPhotoPreview = true },
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = strings.containerPhotoTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = strings.zoomHint,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(68.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.surface)
                                        .border(1.dp, TalmaColors.border, RoundedCornerShape(8.dp))
                                        .clickable { requestCameraOrLaunch() },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CameraAlt,
                                        contentDescription = strings.takePhoto,
                                        tint = TalmaColors.accent,
                                        modifier = Modifier.size(28.dp),
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = strings.noPhotoTitle,
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = strings.noPhotoSubtitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = { requestCameraOrLaunch() },
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, TalmaColors.border),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    contentColor = TalmaColors.accent,
                                ),
                                modifier = Modifier.weight(1f).height(38.dp),
                            ) {
                                Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.takePhoto, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }

                            OutlinedButton(
                                onClick = {
                                    pickMediaLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                },
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, TalmaColors.border),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    contentColor = TalmaColors.accent,
                                ),
                                modifier = Modifier.weight(1f).height(38.dp),
                            ) {
                                Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.gallery, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }

                            if (!photoPath.isNullOrBlank()) {
                                OutlinedButton(
                                    onClick = { photoPath = null },
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, TalmaColors.damageText.copy(alpha = 0.5f)),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = MaterialTheme.colorScheme.surface,
                                        contentColor = TalmaColors.damageText,
                                    ),
                                    modifier = Modifier.weight(1f).height(38.dp),
                                ) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(strings.removePhoto, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }

                // OBSERVACIÓN
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionLabel(strings.observationLabel)
                    OutlinedTextField(
                        value = observation,
                        onValueChange = { observation = it },
                        placeholder = { Text(strings.observationHint) },
                        minLines = 3,
                        maxLines = 6,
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

    val activePhoto = photoPath
    if (showPhotoPreview && !activePhoto.isNullOrBlank()) {
        PhotoPreviewDialog(
            photoPath = activePhoto,
            title = normalizedCode.ifBlank { strings.containerPhotoTitle },
            onDismiss = { showPhotoPreview = false },
        )
    }

    if (showDeleteConfirm && containerId != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(strings.deleteContainerTitle, color = MaterialTheme.colorScheme.onSurface) },
            text = { Text("${normalizedCode}\n${strings.deleteContainerMsg}", color = MaterialTheme.colorScheme.onSurfaceVariant) },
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
                            runCatching {
                                repository.deleteContainer(containerId)
                                photoStorage.deletePhoto(originalPhotoPath)
                                newlyPersistedPhotos.forEach { photoStorage.deletePhoto(it) }
                            }.onSuccess {
                                onNavigateBack()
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
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurface,
        letterSpacing = 0.4.sp,
    )
}

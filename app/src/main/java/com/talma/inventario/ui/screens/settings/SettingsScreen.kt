package com.talma.inventario.ui.screens.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.talma.inventario.TalmaApp
import com.talma.inventario.data.backup.DataBackupManager
import com.talma.inventario.domain.util.DateTimeUtils
import com.talma.inventario.ui.navigation.HairlineDivider
import com.talma.inventario.ui.navigation.TalmaLogoBadge
import com.talma.inventario.ui.navigation.TalmaTopBar
import com.talma.inventario.ui.navigation.ThemedSegmentedChoice
import com.talma.inventario.ui.navigation.formatFileSize
import com.talma.inventario.ui.navigation.responsiveContent
import com.talma.inventario.ui.navigation.responsiveHorizontalPadding
import com.talma.inventario.ui.settings.AppLanguage
import com.talma.inventario.ui.settings.AppPreferences
import com.talma.inventario.ui.settings.AppThemeMode
import com.talma.inventario.ui.settings.S
import com.talma.inventario.ui.theme.TalmaColors
import com.talma.inventario.update.AppUpdater
import com.talma.inventario.update.ReleaseInfo
import com.talma.inventario.update.UpdateCheckResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

private sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data class UpToDate(val version: String) : UpdateUiState
    data class Available(val release: ReleaseInfo) : UpdateUiState
    data class Downloading(val release: ReleaseInfo, val progress: Float) : UpdateUiState
    data class ReadyToInstall(val release: ReleaseInfo, val apkFile: File, val needsPermission: Boolean) : UpdateUiState
    data class Error(val message: String) : UpdateUiState
}

@Composable
fun SettingsScreen(
    onNavigateBack: () -> Unit,
) {
    val context = LocalContext.current
    val app = remember(context) { context.applicationContext as TalmaApp }
    val preferences = app.preferences
    val updater = app.updater
    val language by preferences.language.collectAsStateWithLifecycle()
    val themeMode by preferences.themeMode.collectAsStateWithLifecycle()
    val fontScale by preferences.fontScale.collectAsStateWithLifecycle()
    val uiScale by preferences.uiScale.collectAsStateWithLifecycle()
    val listColumns by preferences.listColumns.collectAsStateWithLifecycle()
    val compactDensity by preferences.compactDensity.collectAsStateWithLifecycle()
    val autoCheckUpdates by preferences.autoCheckUpdates.collectAsStateWithLifecycle()
    val repository = app.repository
    val strings = S
    val hPad = responsiveHorizontalPadding()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val name = "AppShift_Export_${DateTimeUtils.formatFileTimestamp(DateTimeUtils.nowMillis())}.csv"
            runCatching {
                val all = repository.observeAllInventories().first()
                val csv = DataBackupManager.encodeInventoriesToCsv(all)
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(csv.toByteArray(Charsets.UTF_8))
                        out.flush()
                    } ?: error("Cannot open output stream")
                }
            }.onSuccess {
                snackbarHostState.showSnackbar(strings.backupExportedMsg(name))
            }.onFailure {
                snackbarHostState.showSnackbar(strings.backupErrorMsg)
            }
        }
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val name = "AppShift_Backup_${DateTimeUtils.formatFileTimestamp(DateTimeUtils.nowMillis())}.json"
            runCatching {
                val all = repository.observeAllInventories().first()
                val json = DataBackupManager.encodeInventoriesToJson(all)
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                        out.flush()
                    } ?: error("Cannot open output stream")
                }
            }.onSuccess {
                snackbarHostState.showSnackbar(strings.backupExportedMsg(name))
            }.onFailure {
                snackbarHostState.showSnackbar(strings.backupErrorMsg)
            }
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val json = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                        ?: error("Cannot read file")
                }
                val decoded = DataBackupManager.decodeInventoriesFromJson(json)
                decoded.forEach { inv -> repository.saveInventory(inv) }
                decoded.size
            }.onSuccess { count ->
                snackbarHostState.showSnackbar(strings.backupImportedMsg(count))
            }.onFailure {
                snackbarHostState.showSnackbar(strings.backupErrorMsg)
            }
        }
    }
    var updateState by remember { mutableStateOf<UpdateUiState>(UpdateUiState.Idle) }
    val isUpdateBusy = updateState is UpdateUiState.Checking || updateState is UpdateUiState.Downloading

    fun openExternalUrl(url: String) {
        runCatching {
            context.startActivity(updater.createOpenReleasesIntent(url))
        }.onFailure {
            scope.launch { snackbarHostState.showSnackbar(strings.retry) }
        }
    }

    fun installApkOrAskPermission(release: ReleaseInfo, apkFile: File) {
        if (!updater.canRequestPackageInstalls()) {
            updateState = UpdateUiState.ReadyToInstall(release, apkFile, needsPermission = true)
            runCatching { context.startActivity(updater.createUnknownSourcesSettingsIntent()) }
        } else {
            updateState = UpdateUiState.ReadyToInstall(release, apkFile, needsPermission = false)
            runCatching { context.startActivity(updater.createInstallIntent(apkFile)) }
                .onFailure {
                    updateState = UpdateUiState.Error(it.message ?: "Install error")
                }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TalmaTopBar(
                title = strings.settingsTitle,
                onNavigateBack = onNavigateBack,
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .responsiveContent()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = hPad, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Language section
                SettingsCard(
                    icon = Icons.Outlined.Language,
                    title = strings.languageSection,
                    subtitle = strings.languageSubtitle,
                ) {
                    ThemedSegmentedChoice(
                        options = listOf(AppLanguage.SPANISH, AppLanguage.ENGLISH),
                        selected = language,
                        labelOf = { option ->
                            when (option) {
                                AppLanguage.SPANISH -> strings.spanish
                                AppLanguage.ENGLISH -> strings.english
                            }
                        },
                        onSelect = { preferences.setLanguage(it) },
                    )
                }

                // Theme section
                SettingsCard(
                    icon = Icons.Outlined.Palette,
                    title = strings.themeSection,
                    subtitle = strings.themeSubtitle,
                ) {
                    ThemedSegmentedChoice(
                        options = listOf(AppThemeMode.SYSTEM, AppThemeMode.LIGHT, AppThemeMode.DARK),
                        selected = themeMode,
                        labelOf = { option ->
                            when (option) {
                                AppThemeMode.SYSTEM -> strings.themeSystem
                                AppThemeMode.LIGHT -> strings.themeLight
                                AppThemeMode.DARK -> strings.themeDark
                            }
                        },
                        onSelect = { preferences.setThemeMode(it) },
                    )
                }

                // Display & layout section
                SettingsCard(
                    icon = Icons.Outlined.Tune,
                    title = strings.displaySection,
                    subtitle = strings.displaySubtitle,
                ) {
                    // Text size slider
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = strings.textSizeLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "${(fontScale * 100f).roundToInt()}%",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = TalmaColors.accent,
                            )
                        }
                        Slider(
                            value = fontScale,
                            onValueChange = { preferences.setFontScale(it) },
                            valueRange = AppPreferences.MIN_FONT_SCALE..AppPreferences.MAX_FONT_SCALE,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                            ),
                        )
                    }

                    // UI scale slider
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = strings.uiScaleLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "${(uiScale * 100f).roundToInt()}%",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = TalmaColors.accent,
                            )
                        }
                        Slider(
                            value = uiScale,
                            onValueChange = { preferences.setUiScale(it) },
                            valueRange = AppPreferences.MIN_UI_SCALE..AppPreferences.MAX_UI_SCALE,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                            ),
                        )
                    }

                    // Columns selector
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = strings.columnsLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        ThemedSegmentedChoice(
                            options = listOf(1, 2),
                            selected = listColumns,
                            labelOf = { cols -> if (cols == 2) strings.twoColumns else strings.oneColumn },
                            onSelect = { preferences.setListColumns(it) },
                        )
                    }

                    // Spacing density selector
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = strings.spacingLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        ThemedSegmentedChoice(
                            options = listOf(true, false),
                            selected = compactDensity,
                            labelOf = { isCompact -> if (isCompact) strings.spacingCompact else strings.spacingNormal },
                            onSelect = { preferences.setCompactDensity(it) },
                        )
                    }

                    // Live preview mini card
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, TalmaColors.divider),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = strings.previewLabel,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TalmaColors.accent,
                                letterSpacing = 0.4.sp,
                            )
                            Text(
                                text = "AKE13975AF  •  26/12/2026  •  ${strings.containersCountShort(3)}",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(
                            onClick = { preferences.resetDisplaySettings() },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = null,
                                tint = TalmaColors.accent,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = strings.resetDisplay,
                                color = TalmaColors.accent,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                // Updates section
                SettingsCard(
                    icon = Icons.Outlined.SystemUpdate,
                    title = strings.updatesSection,
                    subtitle = "${strings.appName} v${updater.currentVersion}",
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = strings.autoCheckUpdatesLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                        )
                        Switch(
                            checked = autoCheckUpdates,
                            onCheckedChange = { preferences.setAutoCheckUpdates(it) },
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = {
                                if (isUpdateBusy) return@Button
                                updateState = UpdateUiState.Checking
                                scope.launch {
                                    updateState = when (val res = updater.checkForUpdates()) {
                                        is UpdateCheckResult.UpToDate -> UpdateUiState.UpToDate(res.currentVersion)
                                        is UpdateCheckResult.UpdateAvailable -> UpdateUiState.Available(res.release)
                                        is UpdateCheckResult.Error -> UpdateUiState.Error(res.message)
                                    }
                                }
                            },
                            enabled = !isUpdateBusy,
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1.25f).height(40.dp),
                        ) {
                            if (updateState is UpdateUiState.Checking) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(15.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp,
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            } else {
                                Icon(Icons.Outlined.SystemUpdate, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                            }
                            Text(
                                text = strings.checkUpdates,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        OutlinedButton(
                            onClick = { openExternalUrl(AppUpdater.RELEASES_WEB_URL) },
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, TalmaColors.border),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = TalmaColors.accent,
                            ),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            modifier = Modifier.weight(0.95f).height(40.dp),
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = strings.openOnGitHub,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    when (val state = updateState) {
                        UpdateUiState.Idle -> Unit
                        UpdateUiState.Checking -> {
                            Text(
                                text = strings.checkingUpdates,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        is UpdateUiState.UpToDate -> {
                            Surface(
                                color = TalmaColors.goodBg,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CheckCircle,
                                        contentDescription = null,
                                        tint = TalmaColors.goodText,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = strings.upToDateMsg(state.version),
                                        color = TalmaColors.goodText,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                        }
                        is UpdateUiState.Available -> {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = strings.updateAvailableTitle(state.release.versionName),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.5.sp,
                                    )
                                    if (state.release.releaseNotes.isNotBlank()) {
                                        Text(
                                            text = state.release.releaseNotes,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                            fontSize = 12.sp,
                                            maxLines = 5,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            val release = state.release
                                            if (release.apkDownloadUrl.isNullOrBlank()) {
                                                openExternalUrl(release.htmlUrl)
                                                return@Button
                                            }
                                            updateState = UpdateUiState.Downloading(release, 0f)
                                            scope.launch {
                                                var lastStep = -1
                                                runCatching {
                                                    updater.downloadApk(release) { progress ->
                                                        val step = (progress * 50f).roundToInt()
                                                        if (step != lastStep || progress >= 1f) {
                                                            lastStep = step
                                                            scope.launch(Dispatchers.Main) {
                                                                updateState = UpdateUiState.Downloading(release, progress)
                                                            }
                                                        }
                                                    }
                                                }.onSuccess { apkFile ->
                                                    installApkOrAskPermission(release, apkFile)
                                                }.onFailure { err ->
                                                    updateState = if (err is SecurityException) {
                                                        UpdateUiState.Error(strings.updateShaMismatchError)
                                                    } else {
                                                        UpdateUiState.Error(err.message ?: "Download error")
                                                    }
                                                }
                                            }
                                        },
                                        shape = RoundedCornerShape(8.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary,
                                        ),
                                        modifier = Modifier.fillMaxWidth().height(40.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (state.release.apkDownloadUrl != null) Icons.Outlined.Download else Icons.AutoMirrored.Outlined.OpenInNew,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        val sizeSuffix = if (state.release.apkSizeBytes > 0L) {
                                            " (${formatFileSize(state.release.apkSizeBytes)})"
                                        } else {
                                            ""
                                        }
                                        Text(
                                            text = if (state.release.apkDownloadUrl != null) {
                                                "${strings.downloadAndInstall}$sizeSuffix"
                                            } else {
                                                strings.openOnGitHub
                                            },
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                        is UpdateUiState.Downloading -> {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = strings.downloadingUpdate,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "${(state.progress * 100f).roundToInt()}%",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TalmaColors.accent,
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { state.progress.coerceIn(0f, 1f) },
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp)),
                                )
                            }
                        }
                        is UpdateUiState.ReadyToInstall -> {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (state.needsPermission) {
                                    Text(
                                        text = strings.installPermissionHint,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TalmaColors.damageText,
                                    )
                                }
                                Button(
                                    onClick = { installApkOrAskPermission(state.release, state.apkFile) },
                                    shape = RoundedCornerShape(8.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                    ),
                                    modifier = Modifier.fillMaxWidth().height(40.dp),
                                ) {
                                    Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = strings.downloadAndInstall,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                        is UpdateUiState.Error -> {
                            Surface(
                                color = TalmaColors.damageBg,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ErrorOutline,
                                        contentDescription = null,
                                        tint = TalmaColors.damageText,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = strings.updateErrorMsg(state.message),
                                        color = TalmaColors.damageText,
                                        fontSize = 12.sp,
                                    )
                                }
                            }
                        }
                    }
                }

                // Backup & export section
                SettingsCard(
                    icon = Icons.Outlined.Backup,
                    title = strings.backupSection,
                    subtitle = strings.backupSubtitle,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                exportCsvLauncher.launch("AppShift_Export_${DateTimeUtils.formatFileTimestamp(DateTimeUtils.nowMillis())}.csv")
                            },
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, TalmaColors.border),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = TalmaColors.accent,
                            ),
                            modifier = Modifier.weight(1f).height(40.dp),
                        ) {
                            Text(strings.exportCsv, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = {
                                exportJsonLauncher.launch("AppShift_Backup_${DateTimeUtils.formatFileTimestamp(DateTimeUtils.nowMillis())}.json")
                            },
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, TalmaColors.border),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = TalmaColors.accent,
                            ),
                            modifier = Modifier.weight(1f).height(40.dp),
                        ) {
                            Text(strings.exportJson, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Button(
                            onClick = {
                                importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            },
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier.weight(1f).height(40.dp),
                        ) {
                            Text(strings.importJson, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                // About section
                SettingsCard(
                    icon = Icons.Outlined.Info,
                    title = strings.aboutSection,
                    subtitle = null,
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Spacer(modifier = Modifier.height(2.dp))
                        TalmaLogoBadge(width = 160.dp, height = 64.dp)
                        Text(
                            text = strings.appName,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text(
                                text = strings.versionLabel,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                            )
                        }
                        HairlineDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Text(
                            text = strings.aboutDescription,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                // Credits section
                SettingsCard(
                    icon = Icons.Outlined.WorkspacePremium,
                    title = strings.creditsSection,
                    subtitle = null,
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.createdByDreftian,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "${strings.appName} · ${strings.versionLabel}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, TalmaColors.divider),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { openExternalUrl(AppUpdater.REPO_WEB_URL) },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Code,
                                    contentDescription = null,
                                    tint = TalmaColors.accent,
                                    modifier = Modifier.size(18.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = strings.repositoryLabel,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TalmaColors.accent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = AppUpdater.REPO_WEB_URL,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun SettingsCard(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    content: @Composable () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, TalmaColors.divider),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(18.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            content()
        }
    }
}

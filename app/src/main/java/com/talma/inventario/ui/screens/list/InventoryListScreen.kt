package com.talma.inventario.ui.screens.list

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.DatasetLinked
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.talma.inventario.TalmaApp
import com.talma.inventario.domain.model.Airline
import com.talma.inventario.domain.model.Inventory
import com.talma.inventario.domain.util.DateTimeUtils
import com.talma.inventario.ui.navigation.AirlineBadge
import com.talma.inventario.ui.navigation.HairlineDivider
import com.talma.inventario.ui.navigation.MainTab
import com.talma.inventario.ui.navigation.TalmaBottomBar
import com.talma.inventario.ui.navigation.TalmaLogoBadge
import com.talma.inventario.ui.navigation.TalmaTopBar
import com.talma.inventario.ui.navigation.responsiveContent
import com.talma.inventario.ui.navigation.responsiveHorizontalPadding
import com.talma.inventario.ui.settings.LocalDisplaySettings
import com.talma.inventario.ui.settings.S
import com.talma.inventario.ui.theme.TalmaColors
import com.talma.inventario.update.AppUpdater
import com.talma.inventario.update.UpdateCheckResult
import kotlinx.coroutines.launch

@Composable
fun InventoryListScreen(
    onSelectTab: (MainTab) -> Unit,
    onCreateInventory: () -> Unit,
    onOpenInventory: (String) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    val app = remember(context) { context.applicationContext as TalmaApp }
    val repository = app.repository
    val preferences = app.preferences
    val updater = app.updater
    val inventories by repository.observeAllInventories().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val strings = S
    val display = LocalDisplaySettings.current
    val hPad = responsiveHorizontalPadding()
    val rowVPad = if (display.compactDensity) 8.dp else 13.dp

    var selectedAirline by remember { mutableStateOf<Airline?>(null) }
    var searchExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showMenu by remember { mutableStateOf(false) }
    var updateBannerVersion by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        val now = System.currentTimeMillis()
        if (preferences.autoCheckUpdates.value && AppUpdater.shouldRunSilentCheck(preferences.lastUpdateCheckMillis, now)) {
            preferences.markUpdateCheckedNow(now)
            runCatching { updater.checkForUpdates() }
                .onSuccess { res ->
                    if (res is UpdateCheckResult.UpdateAvailable) {
                        updateBannerVersion = res.release.versionName
                    }
                }
        }
    }

    val filteredInventories = remember(inventories, selectedAirline, searchQuery) {
        val q = searchQuery.trim().lowercase()
        inventories.filter { inv ->
            val airlineMatch = selectedAirline == null || inv.airline == selectedAirline
            val queryMatch = if (q.isEmpty()) {
                true
            } else {
                inv.airline.displayName.lowercase().contains(q) ||
                    inv.airline.iataCode.lowercase().contains(q) ||
                    DateTimeUtils.formatDateTime(inv.dateTimeMillis).lowercase().contains(q) ||
                    inv.notes.lowercase().contains(q) ||
                    inv.containers.any {
                        it.code.lowercase().contains(q) || it.observation.lowercase().contains(q)
                    }
            }
            airlineMatch && queryMatch
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TalmaTopBar(
                title = strings.inventoryTitleUpper,
                actions = {
                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(
                                imageVector = Icons.Default.Menu,
                                contentDescription = strings.menu,
                                tint = Color.White,
                            )
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false },
                            containerColor = MaterialTheme.colorScheme.surface,
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        strings.allAirlines,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.Outlined.FilterList,
                                        contentDescription = null,
                                        tint = TalmaColors.accent,
                                    )
                                },
                                onClick = {
                                    selectedAirline = null
                                    showMenu = false
                                },
                            )
                            Airline.entries.forEach { airline ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            "${strings.filterPrefix} ${airline.displayName}",
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    },
                                    leadingIcon = { AirlineBadge(airline = airline, compact = true) },
                                    onClick = {
                                        selectedAirline = airline
                                        showMenu = false
                                    },
                                )
                            }
                            HorizontalDivider(color = TalmaColors.divider)
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        strings.loadSampleData,
                                        fontWeight = FontWeight.Medium,
                                        color = TalmaColors.accent,
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.Outlined.DatasetLinked,
                                        contentDescription = null,
                                        tint = TalmaColors.accent,
                                    )
                                },
                                onClick = {
                                    showMenu = false
                                    scope.launch {
                                        runCatching { repository.loadSampleInventories() }
                                            .onSuccess {
                                                snackbarHostState.showSnackbar(strings.sampleDataLoaded)
                                            }
                                            .onFailure {
                                                snackbarHostState.showSnackbar(strings.retry)
                                            }
                                    }
                                },
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        strings.settings,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.Outlined.Settings,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                },
                                onClick = {
                                    showMenu = false
                                    onOpenSettings()
                                },
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            searchExpanded = !searchExpanded
                            if (!searchExpanded) searchQuery = ""
                        },
                    ) {
                        Icon(
                            imageVector = if (searchExpanded) Icons.Default.Close else Icons.Default.Search,
                            contentDescription = strings.search,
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
                currentTab = MainTab.INVENTORIES,
                onSelectTab = onSelectTab,
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onCreateInventory,
                shape = CircleShape,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = strings.newInventoryCd,
                    modifier = Modifier.size(28.dp),
                )
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(modifier = Modifier.responsiveContent().fillMaxSize()) {
                val bannerVersion = updateBannerVersion
                AnimatedVisibility(visible = bannerVersion != null) {
                    if (bannerVersion != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    updateBannerVersion = null
                                    onOpenSettings()
                                },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = hPad, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.SystemUpdate,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = strings.updateBannerMsg(bannerVersion),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = { updateBannerVersion = null },
                                    modifier = Modifier.size(28.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = strings.close,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                        HairlineDivider()
                    }
                }
                AnimatedVisibility(visible = searchExpanded) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = hPad, vertical = 10.dp),
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = {
                                Text(
                                    strings.searchInventoriesHint,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = strings.close,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(8.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                focusedBorderColor = TalmaColors.accent,
                                unfocusedBorderColor = TalmaColors.border,
                                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = hPad, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AirlineFilterChip(
                        label = strings.all,
                        selected = selectedAirline == null,
                        onClick = { selectedAirline = null },
                    )
                    AirlineFilterChip(
                        label = "Air Canada",
                        selected = selectedAirline == Airline.AIR_CANADA,
                        onClick = {
                            selectedAirline = if (selectedAirline == Airline.AIR_CANADA) null else Airline.AIR_CANADA
                        },
                    )
                    AirlineFilterChip(
                        label = "KLM",
                        selected = selectedAirline == Airline.KLM,
                        onClick = {
                            selectedAirline = if (selectedAirline == Airline.KLM) null else Airline.KLM
                        },
                    )
                    AirlineFilterChip(
                        label = "Air France",
                        selected = selectedAirline == Airline.AIR_FRANCE,
                        onClick = {
                            selectedAirline = if (selectedAirline == Airline.AIR_FRANCE) null else Airline.AIR_FRANCE
                        },
                    )
                    AirlineFilterChip(
                        label = "Delta",
                        selected = selectedAirline == Airline.DELTA_AIRLINES,
                        onClick = {
                            selectedAirline = if (selectedAirline == Airline.DELTA_AIRLINES) null else Airline.DELTA_AIRLINES
                        },
                    )
                }
                HairlineDivider()

                if (filteredInventories.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            TalmaLogoBadge(width = 150.dp, height = 58.dp, alpha = 0.9f)
                            Text(
                                text = if (inventories.isEmpty()) {
                                    strings.noInventoriesTitle
                                } else {
                                    strings.noResultsTitle
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = if (inventories.isEmpty()) {
                                    strings.noInventoriesSubtitle
                                } else {
                                    strings.searchInventoriesHint
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                } else {
                    if (display.listColumns == 2) {
                        val rows = remember(filteredInventories) { filteredInventories.chunked(2) }
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = hPad,
                                end = hPad,
                                top = rowVPad,
                                bottom = 88.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(if (display.compactDensity) 8.dp else 10.dp),
                        ) {
                            items(rows, key = { pair -> pair.joinToString("_") { it.id } }) { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(if (display.compactDensity) 8.dp else 10.dp),
                                ) {
                                    pair.forEach { inventory ->
                                        InventoryGridCard(
                                            inventory = inventory,
                                            compact = display.compactDensity,
                                            onClick = { onOpenInventory(inventory.id) },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    if (pair.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 88.dp),
                        ) {
                            items(filteredInventories, key = { it.id }) { inventory ->
                                InventoryListRow(
                                    inventory = inventory,
                                    horizontalPadding = hPad,
                                    verticalPadding = rowVPad,
                                    onClick = { onOpenInventory(inventory.id) },
                                )
                                HairlineDivider()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AirlineFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        shape = RoundedCornerShape(16.dp),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = TalmaColors.divider,
            selectedBorderColor = TalmaColors.accent.copy(alpha = 0.5f),
        ),
        modifier = Modifier.height(32.dp),
    )
}

@Composable
private fun InventoryGridCard(
    inventory: Inventory,
    compact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = S
    val pad = if (compact) 8.dp else 11.dp
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, TalmaColors.divider),
        modifier = modifier.clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(pad),
            verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                AirlineBadge(airline = inventory.airline, compact = true)
                Text(
                    text = DateTimeUtils.formatDateOnly(inventory.dateTimeMillis),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
            }
            Text(
                text = inventory.airline.displayName,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = DateTimeUtils.formatTime24(inventory.dateTimeMillis),
                fontSize = 10.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(4.dp),
                ) {
                    Text(
                        text = strings.containersCountShort(inventory.totalCount),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                    )
                }
                if (inventory.damagedCount > 0) {
                    Surface(
                        color = TalmaColors.damageBg,
                        shape = RoundedCornerShape(4.dp),
                    ) {
                        Text(
                            text = "${inventory.damagedCount}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = TalmaColors.damageText,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InventoryListRow(
    inventory: Inventory,
    horizontalPadding: androidx.compose.ui.unit.Dp,
    verticalPadding: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
) {
    val strings = S
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = horizontalPadding, vertical = verticalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(
                text = DateTimeUtils.formatDateTime(inventory.dateTimeMillis),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AirlineBadge(airline = inventory.airline, compact = true)
                Text(
                    text = inventory.airline.displayName,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.3.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(4.dp),
                ) {
                    Text(
                        text = strings.containersCountShort(inventory.totalCount),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                if (inventory.damagedCount > 0) {
                    Surface(
                        color = TalmaColors.damageBg,
                        shape = RoundedCornerShape(4.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.WarningAmber,
                                contentDescription = null,
                                tint = TalmaColors.damageText,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = strings.damagedCountShort(inventory.damagedCount),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TalmaColors.damageText,
                                maxLines = 1,
                            )
                        }
                    }
                }
                if (inventory.photoCount > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PhotoCamera,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = "${inventory.photoCount}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = strings.view,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp),
        )
    }
}

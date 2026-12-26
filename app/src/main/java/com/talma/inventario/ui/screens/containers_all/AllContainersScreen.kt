package com.talma.inventario.ui.screens.containers_all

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.talma.inventario.TalmaApp
import com.talma.inventario.domain.model.Airline
import com.talma.inventario.domain.model.ContainerItem
import com.talma.inventario.domain.util.DateTimeUtils
import com.talma.inventario.ui.components.PhotoPreviewDialog
import com.talma.inventario.ui.navigation.AirlineBadge
import com.talma.inventario.ui.navigation.ConditionBadge
import com.talma.inventario.ui.navigation.HairlineDivider
import com.talma.inventario.ui.navigation.LocalPhotoThumbnail
import com.talma.inventario.ui.navigation.MainTab
import com.talma.inventario.ui.navigation.TalmaBottomBar
import com.talma.inventario.ui.navigation.TalmaTopBar
import com.talma.inventario.ui.navigation.responsiveContent
import com.talma.inventario.ui.navigation.responsiveHorizontalPadding
import com.talma.inventario.ui.settings.AppStrings
import com.talma.inventario.ui.settings.LocalDisplaySettings
import com.talma.inventario.ui.settings.S
import com.talma.inventario.ui.theme.TalmaColors

private enum class ContainerFilter {
    TODOS,
    MAL_ESTADO,
    CON_FOTO,
    AC,
    KL,
    AF,
    DL,
;
    fun labelOf(strings: AppStrings): String = when (this) {
        TODOS -> strings.all
        MAL_ESTADO -> strings.badCondition
        CON_FOTO -> strings.withPhoto
        AC -> "AC"
        KL -> "KL"
        AF -> "AF"
        DL -> "DL"
    }
}

@Composable
fun AllContainersScreen(
    onSelectTab: (MainTab) -> Unit,
    onOpenContainer: (inventoryId: String, containerId: String) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    val repository = remember(context) { (context.applicationContext as TalmaApp).repository }
    val allContainers by repository.observeAllContainers().collectAsState(initial = emptyList())
    val strings = S
    val display = LocalDisplaySettings.current
    val hPad = responsiveHorizontalPadding()
    val rowVPad = if (display.compactDensity) 8.dp else 13.dp

    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(ContainerFilter.TODOS) }
    var previewPhoto by remember { mutableStateOf<Pair<String, String>?>(null) }

    val filtered = remember(allContainers, searchQuery, selectedFilter) {
        val q = searchQuery.trim().lowercase()
        allContainers.filter { (airline, item) ->
            val filterMatch = when (selectedFilter) {
                ContainerFilter.TODOS -> true
                ContainerFilter.MAL_ESTADO -> item.condition.isDamaged
                ContainerFilter.CON_FOTO -> !item.photoPath.isNullOrBlank()
                ContainerFilter.AC -> airline == Airline.AIR_CANADA
                ContainerFilter.KL -> airline == Airline.KLM
                ContainerFilter.AF -> airline == Airline.AIR_FRANCE
                ContainerFilter.DL -> airline == Airline.DELTA_AIRLINES
            }
            val queryMatch = if (q.isEmpty()) {
                true
            } else {
                item.code.lowercase().contains(q) ||
                    item.observation.lowercase().contains(q) ||
                    airline.displayName.lowercase().contains(q) ||
                    airline.iataCode.lowercase().contains(q)
            }
            filterMatch && queryMatch
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TalmaTopBar(
                title = "${strings.tabContainers} (${filtered.size})",
                actions = {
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
                currentTab = MainTab.CONTAINERS,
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
            Column(modifier = Modifier.responsiveContent().fillMaxSize()) {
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
                                strings.searchContainersHint,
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

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = hPad, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ContainerFilter.entries.forEach { filter ->
                        val selected = filter == selectedFilter
                        val isDamageFilter = filter == ContainerFilter.MAL_ESTADO
                        FilterChip(
                            selected = selected,
                            onClick = { selectedFilter = filter },
                            label = {
                                Text(
                                    text = filter.labelOf(strings),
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
                                selectedContainerColor = if (isDamageFilter) TalmaColors.damageBg else MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = if (isDamageFilter) TalmaColors.damageText else MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = TalmaColors.divider,
                                selectedBorderColor = if (isDamageFilter) TalmaColors.damageText.copy(alpha = 0.5f) else TalmaColors.accent.copy(alpha = 0.5f),
                            ),
                            modifier = Modifier.height(32.dp),
                        )
                    }
                }
                HairlineDivider()

                if (filtered.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ViewInAr,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.size(48.dp),
                            )
                            Text(
                                text = strings.noContainersFound,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = strings.noInventoriesSubtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                } else {
                    if (display.listColumns == 2) {
                        val rows = remember(filtered) { filtered.chunked(2) }
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = hPad, vertical = rowVPad),
                            verticalArrangement = Arrangement.spacedBy(if (display.compactDensity) 8.dp else 10.dp),
                        ) {
                            items(rows, key = { pair -> pair.joinToString("_") { it.second.id } }) { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(if (display.compactDensity) 8.dp else 10.dp),
                                ) {
                                    pair.forEach { (airline, item) ->
                                        AllContainerGridCard(
                                            airline = airline,
                                            item = item,
                                            compact = display.compactDensity,
                                            onClick = { onOpenContainer(item.inventoryId, item.id) },
                                            onPreviewPhoto = { path -> previewPhoto = path to item.code },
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
                            contentPadding = PaddingValues(bottom = 16.dp),
                        ) {
                            items(filtered, key = { (_, item) -> item.id }) { (airline, item) ->
                                AllContainerRow(
                                    airline = airline,
                                    item = item,
                                    horizontalPadding = hPad,
                                    verticalPadding = rowVPad,
                                    onClick = { onOpenContainer(item.inventoryId, item.id) },
                                    onPreviewPhoto = { path -> previewPhoto = path to item.code },
                                )
                                HairlineDivider()
                            }
                        }
                    }
                }
            }
        }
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
private fun AllContainerGridCard(
    airline: Airline,
    item: ContainerItem,
    compact: Boolean,
    onClick: () -> Unit,
    onPreviewPhoto: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = S
    val pad = if (compact) 8.dp else 10.dp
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
                AirlineBadge(airline = airline, compact = true)
                val path = item.photoPath
                if (!path.isNullOrBlank()) {
                    LocalPhotoThumbnail(
                        photoPath = path,
                        contentDescription = item.code,
                        size = if (compact) 28.dp else 32.dp,
                        onClick = { onPreviewPhoto(path) },
                    )
                }
            }
            Text(
                text = item.code,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            ConditionBadge(condition = item.condition, compact = true)
            Text(
                text = "${strings.labelOf(item.flightType)} · ${DateTimeUtils.formatDateOnly(item.recordedAtMillis)}",
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AllContainerRow(
    airline: Airline,
    item: ContainerItem,
    horizontalPadding: Dp,
    verticalPadding: Dp,
    onClick: () -> Unit,
    onPreviewPhoto: (String) -> Unit,
) {
    val strings = S
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = horizontalPadding, vertical = verticalPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val path = item.photoPath
        if (!path.isNullOrBlank()) {
            LocalPhotoThumbnail(
                photoPath = path,
                contentDescription = item.code,
                size = 48.dp,
                onClick = { onPreviewPhoto(path) },
            )
        } else {
            LocalPhotoThumbnail(
                photoPath = null,
                contentDescription = strings.noPhotoTitle,
                size = 48.dp,
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AirlineBadge(airline = airline, compact = true)
                Text(
                    text = item.code,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                ConditionBadge(condition = item.condition, compact = true)
            }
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
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

package com.talma.inventario.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.talma.inventario.ui.settings.S
import com.talma.inventario.ui.theme.TalmaColors
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class DateTimeStep {
    DATE,
    TIME,
}

private val PREVIEW_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd/MM/yyyy  HH:mm", Locale.getDefault())

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateTimePickerDialog(
    initialMillis: Long,
    onConfirm: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = S
    val colors = MaterialTheme.colorScheme
    val ext = TalmaColors
    val zone = remember { ZoneId.systemDefault() }
    var activeStep by remember { mutableStateOf(DateTimeStep.DATE) }
    var seedMillis by remember(initialMillis) { mutableLongStateOf(initialMillis) }
    var seedVersion by remember(initialMillis) { mutableIntStateOf(0) }

    val seedZoned = remember(seedMillis, zone) {
        Instant.ofEpochMilli(seedMillis).atZone(zone)
    }
    val seedUtcMidnight = remember(seedZoned) {
        seedZoned.toLocalDate()
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
    }

    val datePickerState = key(seedVersion) {
        rememberDatePickerState(
            initialSelectedDateMillis = seedUtcMidnight,
            initialDisplayedMonthMillis = seedUtcMidnight,
        )
    }
    val timePickerState = key(seedVersion) {
        rememberTimePickerState(
            initialHour = seedZoned.hour,
            initialMinute = seedZoned.minute,
            is24Hour = true,
        )
    }

    val selectedLocalDate: LocalDate = datePickerState.selectedDateMillis
        ?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
        ?: seedZoned.toLocalDate()
    val combinedZoned = selectedLocalDate
        .atTime(timePickerState.hour, timePickerState.minute)
        .atZone(zone)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = colors.surface,
            contentColor = colors.onSurface,
            tonalElevation = 0.dp,
            shadowElevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 20.dp)
                .widthIn(max = 520.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(top = 16.dp, bottom = 8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                ) {
                    Text(
                        text = "${strings.tabDate} / ${strings.tabTime}",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = colors.onSurface,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp),
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = colors.primaryContainer,
                    ) {
                        Text(
                            text = combinedZoned.format(PREVIEW_FORMATTER),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = colors.onPrimaryContainer,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                SegmentedChoice(
                    options = DateTimeStep.entries,
                    selected = activeStep,
                    labelOf = { step ->
                        when (step) {
                            DateTimeStep.DATE -> strings.tabDate
                            DateTimeStep.TIME -> strings.tabTime
                        }
                    },
                    onSelect = { activeStep = it },
                    selectedColor = colors.primary,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )

                Spacer(modifier = Modifier.height(6.dp))

                when (activeStep) {
                    DateTimeStep.DATE -> {
                        DatePicker(
                            state = datePickerState,
                            title = null,
                            headline = null,
                            showModeToggle = true,
                            colors = DatePickerDefaults.colors(
                                containerColor = colors.surface,
                                titleContentColor = colors.onSurface,
                                headlineContentColor = colors.onSurface,
                                weekdayContentColor = colors.onSurfaceVariant,
                                subheadContentColor = colors.onSurfaceVariant,
                                navigationContentColor = colors.onSurface,
                                dayContentColor = colors.onSurface,
                                disabledDayContentColor = colors.onSurfaceVariant.copy(alpha = 0.4f),
                                selectedDayContainerColor = colors.primary,
                                selectedDayContentColor = colors.onPrimary,
                                todayDateBorderColor = ext.accent,
                                todayContentColor = ext.accent,
                                yearContentColor = colors.onSurface,
                                selectedYearContainerColor = colors.primary,
                                selectedYearContentColor = colors.onPrimary,
                                currentYearContentColor = ext.accent,
                                dividerColor = ext.divider,
                            ),
                        )
                    }

                    DateTimeStep.TIME -> {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 14.dp),
                        ) {
                            TimePicker(
                                state = timePickerState,
                                colors = TimePickerDefaults.colors(
                                    clockDialColor = colors.surfaceVariant,
                                    selectorColor = colors.primary,
                                    clockDialSelectedContentColor = colors.onPrimary,
                                    clockDialUnselectedContentColor = colors.onSurface,
                                    timeSelectorSelectedContainerColor = colors.primaryContainer,
                                    timeSelectorUnselectedContainerColor = colors.surfaceVariant,
                                    timeSelectorSelectedContentColor = colors.onPrimaryContainer,
                                    timeSelectorUnselectedContentColor = colors.onSurface,
                                    periodSelectorBorderColor = ext.border,
                                    containerColor = colors.surface,
                                ),
                            )
                        }
                    }
                }

                HorizontalDivider(color = ext.divider, thickness = 1.dp)

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    TextButton(
                        onClick = {
                            seedMillis = System.currentTimeMillis()
                            seedVersion++
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = ext.accent,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = strings.useNow,
                            color = ext.accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = onDismiss,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = strings.cancel,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                        TextButton(
                            onClick = {
                                onConfirm(combinedZoned.toInstant().toEpochMilli())
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = strings.done,
                                color = ext.accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

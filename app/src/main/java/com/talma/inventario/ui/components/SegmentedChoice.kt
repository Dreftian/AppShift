package com.talma.inventario.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.talma.inventario.ui.theme.TalmaColors

private val DarkOnLightAccent = Color(0xFF0E0B38)

@Composable
fun <T> SegmentedChoice(
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    selectedColor: Color = TalmaColors.accent,
    selectedColorFor: ((T) -> Color)? = null,
) {
    if (options.isEmpty()) return
    val colors = MaterialTheme.colorScheme
    val ext = TalmaColors

    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .selectableGroup(),
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            val activeColor = selectedColorFor?.invoke(option) ?: selectedColor
            val selectedContentColor = if (activeColor.luminance() > 0.45f) DarkOnLightAccent else Color.White
            val containerColor = if (isSelected) activeColor else colors.surface
            val contentColor = if (isSelected) selectedContentColor else colors.onSurface
            val borderStroke = BorderStroke(
                width = 1.dp,
                color = if (isSelected) activeColor else ext.border,
            )

            Surface(
                shape = RoundedCornerShape(6.dp),
                color = containerColor,
                contentColor = contentColor,
                border = borderStroke,
                tonalElevation = 0.dp,
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                    .selectable(
                        selected = isSelected,
                        role = Role.RadioButton,
                        onClick = { onSelect(option) },
                    ),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 8.dp),
                ) {
                    Text(
                        text = labelOf(option),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = contentColor,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        ),
                    )
                }
            }
        }
    }
}

package app.hani.music.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

@Composable
internal fun ThemePaletteDialog(
    selectedPalette: MusicPalette?,
    onSelect: (MusicPalette?) -> Unit,
    onDismiss: () -> Unit
) {
    val systemPalette = MusicPalette.forSystem(isSystemInDarkTheme())
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("主题配色") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 416.dp)
                    .verticalScroll(rememberScrollState()).selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                PaletteRow("跟随系统", systemPalette.swatches, selectedPalette == null) {
                    onSelect(null)
                }
                MusicPalette.entries.forEach { palette ->
                    PaletteRow(palette.label, palette.swatches, palette == selectedPalette) {
                        onSelect(palette)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("完成") } }
    )
}

@Composable
private fun PaletteRow(
    label: String,
    swatches: List<Color>,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier = Modifier.fillMaxWidth().clip(shape)
            .background(if (selected) colors.secondaryContainer else Color.Transparent)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(label, color = colors.onSurface, style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                val swatchShape = RoundedCornerShape(3.dp)
                swatches.forEach { color ->
                    Box(
                        Modifier.size(width = 22.dp, height = 12.dp)
                            .background(color, swatchShape)
                            .border(1.dp, colors.outlineVariant, swatchShape)
                    )
                }
            }
        }
        if (selected) {
            Icon(Icons.Filled.Check, contentDescription = null, tint = colors.primary)
        }
    }
}

package com.noteflow.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.noteflow.app.model.AppPreferences
import com.noteflow.app.model.PaperTemplate
import com.noteflow.app.ui.theme.NoteFlowTheme

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsSheet(
    preferences: AppPreferences,
    onUpdatePreferences: ((AppPreferences) -> AppPreferences) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        SettingsSheetContent(
            preferences = preferences,
            onUpdatePreferences = onUpdatePreferences
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsSheetContent(
    preferences: AppPreferences,
    onUpdatePreferences: ((AppPreferences) -> AppPreferences) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Workspace Settings",
            style = MaterialTheme.typography.titleLarge
        )
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = MaterialTheme.shapes.medium
        ) {
            Text(
                text = "Local-first mode • No sign-in required • Unlimited notes & watermark-free exports",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }

        HorizontalDivider()
        Text("Canvas & Input", style = MaterialTheme.typography.titleMedium)

        PreferenceToggleRow(
            title = "Stylus-only ink",
            subtitle = "Finger touch pans & zooms cleanly while stylus draws",
            checked = preferences.stylusOnlyDrawing,
            onCheckedChange = { v -> onUpdatePreferences { it.copy(stylusOnlyDrawing = v) } }
        )

        PreferenceToggleRow(
            title = "Hold to snap shapes",
            subtitle = "Auto-straighten lines, rectangles, and ovals",
            checked = preferences.holdToSnapShape,
            onCheckedChange = { v -> onUpdatePreferences { it.copy(holdToSnapShape = v) } }
        )

        PreferenceToggleRow(
            title = "Scribble to erase",
            subtitle = "Zig-zag over strokes to remove them without switching tools",
            checked = preferences.scribbleToErase,
            onCheckedChange = { v -> onUpdatePreferences { it.copy(scribbleToErase = v) } }
        )

        PreferenceToggleRow(
            title = "Dark paper canvas",
            subtitle = "Use low-glare dark paper background in the studio",
            checked = preferences.darkPaperCanvas,
            onCheckedChange = { v -> onUpdatePreferences { it.copy(darkPaperCanvas = v) } }
        )

        PreferenceToggleRow(
            title = "Auto-name untitled notes",
            subtitle = "Derive titles from your first heading or line",
            checked = preferences.autoNameNotes,
            onCheckedChange = { v -> onUpdatePreferences { it.copy(autoNameNotes = v) } }
        )

        HorizontalDivider()
        Text("Default Paper Template", style = MaterialTheme.typography.titleMedium)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            PaperTemplate.entries.forEach { template ->
                FilterChip(
                    selected = preferences.defaultTemplate == template,
                    onClick = { onUpdatePreferences { it.copy(defaultTemplate = template) } },
                    label = { Text(template.label) }
                )
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun PreferenceToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(
                subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Preview(showBackground = true)
@Composable
private fun SettingsSheetPreview() {
    NoteFlowTheme {
        SettingsSheetContent(
            preferences = AppPreferences(),
            onUpdatePreferences = {}
        )
    }
}

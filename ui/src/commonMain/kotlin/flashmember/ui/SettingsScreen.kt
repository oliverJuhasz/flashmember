package flashmember.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import flashmember.core.Flashmember
import flashmember.core.FlashmemberState

private val Presets = listOf(6, 12, 24, 3 * 24, 7 * 24)

@Composable
internal fun SettingsScreen(app: Flashmember, state: FlashmemberState, onLeave: () -> Unit) {
    val hours = state.killTimeHours
    ScreenFrame(bar = { TopBar("Settings", onBack = onLeave) }) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(ScreenEdge)) {
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
                Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Kill time", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                        Note("Any flashy you haven’t touched for this long goes away by itself.")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconAction(Icons.Minus, "One hour less", { app.setKillTime(hours - 1) }, enabled = hours > Flashmember.KillTimeRange.first)
                        Text(
                            if (hours == 1) "1 hour" else "$hours hours",
                            style = MaterialTheme.typography.headlineMedium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                        )
                        IconAction(Icons.Plus, "One hour more", { app.setKillTime(hours + 1) }, enabled = hours < Flashmember.KillTimeRange.last)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Presets.forEach { preset ->
                            FilterChip(
                                selected = hours == preset,
                                onClick = { app.setKillTime(preset) },
                                label = { Text(preset.asTime(), style = MaterialTheme.typography.bodyLarge) },
                                shape = MaterialTheme.shapes.small,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun Int.asTime(): String = when {
    this == 7 * 24 -> "1 week"
    this == 24 -> "1 day"
    this % 24 == 0 -> "${this / 24} days"
    else -> "$this hours"
}

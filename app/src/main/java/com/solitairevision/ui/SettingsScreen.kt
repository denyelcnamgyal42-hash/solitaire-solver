package com.solitairevision.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.solitairevision.domain.GameRules
import com.solitairevision.persistence.AppSettings

@Composable fun SettingsScreen(settings: AppSettings, save: (AppSettings)->Unit) {
    var draw by remember { mutableStateOf(settings.rules.drawCount.toString()) }
    var redeals by remember { mutableStateOf(settings.rules.maxRedeals?.toString() ?: "-1") }
    var threshold by remember { mutableStateOf(settings.threshold.toString()) }
    var hz by remember { mutableStateOf(settings.scanHz.toString()) }
    var depth by remember { mutableStateOf(settings.searchDepth.toString()) }
    var confidence by remember { mutableStateOf(settings.showConfidence) }
    var record by remember { mutableStateOf(settings.recordSessions) }
    var message by remember { mutableStateOf("") }
    Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Text("Settings",style=MaterialTheme.typography.headlineSmall)
        OutlinedTextField(draw,{draw=it},label={Text("Draw count (1–3)")})
        OutlinedTextField(redeals,{redeals=it},label={Text("Maximum redeals (-1 = unlimited)")})
        OutlinedTextField(threshold,{threshold=it},label={Text("Recognition threshold (.80–1.0)")})
        OutlinedTextField(hz,{hz=it},label={Text("Scans per second (1–3)")})
        OutlinedTextField(depth,{depth=it},label={Text("Search depth (1 = fast advisor, up to 12)")})
        Row { Switch(confidence,{confidence=it}); Text("Show confidence") }
        Row { Switch(record,{record=it}); Text("Record card-only JSON observations") }
        Text("Arrow highlights are not included in this version. The compact overlay shows the move and column numbers.")
        Button(onClick={ runCatching {
            require(redeals.toInt()>=-1); require(threshold.toFloat() in .80f..1f); require(hz.toInt() in 1..3); require(depth.toInt() in 1..12)
            save(settings.copy(rules=GameRules(draw.toInt(),redeals.toInt().takeIf { it>=0 }),threshold=threshold.toFloat(),scanHz=hz.toInt(),searchDepth=depth.toInt(),showConfidence=confidence,recordSessions=record))
            message="Saved. Rule changes reset the in-memory game session."
        }.onFailure { message="Check the ranges shown above." } }) { Text("Save settings") }
        Text(message)
    }
}

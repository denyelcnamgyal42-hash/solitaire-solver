package com.solitairevision.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.solitairevision.vision.*

@Composable fun CalibrationScreen(frame: Bitmap?, initial: BoardGeometry, onImport: ()->Unit, onCapture: ()->Unit, onSave: (BoardGeometry)->Unit) {
    var geometry by remember(initial) { mutableStateOf(initial) }
    var selected by remember { mutableStateOf("board") }
    var text by remember(selected,geometry) { mutableStateOf(run {
        val r=when(selected) { "board"->geometry.board; "rank"->geometry.rank; "suit"->geometry.suit; else->geometry.regions().first { it.first==selected }.second }
        "${r.left}, ${r.top}, ${r.right}, ${r.bottom}"
    }) }
    var message by remember { mutableStateOf("") }
    var aspect by remember { mutableStateOf(geometry.cardAspect.toString()) }
    var hiddenStep by remember { mutableStateOf(geometry.hiddenStepRatio?.toString() ?: "") }
    var faceStep by remember { mutableStateOf(geometry.faceUpStepRatio?.toString() ?: "") }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Text("Board calibration",style=MaterialTheme.typography.headlineSmall)
        Text("Import a screenshot or request a frame, then return to the game for a moment. Foundation order: ♠ ♣ ♦ ♥. Coordinates are fractions, not pixels.")
        Row { Button(onClick=onImport) { Text("Import PNG") }; TextButton(onClick=onCapture) { Text("Capture frame") } }
        frame?.let { bitmap ->
            Canvas(Modifier.fillMaxWidth().aspectRatio(bitmap.width.toFloat()/bitmap.height)) {
                drawImage(bitmap.asImageBitmap(),dstSize=IntSize(size.width.toInt(),size.height.toInt()))
                val regions=listOf("board" to geometry.board)+geometry.regions().map { it.first to it.second.inside(geometry.board) }
                regions.forEach { (name,r) -> drawRect(if(name==selected) Color.Yellow else Color.Cyan,
                    Offset(r.left*size.width,r.top*size.height),Size((r.right-r.left)*size.width,(r.bottom-r.top)*size.height),style=Stroke(2f)) }
            }
            TextButton(onClick={ val detected=BoardDetector().detect(bitmap); if(detected!=null) geometry=geometry.copy(board=detected) else message="No confident board crop; adjust manually." }) { Text("Detect board crop") }
        }
        var expanded by remember { mutableStateOf(false) }
        Box {
            OutlinedButton(onClick={expanded=true}) { Text("Region: $selected") }
            DropdownMenu(expanded,onDismissRequest={expanded=false}) {
                (listOf("board")+geometry.regions().map { it.first }+listOf("rank","suit")).forEach { name ->
                    DropdownMenuItem(text={Text(name)},onClick={selected=name;expanded=false})
                }
            }
        }
        Text(if(selected=="rank" || selected=="suit") "Symbol coordinates are relative to one full card." else "Board crop is relative to the screenshot; all slots are relative to the board. Tableau rectangles include the full stack height.")
        OutlinedTextField(text,{text=it},label={Text("left, top, right, bottom")},modifier=Modifier.fillMaxWidth())
        Button(onClick={ runCatching {
            val v=text.split(',').map { it.trim().toFloat() }; require(v.size==4)
            val r=NormalizedRect(v[0],v[1],v[2],v[3])
            geometry=when {
                selected=="board"->geometry.copy(board=r)
                selected=="stock"->geometry.copy(stock=r)
                selected=="waste"->geometry.copy(waste=r)
                selected=="rank"->geometry.copy(rank=r)
                selected=="suit"->geometry.copy(suit=r)
                selected.startsWith("column")->geometry.copy(tableau=geometry.tableau.toMutableList().also { it[selected.substringAfterLast(' ').toInt()-1]=r })
                else->geometry.copy(foundations=geometry.foundations.toMutableList().also { it[selected.substringAfterLast(' ').toInt()-1]=r })
            }; message="Region updated; verify the outlined rectangle."
        }.onFailure { message="Enter four fractions in 0..1 with right > left and bottom > top." } }) { Text("Apply region") }
        OutlinedTextField(aspect,{aspect=it},label={Text("Card height / width")})
        OutlinedTextField(hiddenStep,{hiddenStep=it},label={Text("Hidden-card spacing / width (blank = detect)")})
        OutlinedTextField(faceStep,{faceStep=it},label={Text("Face-up spacing / width (blank = detect)")})
        Button(enabled=frame!=null,onClick={ runCatching {
            val hidden=hiddenStep.takeIf { it.isNotBlank() }?.toFloat(); val face=faceStep.takeIf { it.isNotBlank() }?.toFloat()
            require(hidden==null || hidden in .05f..1f);require(face==null || face in .05f..1f)
            val updated=geometry.copy(cardAspect=aspect.toFloat(),calibrated=true,frameAspect=frame!!.width.toFloat()/frame.height,hiddenStepRatio=hidden,faceUpStepRatio=face)
            onSave(updated); message="Calibration saved."
        }.onFailure { message="Card aspect must be 1–2; optional spacing ratios must be .05–1." } }) { Text("Verify and save calibration") }
        Text(message)
    }
}

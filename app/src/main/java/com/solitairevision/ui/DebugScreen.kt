package com.solitairevision.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.solitairevision.debug.DebugSnapshot
import com.solitairevision.domain.describe
import com.solitairevision.solver.instruction

@Composable fun DebugScreen(debug: DebugSnapshot,frame: Bitmap?,capture: ()->Unit,analyze: ()->Unit) {
    Column(Modifier.padding(12.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Text("Debug",style=MaterialTheme.typography.headlineSmall)
        Text(debug.status)
        debug.timing?.let { t ->
            Text("Timing (ms): capture copy ${t.captureCopyMs}; queue ${t.queueMs}; frame checks ${t.frameChecksMs}; recognition ${t.recognitionMs}; tracking ${t.trackingMs}; solver ${t.solverMs}. Processing total ${t.processingMs}. Reused plan: ${t.reusedPlan}.")
            Text(if(t.preview) "Preview benchmark; no live latency measured." else
                "First observed board change to advice: ${t.observedChangeToAdviceMs ?: "not observed"} ms. Excludes time before the first sampled change and overlay rendering; not tap-to-advice latency.")
        }
        Row { TextButton(onClick=capture) { Text("Frame in 3 seconds") }; TextButton(enabled=frame!=null,onClick=analyze) { Text("Analyze preview") } }
        frame?.let { bitmap ->
            Canvas(Modifier.fillMaxWidth().aspectRatio(bitmap.width.toFloat()/bitmap.height)) {
                drawImage(bitmap.asImageBitmap(),dstSize=IntSize(size.width.toInt(),size.height.toInt()))
                val sx=size.width/bitmap.width; val sy=size.height/bitmap.height
                (listOfNotNull(debug.vision?.board)+debug.vision?.cards.orEmpty().map { it.roi }).forEach { rect ->
                    drawRect(Color.Cyan,Offset(rect.left*sx,rect.top*sy),Size(rect.width()*sx,rect.height()*sy),style=Stroke(2f))
                }
            }
            Text("Preview is retained in memory only; live detection rectangles refer to the latest parsed frame.")
        }
        debug.vision?.cards?.forEach { Text("${it.label}: ${it.card ?: "UNKNOWN"} — %.3f".format(it.confidence)) }
        debug.state?.let { state ->
            state.tableau.forEachIndexed { i,col -> Text("Column ${i+1}: ${col.faceDownCount} hidden | ${col.cards.joinToString(" ")}") }
            Text("Foundations: ${state.foundations.joinToString { "${it.suit.symbol} ${it.rank}" }}")
            Text("Waste: ${state.waste.cards.joinToString { it?.toString() ?: "?" }}")
            Text("Stock: ${state.stock.remaining.joinToString { it?.toString() ?: "?" }}")
            Text("Known cycle: ${state.stock.knownCycle.cards.joinToString()}\nComplete: ${state.stock.knownCycle.complete}; index: ${state.stock.knownCycle.currentIndex}; redeals: ${if(state.stock.redealCountKnown)state.stock.redeals else "unknown"}")
            Text("Chosen: ${debug.recommendation?.instruction(state,debug.rules)}\nScore: ${debug.recommendation?.score}; reason: ${debug.recommendation?.reasonCode}; prior move confirmed: ${debug.moveConfirmed}")
            if((debug.recommendation?.exhaustedStates ?: 0)>0) Text("Dead-end check exhausted ${debug.recommendation!!.exhaustedStates} configurations, including all legal foundation moves. This conclusion depends on the recognized board and configured rules.")
            if(debug.recommendation?.requiresFoundationRisk==true) Text("Foundation risk: ${debug.recommendation.conservativeStatesExhausted} conservative configurations exhausted. This legal plan reaches a reveal or win, but an irreversible foundation move may still prevent a later win.")
            debug.recommendation?.takeIf { it.planSummary.isNotEmpty() }?.let { advice ->
                Text("${advice.planSummary}\n${advice.searchTransitions} simulated moves; ${if(advice.searchLimited) "bounded search, alternatives remain" else "search finished"}. Known stock runs retain their target; replans when the target arrives.")
                var position=state
                val transition=com.solitairevision.solver.StateTransition(com.solitairevision.solver.RuleValidator(debug.rules))
                Text(advice.plannedMoves.mapIndexed { i,move ->
                    val description="${i+1}. ${move.describe(position)}"
                    position=transition.apply(position,move)
                    description
                }.joinToString("\n"))
            }
            Text("Legal moves:\n${debug.legalMoves.joinToString("\n") { it.describe(state) }}")
        }
        Text("Foundation safety:\n${debug.rejected.joinToString("\n")}")
        debug.vision?.errors?.forEach { Text(it,color=MaterialTheme.colorScheme.error) }
    }
}

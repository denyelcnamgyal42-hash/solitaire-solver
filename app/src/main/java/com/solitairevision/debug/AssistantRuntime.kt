package com.solitairevision.debug

import android.graphics.Bitmap
import com.solitairevision.domain.*
import com.solitairevision.vision.VisionResult
import kotlinx.coroutines.flow.MutableStateFlow

data class PipelineTiming(val captureCopyMs: Long, val queueMs: Long, val frameChecksMs: Long,
    val recognitionMs: Long, val trackingMs: Long, val solverMs: Long, val processingMs: Long,
    val observedChangeToAdviceMs: Long?, val reusedPlan: Boolean, val preview: Boolean)

data class DebugSnapshot(val status: String = "Stopped", val vision: VisionResult? = null, val state: GameState? = null,
    val recommendation: RecommendedMove? = null, val legalMoves: List<Move> = emptyList(), val rejected: List<String> = emptyList(), val moveConfirmed: Boolean = false,
    val rules: GameRules = GameRules(), val stockInstruction: String? = null, val timing: PipelineTiming? = null)
object AssistantRuntime {
    val debug=MutableStateFlow(DebugSnapshot())
    val preview=MutableStateFlow<Bitmap?>(null)
    val running=MutableStateFlow(false)
    val paused=MutableStateFlow(false)
    val captureVisible=MutableStateFlow(true)
    @Volatile var uiVisible=false
    @Volatile var rescan=true
    @Volatile var capturePreview=false
    @Volatile var reset=false
}

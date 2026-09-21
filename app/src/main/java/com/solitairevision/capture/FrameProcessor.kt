package com.solitairevision.capture

import android.content.Context
import android.graphics.Bitmap
import com.solitairevision.debug.*
import com.solitairevision.persistence.AppSettings
import com.solitairevision.vision.*
import kotlin.math.abs
import com.solitairevision.domain.*
import com.solitairevision.solver.*
import com.solitairevision.tracker.SessionTracker

class FrameProcessor(context: Context): AutoCloseable {
    private val templates=TemplateBank().apply { load(context.assets) }
    private val parser=BoardParser(CardClassifier(templates))
    private val validator=FrameValidator()
    private var previous: IntArray?=null
    private var stable=0
    private var parsed=false
    private var rules=GameRules()
    private var tracker=SessionTracker(rules)
    private val recorder=SessionRecorder(context)
    fun process(frame: Bitmap, settings: AppSettings, manualPreview: Boolean = false) {
        if(AssistantRuntime.uiVisible && !manualPreview) return
        if(AssistantRuntime.reset || settings.rules!=rules) {
            rules=settings.rules; tracker=SessionTracker(rules); parsed=false; previous=null
            AssistantRuntime.reset=false; AssistantRuntime.rescan=true
        }
        if(AssistantRuntime.capturePreview) {
            AssistantRuntime.capturePreview=false
            // Keep only an explicitly requested preview, never write screen pixels to disk.
            AssistantRuntime.preview.value=frame.copy(Bitmap.Config.ARGB_8888,false)
        }
        if(validator.blocked(frame)) {
            AssistantRuntime.debug.value=DebugSnapshot("Screen capture is blocked by the source application.")
            previous=null; parsed=false; return
        }
        if(!manualPreview && (AssistantRuntime.paused.value || !AssistantRuntime.captureVisible.value)) return
        val board=crop(frame,settings.geometry.board)
        val small=Bitmap.createScaledBitmap(board,128,192,true)
        val pixels=IntArray(128*192); small.getPixels(pixels,0,128,0,0,128,192)
        if(small!==board) small.recycle()
        if(board!==frame) board.recycle()
        val old=previous
        val changed=old==null || pixels.indices.count { colorDifference(pixels[it],old[it])>20 }>=2
        previous=pixels
        if(changed) { stable=0; parsed=false; AssistantRuntime.debug.value=DebugSnapshot("Board changing — waiting for a stable frame") }
        else stable++
        if(AssistantRuntime.rescan) { parsed=false; AssistantRuntime.rescan=false }
        if((stable<2 && !manualPreview) || parsed) return
        parsed=true
        val result=parser.parse(frame,settings.geometry,settings.threshold)
        if(!result.safe) {
            AssistantRuntime.debug.value=DebugSnapshot("RESCAN REQUIRED: ${result.errors.joinToString("; ")}",vision=result)
            return
        }
        val session=tracker.observe(result.observation!!)
        if(session.rescanRequired) {
            AssistantRuntime.debug.value=DebugSnapshot("RESCAN REQUIRED: ${session.message}",vision=result)
            AssistantRuntime.rescan=true; return
        }
        val state=session.state!!
        val recommendation=MoveAdvisor(rules).advise(state,settings.searchDepth,settings.threshold,tracker.visited)
        tracker.recommend(recommendation)
        val legal=MoveGenerator(RuleValidator(rules)).generate(state)
        val rejected=legal.filter { it.type==MoveType.TABLEAU_TO_FOUNDATION || it.type==MoveType.WASTE_TO_FOUNDATION }.map { move ->
            val card=if(move.type==MoveType.WASTE_TO_FOUNDATION) state.waste.top!! else state.tableau[move.source].top!!
            "$card: ${FoundationSafety.explain(card,state)}"
        }
        AssistantRuntime.debug.value=DebugSnapshot(if(state.won) "Game complete" else session.message,result,state,recommendation,legal,rejected,session.moveConfirmed,rules)
        if(settings.recordSessions) recorder.append(ReplayRecord(timestamp=System.currentTimeMillis(),state=state,rules=rules,
            searchDepth=settings.searchDepth,threshold=settings.threshold,avoidedStates=tracker.visited,recommendation=recommendation,playerMoveConfirmed=session.moveConfirmed,advisorVersion=3))
    }
    private fun colorDifference(a: Int,b: Int)=abs((a shr 16 and 255)-(b shr 16 and 255))+abs((a shr 8 and 255)-(b shr 8 and 255))+abs((a and 255)-(b and 255))
    override fun close() { templates.close() }
}

package com.solitairevision.capture

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import android.util.Log
import com.solitairevision.debug.*
import com.solitairevision.persistence.AppSettings
import com.solitairevision.vision.*
import com.solitairevision.domain.*
import com.solitairevision.solver.*
import com.solitairevision.tracker.SessionTracker

class FrameProcessor(context: Context): AutoCloseable {
    private val templates=TemplateBank().apply { load(context.assets) }
    private val parser=BoardParser(CardClassifier(templates))
    private val validator=FrameValidator()
    private var previous: IntArray?=null
    private var scratch=IntArray(128*192)
    private var changeStartedAt: Long?=null
    private var lastChangedAt: Long?=null
    private var lastGeometry: BoardGeometry?=null
    private var stability: BoardStability?=null
    private var stable=0
    private var parsed=false
    private var retryAfter=0L
    private var rules=GameRules()
    private var tracker=SessionTracker(rules)
    private val recorder=SessionRecorder(context)
    private var lastSearchDepth: Int?=null
    private var lastThreshold: Float?=null
    fun process(frame: Bitmap, settings: AppSettings, manualPreview: Boolean = false,
                captureStartedAt: Long = SystemClock.elapsedRealtime(), captureCopyMs: Long = 0) {
        val started=SystemClock.elapsedRealtime()
        if(AssistantRuntime.uiVisible && !manualPreview) return
        if(AssistantRuntime.reset || settings.rules!=rules) {
            rules=settings.rules; tracker=SessionTracker(rules); parsed=false; previous=null; retryAfter=0L
            changeStartedAt=null; lastChangedAt=null
            AssistantRuntime.reset=false; AssistantRuntime.rescan=true
            AssistantRuntime.debug.value=DebugSnapshot("Waiting for the new board")
        }
        if(AssistantRuntime.capturePreview) {
            AssistantRuntime.capturePreview=false
            // Keep only an explicitly requested preview, never write screen pixels to disk.
            AssistantRuntime.preview.value=frame.copy(Bitmap.Config.ARGB_8888,false)
        }
        if(validator.blocked(frame)) {
            AssistantRuntime.debug.value=DebugSnapshot("Screen capture is blocked by the source application.")
            previous=null; parsed=false; changeStartedAt=null; lastChangedAt=null; return
        }
        if(!manualPreview && (AssistantRuntime.paused.value || !AssistantRuntime.captureVisible.value)) return
        if(lastGeometry!=settings.geometry) {
            lastGeometry=settings.geometry; stability=BoardStability(settings.geometry)
            previous=null; stable=0; parsed=false; retryAfter=0L
            changeStartedAt=null; lastChangedAt=null
        }
        val board=crop(frame,settings.geometry.board)
        val small=Bitmap.createScaledBitmap(board,128,192,true)
        val pixels=scratch; small.getPixels(pixels,0,128,0,0,128,192)
        if(small!==board) small.recycle()
        if(board!==frame) board.recycle()
        val old=previous
        val changed=old==null || stability!!.changed(pixels,old)
        previous=pixels
        scratch=old ?: IntArray(128*192)
        if(changed) {
            if(changeStartedAt==null) changeStartedAt=captureStartedAt
            lastChangedAt=captureStartedAt
            stable=0; parsed=false; retryAfter=0L
            val previousDebug=AssistantRuntime.debug.value
            val stockInstruction=previousDebug.stockInstruction ?: previousDebug.state?.let { previousDebug.recommendation?.knownStockRun(it,rules)?.instruction }
            AssistantRuntime.debug.value=DebugSnapshot("Board changing — waiting for a stable frame",stockInstruction=stockInstruction)
        }
        else stable++
        if(AssistantRuntime.rescan) { parsed=false; retryAfter=0L; AssistantRuntime.rescan=false }
        if((stable<2 && !manualPreview) || parsed) return
        if(!manualPreview && started<retryAfter) return
        // Mark a frame consumed only after advice succeeds. Exceptions must not
        // permanently suppress retries of an otherwise unchanged board.
        retryAfter=SystemClock.elapsedRealtime()+1500
        val recognitionStart=SystemClock.elapsedRealtime()
        if(!manualPreview) Log.i("SolitaireStability","firstChangeToRecognition=${changeStartedAt?.let { recognitionStart-it }} lastChangeToRecognition=${lastChangedAt?.let { recognitionStart-it }} stableSamples=$stable")
        val result=parser.parse(frame,settings.geometry,settings.threshold)
        val recognitionEnd=SystemClock.elapsedRealtime()
        if(!result.safe) {
            AssistantRuntime.debug.value=DebugSnapshot("RESCAN REQUIRED: ${result.errors.joinToString("; ")}",vision=result)
            Log.w("SolitaireScan",AssistantRuntime.debug.value.status)
            parsed=false; retryAfter=SystemClock.elapsedRealtime()+1500
            return
        }
        val session=tracker.observe(result.observation!!)
        val trackingEnd=SystemClock.elapsedRealtime()
        if(session.rescanRequired) {
            AssistantRuntime.debug.value=DebugSnapshot("RESCAN REQUIRED: ${session.message}",vision=result)
            Log.w("SolitaireScan",AssistantRuntime.debug.value.status)
            parsed=false; retryAfter=SystemClock.elapsedRealtime()+1500; return
        }
        val state=session.state!!
        val reusable=session.recommendation?.takeIf {
            lastSearchDepth==settings.searchDepth && lastThreshold==settings.threshold && !session.rescanRequired &&
                !state.requiresObservation && state.confidence>=settings.threshold.coerceAtLeast(.80f) && it.move.type!=MoveType.RESCAN_REQUIRED
        }?.copy(visionConfidence=state.confidence)
        val recommendation=session.planContinuation ?: reusable ?: MoveAdvisor(rules).advise(state,settings.searchDepth,settings.threshold,tracker.visited)
        val solverEnd=SystemClock.elapsedRealtime()
        lastSearchDepth=settings.searchDepth; lastThreshold=settings.threshold
        tracker.recommend(recommendation)
        val legal=MoveGenerator(RuleValidator(rules)).generate(state)
        val rejected=legal.filter { it.type==MoveType.TABLEAU_TO_FOUNDATION || it.type==MoveType.WASTE_TO_FOUNDATION }.map { move ->
            val card=if(move.type==MoveType.WASTE_TO_FOUNDATION) state.waste.top!! else state.tableau[move.source].top!!
            "$card: ${FoundationSafety.explain(card,state)}"
        }
        val finished=SystemClock.elapsedRealtime()
        parsed=true
        val timing=PipelineTiming(captureCopyMs,(started-captureStartedAt-captureCopyMs).coerceAtLeast(0),
            recognitionStart-started,recognitionEnd-recognitionStart,trackingEnd-recognitionEnd,solverEnd-trackingEnd,
            finished-started,if(manualPreview) null else changeStartedAt?.let { finished-it },
            session.planContinuation!=null || reusable!=null,manualPreview)
        changeStartedAt=null
        Log.i("SolitaireTiming", "copy=${timing.captureCopyMs} queue=${timing.queueMs} checks=${timing.frameChecksMs} recognition=${timing.recognitionMs} tracking=${timing.trackingMs} solver=${timing.solverMs} processing=${timing.processingMs} observedChange=${timing.observedChangeToAdviceMs} reused=${timing.reusedPlan} preview=${timing.preview}")
        AssistantRuntime.debug.value=DebugSnapshot(if(state.won) "Game complete" else session.message,result,state,recommendation,legal,rejected,session.moveConfirmed,rules,timing=timing)
        if(settings.recordSessions) recorder.append(ReplayRecord(timestamp=System.currentTimeMillis(),state=state,rules=rules,
            searchDepth=settings.searchDepth,threshold=settings.threshold,avoidedStates=tracker.visited,recommendation=recommendation,playerMoveConfirmed=session.moveConfirmed,advisorVersion=6,
            confirmedActions=session.confirmedActions,continuedPlan=session.planContinuation!=null,
            reusedRecommendation=session.planContinuation==null && reusable!=null))
    }
    override fun close() { templates.close() }
}

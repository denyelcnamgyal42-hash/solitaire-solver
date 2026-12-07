package com.solitairevision.overlay

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.view.*
import android.widget.*
import com.solitairevision.debug.*
import com.solitairevision.domain.describe
import com.solitairevision.domain.MoveType
import com.solitairevision.solver.instruction
import com.solitairevision.solver.knownStockRun
import com.solitairevision.persistence.*
import com.solitairevision.vision.VisionConfidence
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.combine

class AssistantOverlay(private val context: Context,private val scope: CoroutineScope): AutoCloseable {
    private val manager=context.getSystemService(WindowManager::class.java)
    private val store=SettingsStore(context)
    private val root=LinearLayout(context).apply {
        orientation=LinearLayout.VERTICAL; setPadding(18,10,18,10)
        background=GradientDrawable().apply { setColor(Color.rgb(20,32,45)); cornerRadius=20f; setStroke(2,Color.rgb(90,150,170)) }
        elevation=8f
    }
    private fun label(size: Float)=TextView(context).apply { setTextColor(Color.WHITE); textSize=size }
    private val title=label(13f).apply { text="♠ SOLVER  •  drag / tap to fold" }
    private val move=label(17f).apply { maxLines=3 }
    private val confidence=label(11f)
    private val buttons=LinearLayout(context)
    private val params=WindowManager.LayoutParams((240*context.resources.displayMetrics.density).toInt(),WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
        PixelFormat.TRANSLUCENT).apply { gravity=Gravity.TOP or Gravity.START; x=8; y=80 }
    private var collapsed=false
    private var attached=false
    private var firstSettings=true
    private var job: Job?=null
    fun show() {
        root.addView(title); root.addView(move); root.addView(confidence); root.addView(buttons)
        val rescan=Button(context).apply { text="Rescan"; textSize=11f; setOnClickListener { AssistantRuntime.rescan=true } }
        val pause=Button(context).apply { text="Pause"; textSize=11f; setOnClickListener {
            AssistantRuntime.paused.value=!AssistantRuntime.paused.value; AssistantRuntime.rescan=true
        } }
        buttons.addView(rescan,LinearLayout.LayoutParams(0,-2,1f)); buttons.addView(pause,LinearLayout.LayoutParams(0,-2,1f))
        var startX=0; var startY=0; var downX=0f; var downY=0f; var dragged=false
        title.setOnTouchListener { view,event ->
            when(event.actionMasked) {
                MotionEvent.ACTION_DOWN -> { startX=params.x;startY=params.y;downX=event.rawX;downY=event.rawY;dragged=false;true }
                MotionEvent.ACTION_MOVE -> {
                    val dx=event.rawX-downX;val dy=event.rawY-downY
                    dragged=dragged || kotlin.math.abs(dx)+kotlin.math.abs(dy)>10
                    val metrics=context.resources.displayMetrics
                    params.x=(startX+dx.toInt()).coerceIn(0,(metrics.widthPixels-root.width).coerceAtLeast(0))
                    params.y=(startY+dy.toInt()).coerceIn(0,(metrics.heightPixels-root.height-40).coerceAtLeast(0))
                    if(attached) manager.updateViewLayout(root,params)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if(!dragged) { view.performClick(); collapsed=!collapsed; move.visibility=if(collapsed) View.GONE else View.VISIBLE; confidence.visibility=move.visibility; buttons.visibility=move.visibility }
                    scope.launch { store.position(params.x,params.y) }; true
                }
                else -> false
            }
        }
        title.setOnClickListener { }
        manager.addView(root,params); attached=true
        job=scope.launch(Dispatchers.Main.immediate) {
            combine(AssistantRuntime.debug,AssistantRuntime.paused,store.flow) { debug,paused,settings -> Triple(debug,paused,settings) }.collect { (debug,paused,settings) ->
                if(firstSettings) { params.x=settings.overlayX; params.y=settings.overlayY; manager.updateViewLayout(root,params); firstSettings=false }
                pause.text=if(paused) "Resume" else "Pause"
                move.text=if(paused) "PAUSED" else debug.recommendation?.let { r -> debug.state?.let { r.instruction(it,debug.rules) } } ?: debug.stockInstruction ?: when {
                    debug.status.startsWith("Screen capture is blocked") -> "Screen capture is blocked by the source application."
                    debug.status.startsWith("RESCAN") -> "RESCAN REQUIRED"
                    else -> debug.status
                }
                val recommendation=debug.recommendation
                val noMove= recommendation?.move?.type==MoveType.NO_SAFE_MOVE && debug.state?.won!=true
                val deadEnd= recommendation?.move?.type==MoveType.DEAD_END
                confidence.text=when {
                    debug.status.startsWith("RESCAN") -> debug.status.removePrefix("RESCAN REQUIRED:").trim().substringBefore(';').take(160)+"\nRetrying automatically. Details in Debug."
                    debug.stockInstruction!=null -> "Stop at the named card and wait for the next move."
                    deadEnd -> "No route to uncover hidden cards or win for this recognized board. Rescan to verify."
                    noMove -> "Search found no recommendation. This does not prove the deal is lost."
                    recommendation!=null -> listOf(recommendation.planSummary,
                        if(debug.state?.let { recommendation.knownStockRun(it,debug.rules) }!=null) "Stop at the named card; then wait." else "",
                        if(settings.showConfidence) "Recognition: ${VisionConfidence.of(recommendation.visionConfidence)}" else "").filter { it.isNotEmpty() }.joinToString("\n")
                    else -> "Open Debug for details"
                }
                confidence.visibility=if((debug.status.startsWith("RESCAN") || settings.showConfidence || debug.stockInstruction!=null || noMove || deadEnd || !recommendation?.planSummary.isNullOrEmpty()) && !collapsed) View.VISIBLE else View.GONE
                if(collapsed) title.text=if(paused) "♠ PAUSED • tap to expand" else "♠ SOLVER • tap to expand"
                else title.text="♠ SOLVER • drag / tap to fold"
            }
        }
    }
    override fun close() { job?.cancel(); if(attached) { manager.removeView(root); attached=false } }
}

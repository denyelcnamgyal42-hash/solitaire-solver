package com.solitairevision.vision

import android.graphics.Bitmap
import android.graphics.Rect
import com.solitairevision.domain.*
import com.solitairevision.solver.RuleValidator
import kotlin.math.abs
import kotlin.math.roundToInt

data class SlotResult(val detected: DetectedCard?, val back: Boolean, val empty: Boolean, val confidence: Float)
class StockWasteDetector(private val classifier: CardClassifier) {
    fun detect(frame: Bitmap, roi: Rect, geometry: BoardGeometry, label: String): SlotResult {
        val image=copyRegion(frame,roi)
        val slot=try { classifier.slot(image) } finally { image.recycle() }
        val card=classifier.classify(frame,roi,geometry,label)
        if(card.confidence>=.80f && card.card!=null && card.confidence>slot.confidence) return SlotResult(card,false,false,card.confidence)
        return when {
            slot.confidence>=.92f && slot.label=="slot_empty" -> SlotResult(null,false,true,slot.confidence)
            slot.confidence>=.92f && slot.label=="slot_back" -> SlotResult(null,true,false,slot.confidence)
            else -> SlotResult(card,false,false,card.confidence)
        }
    }
}
class FoundationDetector(private val slots: StockWasteDetector) {
    fun detect(frame: Bitmap, rect: Rect, geometry: BoardGeometry, label: String) = slots.detect(frame,rect,geometry,label)
}
class TableauDetector(private val classifier: CardClassifier, private val slots: StockWasteDetector) {
    fun detect(frame: Bitmap, roi: Rect, geometry: BoardGeometry, index: Int, cards: MutableList<DetectedCard>, errors: MutableList<String>): TableauColumn {
        val height=(roi.width()*geometry.cardAspect).toInt()
        val first=Rect(roi.left,roi.top,roi.right,(roi.top+height).coerceAtMost(roi.bottom))
        val initial=slots.detect(frame,first,geometry,"column ${index+1}")
        if(initial.empty) return TableauColumn()
        if(geometry.hiddenStepRatio!=null && geometry.faceUpStepRatio!=null) return spaced(frame,roi,geometry,index,cards,errors)
        val edges=CardDetector().tops(frame,roi)
        // The calibrated top is always a candidate; final card bottom edges are removed below.
        val tops=(listOf(roi.top)+edges.filter { it-roi.top>roi.width()*.10 }).distinct().sorted()
        var hidden=0; var visibleSeen=false; var lastAccepted=-height
        val visible=mutableListOf<Card>()
        for(y in tops) {
            if(y+height>roi.bottom || y-lastAccepted<roi.width()*.10) continue
            if(lastAccepted>=0 && y-lastAccepted>=height*.90) break // bottom border of last full card
            val rect=Rect(roi.left,y,roi.right,y+height)
            // Canny locates the contrast edge, which can be just outside the card face.
            // Search a small alignment neighborhood without changing the card identity threshold.
            val candidates=(-2..2).mapNotNull { offset ->
                val shifted=Rect(rect).apply { offset(0,offset) }
                if(shifted.top<roi.top || shifted.bottom>roi.bottom) null else classifier.classify(frame,shifted,geometry,"column ${index+1}")
            }.sortedByDescending { it.confidence }
            val best=candidates.firstOrNull() ?: classifier.classify(frame,rect,geometry,"column ${index+1}")
            val alternative=candidates.firstOrNull { it.card!=best.card }
            val detected=if(alternative!=null && best.confidence-alternative.confidence<.04f) best.copy(confidence=best.confidence.coerceAtMost(.79f)) else best
            if(detected.card!=null && detected.confidence>=.80f) {
                visible.add(detected.card); cards.add(detected); visibleSeen=true; lastAccepted=y
            } else {
                val next=tops.firstOrNull { it>y+roi.width()*.08 } ?: (y+height)
                // Back strip templates can be supplied as slot_back__strip variants.
                val strip=Bitmap.createBitmap(frame,rect.left,rect.top,rect.width(),(next-y).coerceIn(1,height))
                val back=try { classifier.slot(strip) } finally { strip.recycle() }
                if(back.label=="slot_back" && back.confidence>=.92f && !visibleSeen) { hidden++; lastAccepted=y }
                else { errors.add("Unrecognized card/border in column ${index+1} at y=$y"); cards.add(detected) }
            }
        }
        if(visible.isEmpty() && hidden==0) errors.add("Column ${index+1} is neither confidently empty nor recognized")
        return TableauColumn(hidden,visible)
    }
    private fun spaced(frame: Bitmap,roi: Rect,g: BoardGeometry,index: Int,cards: MutableList<DetectedCard>,errors: MutableList<String>): TableauColumn {
        val height=(roi.width()*g.cardAspect).roundToInt()
        val edges=CardDetector().tops(frame,roi)
        var hidden=0; val visible=mutableListOf<Card>(); var top=roi.top
        while(top+height<=roi.bottom && hidden+visible.size<52) {
            val detected=(-2..2).mapNotNull { d ->
                if(top+d<roi.top || top+d+height>roi.bottom) null else classifier.classify(frame,Rect(roi.left,top+d,roi.right,top+d+height),g,"column ${index+1}")
            }.maxByOrNull { it.confidence }!!
            if(detected.card!=null && detected.confidence>=.80f) {
                visible.add(detected.card); cards.add(detected)
                val next=detected.roi.top+(roi.width()*g.faceUpStepRatio!!).roundToInt()
                if(edges.none { abs(it-next)<=3 }) break
                top=next
            } else if(visible.isEmpty()) {
                val next=roi.top+((hidden+1)*roi.width()*g.hiddenStepRatio!!).roundToInt()
                val back=(-1..1).mapNotNull { delta ->
                    val h=next-top+delta
                    if(h<4 || top+h>frame.height) null else {
                        val strip=copyRegion(frame,Rect(roi.left,top,roi.right,top+h))
                        try { classifier.slot(strip) } finally { strip.recycle() }
                    }
                }.filter { it.label=="slot_back" }.maxByOrNull { it.confidence }
                if(back==null || back.confidence<.92f) {
                    cards.add(detected); errors.add("Column ${index+1}: uncertain back/card at $top (${back?.confidence})"); break
                }
                hidden++;top=next
            } else {
                cards.add(detected);errors.add("Column ${index+1}: uncertain face-up card at $top");break
            }
        }
        if(top+height>roi.bottom) errors.add("Column ${index+1}: stack extends beyond calibrated crop")
        return TableauColumn(hidden,visible)
    }
}
class BoardParser(private val classifier: CardClassifier) {
    fun parse(frame: Bitmap, geometry: BoardGeometry, threshold: Float = .92f): VisionResult {
        val board=geometry.board.pixels(frame.width,frame.height)
        val errors=mutableListOf<String>(); val cards=mutableListOf<DetectedCard>()
        if(!geometry.calibrated) errors.add("Calibration required")
        if(geometry.frameAspect>0 && abs(frame.width.toFloat()/frame.height-geometry.frameAspect)>.02f) errors.add("Capture size/orientation changed: recalibrate")
        if(classifier.missing.isNotEmpty()) errors.add("Missing templates: ${classifier.missing.joinToString()}")
        if(frame.width>=frame.height) errors.add("Portrait capture required")
        if(geometry.regions().any { (_,r) -> val p=r.inside(geometry.board).pixels(frame.width,frame.height); p.width()<8 || p.height()<8 }) errors.add("Calibration contains a region smaller than 8 pixels")
        if(geometry.tableau.any { r -> val p=r.inside(geometry.board).pixels(frame.width,frame.height); p.height()<p.width()*geometry.cardAspect }) errors.add("Tableau crop must fit a full card")
        if(errors.isNotEmpty()) return VisionResult(null,cards,board,errors)
        fun roi(r: NormalizedRect)=r.inside(geometry.board).pixels(frame.width,frame.height)
        val slots=StockWasteDetector(classifier)
        val tableau=geometry.tableau.mapIndexed { i,r -> TableauDetector(classifier,slots).detect(frame,roi(r),geometry,i,cards,errors) }
        val foundationDetector=FoundationDetector(slots)
        val foundationConfidence=mutableListOf<Float>()
        val foundations=geometry.foundations.mapIndexed { i,r ->
            val result=foundationDetector.detect(frame,roi(r),geometry,"foundation ${i+1}")
            result.detected?.let { cards.add(it) }
            foundationConfidence.add(result.confidence)
            if(!result.empty && result.detected?.card?.suit!=Suit.entries[i]) errors.add("Foundation ${i+1}: suit/order ambiguous")
            if(result.confidence<threshold) errors.add("Foundation ${i+1}: low confidence")
            Foundation(Suit.entries[i],result.detected?.card?.rank?.value ?: 0)
        }
        val stock=slots.detect(frame,roi(geometry.stock),geometry,"stock")
        val waste=slots.detect(frame,roi(geometry.waste),geometry,"waste")
        waste.detected?.let { cards.add(it) }
        if((!stock.back && !stock.empty) || stock.confidence<threshold) errors.add("Stock occupancy uncertain")
        if(waste.back || waste.confidence<threshold) errors.add("Waste uncertain")
        if(cards.any { it.card==null || it.confidence<threshold.coerceAtLeast(.80f) }) errors.add("Visible card confidence below threshold")
        // Remaining counts are resolved conservatively by the session tracker; initial stock count uses the deck total only with empty waste.
        val knownCount=tableau.sumOf { it.faceDownCount+it.cards.size }+foundations.sumOf { it.rank }+(if(waste.empty)0 else 1)
        val countKnown=stock.empty || waste.empty
        val unknownStock=if(stock.back) { if(countKnown) (52-knownCount).coerceAtLeast(1) else 1 } else 0
        val wasteCards=if(waste.empty) emptyList() else if(stock.empty) List((52-knownCount).coerceAtLeast(0)) { null }+waste.detected?.card else listOf(waste.detected?.card)
        val fresh=foundations.all { it.rank==0 } && tableau.sumOf { it.faceDownCount }==21 && tableau.sumOf { it.cards.size }==7 && waste.empty
        val state=GameState(tableau,foundations,StockState(List(unknownStock) { null },countKnown=countKnown,redealCountKnown=fresh),WasteState(wasteCards),
            (cards.map { it.confidence }+foundationConfidence+stock.confidence+waste.confidence).minOrNull() ?: 0f)
        errors.addAll(RuleValidator().errors(state))
        if(stock.empty && waste.empty && knownCount!=52) errors.add("Deck count inconsistent: $knownCount cards accounted for")
        return VisionResult(if(errors.isEmpty()) ObservedGameState(state,System.currentTimeMillis()) else null,cards,board,errors)
    }
}

package com.solitairevision.tracker

import com.solitairevision.domain.*

/** Maintains physical order (waste bottom to top, then next stock draw to last).
 * Incomplete cycles may contain unknown slots; public known cards never imply guessed positions.
 */
class StockTracker(private val rules: GameRules = GameRules()) {
    fun afterMove(before: GameState, move: Move, expected: GameState, observed: GameState): GameState? {
        var result=expected
        if(move.type==MoveType.DRAW_STOCK) {
            val top=observed.waste.top ?: return null
            if(expected.waste.top!=null && expected.waste.top!=top) return null
            var waste=expected.waste.cards.dropLast(1)+top
            var remaining=expected.stock.remaining
            var countKnown=before.stock.countKnown
            if(!countKnown) {
                if(observed.stock.remaining.isEmpty()) {
                    val total=52-observed.tableau.sumOf { it.faceDownCount+it.cards.size }-observed.foundations.sumOf { it.rank }
                    if(total<1) return null
                    waste=if(rules.drawCount==1 && waste.size<=total) List(total-waste.size) { null }+waste
                        else List(total-1) { null }+top // Draw-3 group alignment was not observable.
                    remaining=emptyList(); countKnown=true
                } else remaining=listOf(null)
            }
            result=expected.copy(waste=WasteState(waste),stock=expected.stock.copy(remaining=remaining,countKnown=countKnown),requiresObservation=false)
        }
        // Playing the waste can uncover a previously unobserved card (especially draw-3).
        if(move.type in listOf(MoveType.WASTE_TO_TABLEAU,MoveType.WASTE_TO_FOUNDATION) && result.waste.cards.isNotEmpty() && result.waste.top==null) {
            val top=observed.waste.top ?: return null
            result=result.copy(waste=WasteState(result.waste.cards.dropLast(1)+top),requiresObservation=false)
        }
        return synchronize(result)
    }
    fun synchronize(state: GameState): GameState {
        val slots=state.waste.cards+state.stock.remaining
        val complete=slots.isNotEmpty() && state.stock.countKnown && slots.all { it!=null }
        val cycle=KnownStockCycle(slots.filterNotNull(),complete,state.waste.cards.size)
        return state.copy(stock=state.stock.copy(knownCycle=cycle))
    }
}

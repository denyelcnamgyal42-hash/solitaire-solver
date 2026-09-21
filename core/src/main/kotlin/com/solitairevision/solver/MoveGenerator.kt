package com.solitairevision.solver

import com.solitairevision.domain.*

class MoveGenerator(private val validator: RuleValidator = RuleValidator()) {
    fun generate(state: GameState): List<Move> = buildList {
        if(state.requiresObservation) return@buildList
        for (i in 0..6) {
            val column=state.tableau[i]
            if(column.faceDownCount>0 && column.cards.isEmpty()) add(Move(MoveType.FLIP_TABLEAU, source = i))
            if(column.top?.let { validator.toFoundation(it,state) }==true) add(Move(MoveType.TABLEAU_TO_FOUNDATION, source = i))
            for (j in 0..6) if(j!=i) for (k in column.cards.indices) {
                // Avoid allocating every impossible source/destination combination.
                if(validator.accepts(column.cards[k],state.tableau[j])) {
                    val move=Move(MoveType.TABLEAU_TO_TABLEAU,i,j,k)
                    if(validator.legal(state,move)) add(move)
                }
            }
            if(state.waste.top?.let { validator.accepts(it,column) }==true) add(Move(MoveType.WASTE_TO_TABLEAU, destination = i))
        }
        for(type in listOf(MoveType.WASTE_TO_FOUNDATION,MoveType.DRAW_STOCK,MoveType.RECYCLE_STOCK)) {
            val move=Move(type)
            if(validator.legal(state,move)) add(move)
        }
    }
}

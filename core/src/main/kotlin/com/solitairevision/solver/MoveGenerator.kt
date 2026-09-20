package com.solitairevision.solver

import com.solitairevision.domain.*

class MoveGenerator(private val validator: RuleValidator = RuleValidator()) {
    fun generate(state: GameState): List<Move> = buildList {
        for (i in 0..6) {
            add(Move(MoveType.FLIP_TABLEAU, source = i))
            add(Move(MoveType.TABLEAU_TO_FOUNDATION, source = i))
            for (j in 0..6) for (k in state.tableau[i].cards.indices) add(Move(MoveType.TABLEAU_TO_TABLEAU, i, j, k))
            add(Move(MoveType.WASTE_TO_TABLEAU, destination = i))
        }
        add(Move(MoveType.WASTE_TO_FOUNDATION))
        add(Move(MoveType.DRAW_STOCK))
        add(Move(MoveType.RECYCLE_STOCK))
    }.filter { validator.legal(state, it) }
}

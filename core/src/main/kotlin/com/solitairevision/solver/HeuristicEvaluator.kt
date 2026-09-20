package com.solitairevision.solver

import com.solitairevision.domain.*

class HeuristicEvaluator {
    fun evaluate(state: GameState): Int = state.foundations.sumOf { it.rank } * 25 - state.tableau.sumOf { it.faceDownCount } * 250 +
        state.tableau.count { it.faceDownCount > 0 && it.cards.isEmpty() } * 230 +
        state.tableau.count { it.isEmpty } * 35 - state.waste.cards.size * 2

    fun reason(state: GameState, move: Move): ReasonCode = when {
        move.type == MoveType.FLIP_TABLEAU -> ReasonCode.REVEALS_HIDDEN_CARD
        move.source >= 0 && state.tableau[move.source].faceDownCount > 0 &&
            ((move.type == MoveType.TABLEAU_TO_TABLEAU && move.cardIndex == 0) ||
             (move.type == MoveType.TABLEAU_TO_FOUNDATION && state.tableau[move.source].cards.size == 1)) -> ReasonCode.REVEALS_HIDDEN_CARD
        move.type == MoveType.TABLEAU_TO_FOUNDATION || move.type == MoveType.WASTE_TO_FOUNDATION -> ReasonCode.SAFE_FOUNDATION_ADVANCE
        move.type == MoveType.WASTE_TO_TABLEAU -> ReasonCode.PLAYS_STOCK_CARD
        move.type == MoveType.DRAW_STOCK || move.type == MoveType.RECYCLE_STOCK -> ReasonCode.STOCK_ADVANCE_REQUIRED
        move.type == MoveType.TABLEAU_TO_TABLEAU && move.cardIndex == 0 -> ReasonCode.CREATES_EMPTY_COLUMN
        else -> ReasonCode.UNBLOCKS_TABLEAU
    }
    fun priority(state: GameState, move: Move): Int = when (reason(state,move)) {
        ReasonCode.REVEALS_HIDDEN_CARD -> 500
        ReasonCode.PLAYS_STOCK_CARD -> 100
        ReasonCode.SAFE_FOUNDATION_ADVANCE -> 80
        ReasonCode.CREATES_EMPTY_COLUMN -> if (state.tableau.any { it.top?.rank == Rank.KING } || state.waste.top?.rank == Rank.KING) 70 else 5
        ReasonCode.STOCK_ADVANCE_REQUIRED -> -5
        else -> 0
    }
}

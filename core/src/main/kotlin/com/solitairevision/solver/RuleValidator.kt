package com.solitairevision.solver

import com.solitairevision.domain.*

class RuleValidator(val rules: GameRules = GameRules()) {
    fun stacks(child: Card, parent: Card) = child.rank.value + 1 == parent.rank.value && child.color != parent.color
    fun ordered(cards: List<Card>) = cards.zipWithNext().all { (parent, child) -> stacks(child, parent) }
    fun accepts(card: Card, column: TableauColumn): Boolean = when {
        column.top != null -> stacks(card, column.top!!)
        column.faceDownCount > 0 -> false
        else -> !rules.kingsOnlyEmpty || card.rank == Rank.KING
    }
    fun toFoundation(card: Card, state: GameState) = state.foundation(card.suit) + 1 == card.rank.value
    fun legal(state: GameState, move: Move): Boolean {
        if (state.requiresObservation) return false
        val source = state.tableau.getOrNull(move.source)
        val destination = state.tableau.getOrNull(move.destination)
        return when (move.type) {
            MoveType.TABLEAU_TO_TABLEAU -> source != null && destination != null && move.source != move.destination &&
                move.cardIndex in source.cards.indices && ordered(source.cards.drop(move.cardIndex)) && accepts(source.cards[move.cardIndex], destination)
            MoveType.WASTE_TO_TABLEAU -> state.waste.top != null && destination != null && accepts(state.waste.top!!, destination)
            MoveType.TABLEAU_TO_FOUNDATION -> source?.top?.let { toFoundation(it, state) } == true
            MoveType.WASTE_TO_FOUNDATION -> state.waste.top?.let { toFoundation(it, state) } == true
            MoveType.FLIP_TABLEAU -> source != null && source.faceDownCount > 0 && source.cards.isEmpty()
            MoveType.DRAW_STOCK -> state.stock.remaining.isNotEmpty()
            MoveType.RECYCLE_STOCK -> state.stock.remaining.isEmpty() && state.waste.cards.isNotEmpty() && (rules.maxRedeals == null || (state.stock.redealCountKnown && state.stock.redeals < rules.maxRedeals))
            else -> false
        }
    }
    fun errors(state: GameState): List<String> = buildList {
        val physical = state.tableau.flatMap { it.cards } + state.stock.remaining.filterNotNull() + state.waste.cards.filterNotNull()
        if (physical.size != physical.toSet().size) add("Duplicate physical card")
        if (physical.any { it.rank.value <= state.foundation(it.suit) }) add("Card already in foundation")
        if (state.tableau.any { !ordered(it.cards) }) add("Illegal visible tableau sequence")
        val count = state.tableau.sumOf { it.faceDownCount + it.cards.size } + state.stock.remaining.size + state.waste.cards.size + state.foundations.sumOf { it.rank }
        if (count > 52) add("More than 52 physical cards")
        if (!state.confidence.isFinite() || state.confidence !in 0f..1f) add("Invalid confidence")
    }
}

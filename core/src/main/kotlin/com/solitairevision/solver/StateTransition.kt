package com.solitairevision.solver

import com.solitairevision.domain.*

class StateTransition(private val validator: RuleValidator = RuleValidator()) {
    fun apply(state: GameState, move: Move): GameState {
        require(validator.legal(state, move)) { "Illegal move: $move" }
        val columns = state.tableau.toMutableList()
        var result = state
        when (move.type) {
            MoveType.TABLEAU_TO_TABLEAU -> {
                val source = columns[move.source]
                columns[move.destination] = columns[move.destination].copy(cards = columns[move.destination].cards + source.cards.drop(move.cardIndex))
                columns[move.source] = source.copy(cards = source.cards.take(move.cardIndex))
            }
            MoveType.WASTE_TO_TABLEAU -> {
                columns[move.destination] = columns[move.destination].copy(cards = columns[move.destination].cards + state.waste.top!!)
                result = removeWaste(state)
            }
            MoveType.TABLEAU_TO_FOUNDATION, MoveType.WASTE_TO_FOUNDATION -> {
                val card = if (move.type == MoveType.WASTE_TO_FOUNDATION) state.waste.top!! else columns[move.source].top!!
                if (move.type == MoveType.WASTE_TO_FOUNDATION) result = removeWaste(state)
                else columns[move.source] = columns[move.source].copy(cards = columns[move.source].cards.dropLast(1))
                result = result.copy(foundations = state.foundations.map { if (it.suit == card.suit) it.copy(rank = card.rank.value) else it })
            }
            MoveType.FLIP_TABLEAU -> result = state.copy(requiresObservation = true) // Unknown remains unknown until pixels reveal it.
            MoveType.DRAW_STOCK -> {
                val drawn = if(state.stock.countKnown) state.stock.remaining.take(validator.rules.drawCount) else List(validator.rules.drawCount) { null }
                val cycle = state.stock.knownCycle
                result = state.copy(stock = state.stock.copy(remaining = if(state.stock.countKnown) state.stock.remaining.drop(drawn.size) else listOf(null), knownCycle = cycle.copy(currentIndex = cycle.currentIndex + drawn.size)),
                    waste = WasteState(state.waste.cards + drawn), requiresObservation = drawn.last() == null)
            }
            MoveType.RECYCLE_STOCK -> result = state.copy(stock = state.stock.copy(remaining = state.waste.cards, redeals = state.stock.redeals + 1,
                knownCycle = state.stock.knownCycle.copy(currentIndex = 0)), waste = WasteState())
            else -> error("Not a state transition")
        }
        return result.copy(tableau = columns)
    }
    private fun removeWaste(state: GameState): GameState {
        val cycle = state.stock.knownCycle
        val index = cycle.cards.indexOf(state.waste.top)
        val nextCycle = cycle.copy(cards = cycle.cards.filterNot { it == state.waste.top },
            currentIndex = (cycle.currentIndex - if (index in 0 until cycle.currentIndex) 1 else 0).coerceAtLeast(0))
        val remaining=state.waste.cards.dropLast(1)
        return state.copy(waste = WasteState(remaining), stock = state.stock.copy(knownCycle = nextCycle),
            requiresObservation=remaining.isNotEmpty() && remaining.last()==null)
    }
}

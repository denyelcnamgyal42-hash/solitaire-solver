package com.solitairevision.solver

import com.solitairevision.domain.*

object FoundationSafety {
    fun isSafe(card: Card, state: GameState): Boolean {
        if (state.foundation(card.suit) + 1 != card.rank.value) return false
        if (card.rank.value <= 2) return true
        return Suit.entries.filter { it.color != card.color }.all { state.foundation(it) >= card.rank.value - 1 } &&
            Suit.entries.filter { it.color == card.color && it != card.suit }.all { state.foundation(it) >= card.rank.value - 2 }
    }
    fun explain(card: Card, state: GameState) = if (isSafe(card,state)) "Safe: supporting foundations have advanced"
        else "Rejected: irreversible; lower opposite-color cards or same-color support may still need this parent"
}

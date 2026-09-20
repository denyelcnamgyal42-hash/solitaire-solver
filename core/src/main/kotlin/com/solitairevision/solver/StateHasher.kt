package com.solitairevision.solver

import com.solitairevision.domain.*

object StateHasher {
    // Canonical column ordering eliminates equivalent King-to-empty-column shuffles.
    fun key(state: GameState, rules: GameRules = GameRules()): String = buildString {
        append(state.tableau.map { "${it.faceDownCount}:${it.cards.joinToString(",")}" }.sorted().joinToString("|"))
        append('/'); append(Suit.entries.map { state.foundation(it) }.joinToString(","))
        append('/'); append(state.stock.remaining.joinToString(",") { it?.toString() ?: "?" })
        append('/'); append(state.waste.cards.joinToString(",") { it?.toString() ?: "?" })
        // With unlimited redeals, a new counter must not defeat cycle detection.
        if (rules.maxRedeals != null) { append('/'); append(state.stock.redeals) }
        append('/'); append(state.requiresObservation)
        append('/'); append(state.stock.countKnown); append('/'); append(state.stock.redealCountKnown)
    }
}

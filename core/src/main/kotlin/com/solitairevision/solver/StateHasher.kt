package com.solitairevision.solver

import com.solitairevision.domain.*

object StateHasher {
    internal data class StructuralKey(val columns: List<TableauColumn>, val foundations: List<Int>,
        val stock: List<Card?>, val waste: List<Card?>, val redeals: Int?, val observation: Boolean,
        val countKnown: Boolean, val redealCountKnown: Boolean)
    private val columnOrder=Comparator<TableauColumn> { a,b ->
        var order=a.faceDownCount.compareTo(b.faceDownCount)
        if(order==0) order=a.cards.size.compareTo(b.cards.size)
        if(order==0) for(i in a.cards.indices) {
            order=(a.cards[i].rank.value*4+a.cards[i].suit.ordinal).compareTo(b.cards[i].rank.value*4+b.cards[i].suit.ordinal)
            if(order!=0) break
        }
        order
    }
    // Same equivalence relation as the persistent text key, without card formatting.
    internal fun structural(state: GameState,rules: GameRules)=StructuralKey(state.tableau.sortedWith(columnOrder),
        Suit.entries.map { state.foundation(it) },state.stock.remaining,state.waste.cards,
        state.stock.redeals.takeIf { rules.maxRedeals!=null },state.requiresObservation,state.stock.countKnown,state.stock.redealCountKnown)

    // Canonical column ordering eliminates equivalent King-to-empty-column shuffles.
    fun key(state: GameState, rules: GameRules = GameRules()): String = buildString {
        val columns=state.tableau.map { column -> buildString {
            append(column.faceDownCount); append(':'); appendCards(column.cards)
        } }.sorted()
        columns.forEachIndexed { i,column -> if(i>0) append('|'); append(column) }
        append('/')
        Suit.entries.forEachIndexed { i,suit -> if(i>0) append(','); append(state.foundation(suit)) }
        append('/'); appendCards(state.stock.remaining)
        append('/'); appendCards(state.waste.cards)
        // With unlimited redeals, a new counter must not defeat cycle detection.
        if (rules.maxRedeals != null) { append('/'); append(state.stock.redeals) }
        append('/'); append(state.requiresObservation)
        append('/'); append(state.stock.countKnown); append('/'); append(state.stock.redealCountKnown)
    }
    private fun StringBuilder.appendCards(cards: List<Card?>) {
        cards.forEachIndexed { i,card ->
            if(i>0) append(',')
            if(card==null) append('?') else { append(card.rank.label); append(card.suit.symbol) }
        }
    }
}

package com.solitairevision

import com.solitairevision.domain.*
import com.solitairevision.solver.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class StateKeyTest {
    // Frozen serialization oracle from advisor v3. Persisted history must remain byte-identical.
    private fun referenceKey(state: GameState,rules: GameRules)=buildString {
        append(state.tableau.map { "${it.faceDownCount}:${it.cards.joinToString(",")}" }.sorted().joinToString("|"))
        append('/');append(Suit.entries.map { state.foundation(it) }.joinToString(","))
        append('/');append(state.stock.remaining.joinToString(",") { it?.toString() ?: "?" })
        append('/');append(state.waste.cards.joinToString(",") { it?.toString() ?: "?" })
        if(rules.maxRedeals!=null) { append('/');append(state.stock.redeals) }
        append('/');append(state.requiresObservation)
        append('/');append(state.stock.countKnown);append('/');append(state.stock.redealCountKnown)
    }
    @Test fun structuralAndPersistentKeysAgreeAcrossStateChanges() {
        val random=Random(813)
        val deck=Suit.entries.flatMap { suit -> Rank.entries.map { Card(it,suit) } }
        repeat(100) {
            val cards=deck.shuffled(random)
            val state=GameState(tableau=List(7) { i -> TableauColumn(random.nextInt(22),cards.drop(i*3).take(random.nextInt(4))) },
                stock=StockState(listOf(null)+cards.takeLast(4),redeals=random.nextInt(4)),waste=WasteState(cards.takeLast(2)))
            val variants=listOf(state,state.copy(tableau=state.tableau.shuffled(random)),
                state.copy(foundations=state.foundations.reversed()),state.copy(confidence=.95f),
                state.copy(stock=state.stock.copy(knownCycle=KnownStockCycle(cards.take(5),true,3))),
                state.copy(stock=state.stock.copy(redeals=state.stock.redeals+1)),
                state.copy(stock=state.stock.copy(remaining=state.stock.remaining.reversed())),
                state.copy(stock=state.stock.copy(countKnown=false)),state.copy(stock=state.stock.copy(redealCountKnown=false)),
                state.copy(requiresObservation=true),state.copy(waste=WasteState(state.waste.cards.reversed())),
                state.copy(foundations=state.foundations.map { f -> if(f.suit==Suit.SPADES) f.copy(rank=1) else f }),
                state.copy(tableau=state.tableau.mapIndexed { i,c -> if(i==0)c.copy(faceDownCount=c.faceDownCount+1) else c }))
            for(rules in listOf(GameRules(),GameRules(maxRedeals=3))) {
                for(a in variants) assertEquals(referenceKey(a,rules),StateHasher.key(a,rules))
                for(a in variants) for(b in variants)
                    assertEquals(referenceKey(a,rules)==referenceKey(b,rules),StateHasher.structural(a,rules)==StateHasher.structural(b,rules))
            }
        }
    }
}

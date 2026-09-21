package com.solitairevision

import com.solitairevision.domain.*
import com.solitairevision.solver.*
import org.junit.Assert.*
import org.junit.Test

class SolverTest {
    @Test fun usefulRightColumnRevealPrecedesUnknownStock() {
        val state=GameState(tableau=List(7) { i -> when(i) {
            0 -> TableauColumn(cards=listOf(c(7,Suit.SPADES)))
            6 -> TableauColumn(3,listOf(c(6,Suit.HEARTS)))
            else -> TableauColumn()
        } },stock=StockState(listOf(null,null)))
        assertEquals(Move(MoveType.TABLEAU_TO_TABLEAU,6,0,0),MoveAdvisor().advise(state).move)
    }
    @Test fun neutralRearrangementDoesNotMaskStockDraw() {
        val state=board(TableauColumn(cards=listOf(c(9,Suit.HEARTS),c(8,Suit.SPADES))),
            TableauColumn(cards=listOf(c(9,Suit.DIAMONDS)))).copy(stock=StockState(remaining=listOf(null)))
        for(depth in listOf(1,5,12)) assertEquals(MoveType.DRAW_STOCK,MoveAdvisor().advise(state,depth).move.type)
        val drawn=StateTransition().apply(state,Move(MoveType.DRAW_STOCK))
        assertEquals(MoveType.NO_SAFE_MOVE,MoveAdvisor().advise(state,avoid=setOf(StateHasher.key(drawn))).move.type)
    }
    @Test fun exhaustiveFoundationSupport() {
        for (suit in Suit.entries) for (rank in 1..13) for (a in 0..13) for (b in 0..13) {
            val opposite = Suit.entries.filter { it.color != suit.color }
            val state = GameState(foundations=Suit.entries.map { Foundation(it,when(it) { suit -> rank-1; opposite[0] -> a; opposite[1] -> b; else -> (rank-2).coerceAtLeast(0) }) })
            assertEquals(rank <= 2 || (a >= rank-1 && b >= rank-1),FoundationSafety.isSafe(c(rank,suit),state))
        }
    }
    @Test fun revealsHiddenBeforeFoundation() {
        val state = board(TableauColumn(cards=listOf(c(8,Suit.HEARTS))),TableauColumn(2,listOf(c(7,Suit.CLUBS))),TableauColumn(cards=listOf(c(1))))
        val advice = MoveAdvisor().advise(state)
        assertEquals(Move(MoveType.TABLEAU_TO_TABLEAU,1,0,0),advice.move)
        assertEquals(ReasonCode.REVEALS_HIDDEN_CARD,advice.reasonCode)
    }
    @Test fun legalButDangerousFoundationNeverSearched() {
        val state = board(TableauColumn(cards=listOf(c(6,Suit.HEARTS)))).copy(foundations=Suit.entries.map { Foundation(it,if(it==Suit.HEARTS)5 else 0) })
        assertTrue(RuleValidator().toFoundation(c(6,Suit.HEARTS),state))
        assertFalse(FoundationSafety.isSafe(c(6,Suit.HEARTS),state))
        assertEquals(MoveType.NO_SAFE_MOVE,MoveAdvisor().advise(state).move.type)
    }
    @Test fun refusesUncertainAndInvalidBoards() {
        assertEquals(MoveType.RESCAN_REQUIRED,MoveAdvisor().advise(GameState(confidence=.79f)).move.type)
        val state = board(TableauColumn(cards=listOf(c(1))),TableauColumn(cards=listOf(c(1))))
        assertEquals(MoveType.RESCAN_REQUIRED,MoveAdvisor().advise(state).move.type)
    }
    @Test fun unknownDrawIsFrontier() {
        val state = GameState(stock=StockState(remaining=listOf(null,null)))
        val move = MoveAdvisor().advise(state).move
        assertEquals(MoveType.DRAW_STOCK,move.type)
        val next = StateTransition().apply(state,move)
        assertNull(next.waste.top)
        assertTrue(next.requiresObservation)
    }
    @Test fun symmetryAndUnlimitedRedealsDoNotCreateLoops() {
        val state = board(TableauColumn(cards=listOf(c(13))))
        assertEquals(MoveType.NO_SAFE_MOVE,MoveAdvisor().advise(state).move.type)
        assertEquals(StateHasher.key(state),StateHasher.key(state.copy(tableau=state.tableau.reversed(),stock=StockState(redeals=5))))
    }
    @Test fun deterministicAndBounded() {
        val state = board(TableauColumn(3,listOf(c(6,Suit.HEARTS))),TableauColumn(cards=listOf(c(7))))
        val engine=SearchEngine()
        assertEquals(engine.search(state),engine.search(state))
        assertTrue(engine.search(state,12,maxNodes=10).visited<=10)
    }
}

package com.solitairevision

import com.solitairevision.domain.*
import com.solitairevision.solver.*
import com.solitairevision.tracker.*
import org.junit.Assert.*
import org.junit.Test

class StockTest {
    @Test fun advisorStopsUnproductiveLearnedStockCycle() {
        val sequence=listOf(c(8,Suit.SPADES),c(10,Suit.SPADES))
        var physical=GameState(stock=StockState(sequence))
        val tracker=SessionTracker()
        tracker.observe(ObservedGameState(physical.copy(stock=StockState(List(2){null})),0))
        var stopped=false
        for(step in 1..8) {
            val advice=MoveAdvisor().advise(tracker.session.state!!,avoid=tracker.visited)
            if(advice.move.type==MoveType.NO_SAFE_MOVE) { stopped=true; break }
            assertTrue(advice.move.type in listOf(MoveType.DRAW_STOCK,MoveType.RECYCLE_STOCK))
            tracker.recommend(advice)
            physical=StateTransition().apply(physical,advice.move)
            val observed=physical.copy(stock=StockState(List(physical.stock.remaining.size){null}),
                waste=WasteState(listOfNotNull(physical.waste.top)))
            val session=tracker.observe(ObservedGameState(observed,step.toLong()))
            assertFalse(session.message,session.rescanRequired)
            assertTrue(session.moveConfirmed)
        }
        assertTrue("Unproductive stock must not cycle indefinitely",stopped)
        assertTrue(tracker.session.state!!.stock.knownCycle.complete)
    }
    @Test fun playingWasteStopsSearchAtUnknownNewTop() {
        val before=GameState(waste=WasteState(listOf(null,c(1))))
        val move=Move(MoveType.WASTE_TO_FOUNDATION)
        val predicted=StateTransition().apply(before,move)
        assertTrue(predicted.requiresObservation)
        val observed=predicted.copy(waste=WasteState(listOf(c(8))),requiresObservation=false)
        val after=StockTracker().afterMove(before,move,predicted,observed)!!
        assertFalse(after.requiresObservation); assertEquals(c(8),after.waste.top)
    }
    @Test fun learnsWholeDrawOneCycleAndRetainsOrderAfterRedeal() {
        val sequence=listOf(c(6,Suit.DIAMONDS),c(9,Suit.HEARTS),c(7,Suit.DIAMONDS),c(4,Suit.DIAMONDS))
        val tracker=SessionTracker()
        tracker.observe(ObservedGameState(GameState(stock=StockState(List(4){null})),0))
        sequence.forEachIndexed { i,card ->
            tracker.observe(ObservedGameState(GameState(stock=StockState(List(3-i){null}),waste=WasteState(listOf(card))),i+1L))
        }
        val learned=tracker.session.state!!
        assertEquals(sequence,learned.stock.knownCycle.cards)
        assertTrue(learned.stock.knownCycle.complete); assertEquals(4,learned.stock.knownCycle.currentIndex)
        val recycled=tracker.observe(ObservedGameState(GameState(stock=StockState(List(4){null})),5)).state!!
        assertEquals(sequence,recycled.stock.remaining); assertEquals(1,recycled.stock.redeals)
        assertEquals(0,recycled.stock.knownCycle.currentIndex)
    }
    @Test fun removeWastePreservesSequenceAndIndex() {
        val sequence=listOf(c(13,Suit.HEARTS),c(5,Suit.CLUBS),c(11,Suit.CLUBS),c(4,Suit.DIAMONDS))
        val state=GameState(tableau=List(7){ if(it==0) TableauColumn(cards=listOf(c(6,Suit.HEARTS))) else TableauColumn() },
            stock=StockState(sequence.drop(2),KnownStockCycle(sequence,true,2)),waste=WasteState(sequence.take(2)))
        val after=StateTransition().apply(state,Move(MoveType.WASTE_TO_TABLEAU,destination=0))
        assertEquals(listOf(sequence[0],sequence[2],sequence[3]),after.stock.knownCycle.cards)
        assertEquals(1,after.stock.knownCycle.currentIndex)
        assertEquals(sequence[0],after.waste.top)
    }
    @Test fun partialDrawThreeDoesNotPretendCycleIsKnown() {
        val tracker=SessionTracker(GameRules(3))
        val initial=GameState(stock=StockState(List(6){null}))
        tracker.observe(ObservedGameState(initial,0))
        tracker.observe(ObservedGameState(initial.copy(stock=StockState(List(3){null}),waste=WasteState(listOf(c(8)))),1))
        tracker.observe(ObservedGameState(initial.copy(stock=StockState(),waste=WasteState(listOf(c(12)))),2))
        assertFalse(tracker.session.state!!.stock.knownCycle.complete)
        assertEquals(listOf(null,null,c(8),null,null,c(12)),tracker.session.state!!.waste.cards)
    }
    @Test fun finiteRedealsRequireKnownPriorCount() {
        val state=GameState(waste=WasteState(listOf(c(8))),stock=StockState(redealCountKnown=false))
        assertFalse(RuleValidator(GameRules(maxRedeals=3)).legal(state,Move(MoveType.RECYCLE_STOCK)))
        assertTrue(RuleValidator().legal(state,Move(MoveType.RECYCLE_STOCK)))
    }
    @Test fun resetForgetsPriorCycle() {
        val tracker=SessionTracker(); tracker.observe(ObservedGameState(GameState(stock=StockState(listOf(c(8)))),1))
        tracker.reset(); assertNull(tracker.session.state); assertTrue(tracker.visited.isEmpty())
    }
    @Test fun exhaustedPartialCyclePadsUnknownEarlierWaste() {
        val foundations=Suit.entries.map { Foundation(it,12) }
        val before=GameState(foundations=foundations,stock=StockState(listOf(null),countKnown=false),waste=WasteState(listOf(c(13,Suit.HEARTS))))
        val move=Move(MoveType.DRAW_STOCK)
        val expected=StateTransition().apply(before,move)
        val now=before.copy(stock=StockState(),waste=WasteState(listOf(c(13,Suit.CLUBS))))
        val after=StockTracker().afterMove(before,move,expected,now)!!
        assertEquals(listOf(null,null,c(13,Suit.HEARTS),c(13,Suit.CLUBS)),after.waste.cards)
        assertFalse(after.stock.knownCycle.complete)
        assertTrue(after.stock.countKnown)
    }
}

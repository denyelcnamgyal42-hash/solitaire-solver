package com.solitairevision

import com.solitairevision.domain.*
import com.solitairevision.solver.*
import com.solitairevision.tracker.SessionTracker
import org.junit.Assert.*
import org.junit.Test

class InformationStrategyTest {
    @Test fun learnsOnceThenReturnsToTheDeferredWasteCard() {
        var physical=board(TableauColumn(cards=listOf(c(8)))).copy(
            stock=StockState(listOf(c(10),c(9,Suit.CLUBS))),waste=WasteState(listOf(c(7,Suit.HEARTS))))
        fun observed()=physical.copy(stock=StockState(List(physical.stock.remaining.size) { null }),
            waste=WasteState(listOfNotNull(physical.waste.top)))
        val tracker=SessionTracker()
        tracker.observe(ObservedGameState(observed(),0))
        val expected=listOf(MoveType.DRAW_STOCK,MoveType.DRAW_STOCK,MoveType.RECYCLE_STOCK,
            MoveType.DRAW_STOCK,MoveType.WASTE_TO_TABLEAU)
        expected.forEachIndexed { i,type ->
            val advice=MoveAdvisor(informationFirst=true).advise(tracker.session.state!!,avoid=tracker.visited)
            assertEquals(type,advice.move.type)
            tracker.recommend(advice)
            physical=StateTransition().apply(physical,advice.move)
            val session=tracker.observe(ObservedGameState(observed(),i+1L))
            assertFalse(session.message,session.rescanRequired)
            assertTrue(session.moveConfirmed)
        }
        assertEquals(listOf(c(8),c(7,Suit.HEARTS)),physical.tableau[0].cards)
        assertTrue(tracker.session.state!!.stock.knownCycle.complete)
    }
    private fun speculative()=board(TableauColumn(cards=listOf(c(8))))
        .copy(waste=WasteState(listOf(c(7,Suit.HEARTS))),stock=StockState(listOf(null)))
    @Test fun learnsUnknownStockBeforeUnprovenWastePlacement() {
        val state=speculative()
        assertEquals(MoveType.WASTE_TO_TABLEAU,MoveAdvisor(informationFirst=false).advise(state).move.type)
        val advice=MoveAdvisor(informationFirst=true).advise(state)
        assertEquals(MoveType.DRAW_STOCK,advice.move.type)
        assertTrue(advice.planSummary.contains("learn stock"))
        assertEquals(listOf(advice.move),advice.plannedMoves)
    }
    @Test fun stillMakesDemonstratedRevealAndFoundationProgressFirst() {
        val reveal=speculative().copy(tableau=board(TableauColumn(2,listOf(c(6))),TableauColumn(cards=listOf(c(8)))).tableau)
        val advice=MoveAdvisor(informationFirst=true).advise(reveal)
        assertEquals(MoveType.WASTE_TO_TABLEAU,advice.move.type)
        assertTrue(advice.planSummary.contains("uncover column 1"))
        val ace=speculative().copy(waste=WasteState(listOf(c(1))))
        assertEquals(MoveType.WASTE_TO_FOUNDATION,MoveAdvisor(informationFirst=true).advise(ace).move.type)
    }
    @Test fun cannotApplyFreeExplorationToDrawThreeOrFiniteRedeals() {
        for(rules in listOf(GameRules(drawCount=3),GameRules(maxRedeals=0),GameRules(maxRedeals=1))) {
            val state=speculative()
            assertEquals(MoveAdvisor(rules,informationFirst=false).advise(state),MoveAdvisor(rules,informationFirst=true).advise(state))
        }
    }
    @Test fun historyAndKnownStockDoNotCreateExtraExploration() {
        val state=speculative()
        val drawn=StateTransition().apply(state,Move(MoveType.DRAW_STOCK))
        assertEquals(MoveType.WASTE_TO_TABLEAU,MoveAdvisor(informationFirst=true).advise(state,avoid=setOf(StateHasher.key(drawn))).move.type)
        val known=state.copy(stock=StockState(listOf(c(10))))
        assertEquals(MoveAdvisor(informationFirst=false).advise(known),MoveAdvisor(informationFirst=true).advise(known))
    }
}

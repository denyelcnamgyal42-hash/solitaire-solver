package com.solitairevision

import com.solitairevision.domain.*
import com.solitairevision.solver.*
import com.solitairevision.tracker.*
import org.junit.Assert.*
import org.junit.Test

class SessionTest {
    @Test fun confirmsManualMove() {
        val tracker=SessionTracker()
        val before=board(TableauColumn(1,listOf(c(7))),TableauColumn(cards=listOf(c(8,Suit.HEARTS))))
        tracker.observe(ObservedGameState(before,1))
        val advice=MoveAdvisor().advise(before); tracker.recommend(advice)
        val after=StateTransition().apply(before,advice.move)
        val result=tracker.observe(ObservedGameState(after,2))
        assertTrue(result.moveConfirmed); assertFalse(result.rescanRequired)
        assertEquals(after,result.state)
    }
    @Test fun unexpectedStateRequiresSecondParse() {
        val tracker=SessionTracker()
        tracker.observe(ObservedGameState(board(TableauColumn(cards=listOf(c(8)))),1))
        val unrelated=board(TableauColumn(cards=listOf(c(10))))
        assertTrue(tracker.observe(ObservedGameState(unrelated,2)).rescanRequired)
        assertEquals(c(8),tracker.session.state!!.tableau[0].top)
        assertFalse(tracker.observe(ObservedGameState(unrelated,3)).rescanRequired)
        assertEquals(unrelated,tracker.session.state)
    }
    @Test fun autoFlipNeverInvented() {
        val before=board(TableauColumn(2,listOf(c(7))),TableauColumn(cards=listOf(c(8,Suit.HEARTS))))
        val move=Move(MoveType.TABLEAU_TO_TABLEAU,0,1,0)
        val after=StateTransition().apply(before,move).let { it.copy(tableau=it.tableau.toMutableList().also { cols->cols[0]=TableauColumn(1,listOf(c(12))) }) }
        val tracker=SessionTracker(); tracker.observe(ObservedGameState(before,1))
        assertEquals(after,tracker.observe(ObservedGameState(after,2)).state)
    }
    @Test fun unknownDrawRevealsOnlyObservedTop() {
        val tracker=SessionTracker(GameRules(3))
        val before=GameState(stock=StockState(listOf(null,null,null,null)))
        tracker.observe(ObservedGameState(before,1))
        val now=before.copy(stock=StockState(listOf(null)),waste=WasteState(listOf(c(8))))
        val result=tracker.observe(ObservedGameState(now,2))
        assertEquals(listOf(null,null,c(8)),result.state!!.waste.cards)
    }
}

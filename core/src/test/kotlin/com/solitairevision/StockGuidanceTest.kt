package com.solitairevision

import com.solitairevision.domain.*
import com.solitairevision.solver.*
import com.solitairevision.tracker.*
import com.solitairevision.debug.*
import org.junit.Assert.*
import org.junit.Test

class StockGuidanceTest {
    @Test fun reviewedFinalBoardRemainsProvenDeadWithExpandedSearch() {
        val record=ReplayCodec.decode(javaClass.getResource("/review/game-2026-09-22-final.json")!!.readText())
        val result=MoveAdvisor(record.rules).advise(record.state)
        assertEquals(MoveType.DEAD_END,result.move.type)
        assertEquals(664,result.exhaustedStates)
    }
    private val draws=List(3) { Move(MoveType.DRAW_STOCK) }
    private val play=Move(MoveType.WASTE_TO_TABLEAU,destination=0)
    private val state=board(TableauColumn(cards=listOf(c(8,Suit.HEARTS))))
        .copy(stock=StockState(listOf(c(10),c(9),c(7),c(5))))
    private val advice=RecommendedMove(draws.first(),1f,0f,ReasonCode.STOCK_ADVANCE_REQUIRED,
        plannedMoves=draws+play,planSummary="Plan: improve access to cards (4 moves)")
    private fun observed(s: GameState)=s.copy(stock=StockState(if(s.stock.remaining.isEmpty()) emptyList() else listOf(null),countKnown=false),
        waste=WasteState(listOfNotNull(s.waste.top)))
    private fun tracker()=SessionTracker().also { it.observe(ObservedGameState(state,0)); it.recommend(advice) }

    @Test fun targetNamesLastDrawBeforePlay() {
        val run=advice.knownStockRun(state)!!
        assertEquals(c(7),run.target); assertEquals(3,run.taps)
        assertEquals("Draw until ${c(7)} (3 taps)",advice.instruction(state))
        assertEquals(listOf(c(10),c(9),c(7)),run.states.last().waste.cards)
    }
    @Test fun neverBatchesAcrossUnknownCardsRecycleOrDrawThree() {
        assertNull(advice.knownStockRun(state.copy(stock=StockState(listOf(c(10),null,c(7))))))
        assertNull(advice.knownStockRun(state,GameRules(drawCount=3)))
        assertNull(advice.knownStockRun(state.copy(stock=state.stock.copy(countKnown=false))))
        assertNull(advice.copy(plannedMoves=draws+Move(MoveType.RECYCLE_STOCK)+play).knownStockRun(state))
        assertNull(advice.copy(plannedMoves=draws).knownStockRun(state))
        assertNull(advice.copy(plannedMoves=draws+play.copy(destination=1)).knownStockRun(state))
    }
    @Test fun skippedFramesRetainExactOrderAndAllIntermediateHistory() {
        val tracker=tracker(); val run=advice.knownStockRun(state)!!
        val result=tracker.observe(ObservedGameState(observed(run.states.last()),1))
        assertFalse(result.rescanRequired); assertTrue(result.moveConfirmed); assertEquals(3,result.confirmedActions)
        assertEquals(run.states.last().waste.cards,result.state!!.waste.cards)
        assertEquals(listOf(c(5)),result.state!!.stock.remaining)
        assertEquals((listOf(state)+run.states.take(2)).map { StateHasher.key(it) }.toSet(),tracker.visited)
        assertNull(result.planContinuation)
    }
    @Test fun partialRunKeepsTargetAndDecrementsTapCount() {
        val tracker=tracker(); val run=advice.knownStockRun(state)!!
        val partial=tracker.observe(ObservedGameState(observed(run.states[0]),1))
        val continuation=partial.planContinuation!!
        assertEquals(c(7),continuation.knownStockRun(partial.state!!)!!.target)
        assertEquals(2,continuation.knownStockRun(partial.state!!)!!.taps)
        tracker.recommend(continuation)
        val arrived=tracker.observe(ObservedGameState(observed(run.states.last()),2))
        assertEquals(2,arrived.confirmedActions); assertFalse(arrived.rescanRequired)
        assertNull(arrived.planContinuation)
    }
    @Test fun overshootOrUnexpectedTableauRequiresRescan() {
        val run=advice.knownStockRun(state)!!
        val overshoot=StateTransition().apply(run.states.last(),draws.first())
        assertTrue(tracker().observe(ObservedGameState(observed(overshoot),1)).rescanRequired)
        val different=run.states.last().copy(tableau=board(TableauColumn(cards=listOf(c(12,Suit.HEARTS)))).tableau)
        assertTrue(tracker().observe(ObservedGameState(observed(different),1)).rescanRequired)
    }
    @Test fun unknownIntermediateDrawsAreNotInvented() {
        val unknown=state.copy(stock=StockState(listOf(null,null,null,null)))
        val tracker=SessionTracker().also { it.observe(ObservedGameState(unknown,0)); it.recommend(advice) }
        val result=tracker.observe(ObservedGameState(observed(advice.knownStockRun(state)!!.states.last()),1))
        // One observed top is possible; the tracker must not invent the skipped cards.
        assertEquals(listOf(c(7)),result.state!!.waste.cards)
        assertEquals(listOf(null,null,null),result.state!!.stock.remaining)
        assertEquals(1,result.confirmedActions)
    }
    @Test fun continuedPlanReplayChecksPriorAdviceAndState() {
        val tracker=tracker()
        val partial=tracker.observe(ObservedGameState(observed(advice.knownStockRun(state)!!.states[0]),1))
        val before=ReplayRecord(timestamp=0,state=state,rules=GameRules(),searchDepth=5,threshold=.92f,
            recommendation=advice,playerMoveConfirmed=false,advisorVersion=5)
        val after=before.copy(timestamp=1,state=partial.state!!,recommendation=partial.planContinuation!!,
            playerMoveConfirmed=true,confirmedActions=1,continuedPlan=true,avoidedStates=tracker.visited)
        ReplayCodec.validateContinuation(before,ReplayCodec.decode(ReplayCodec.encode(after)))
        assertThrows(IllegalArgumentException::class.java) { ReplayCodec.validateContinuation(before,after.copy(confirmedActions=2)) }
        assertThrows(IllegalArgumentException::class.java) { ReplayCodec.replay(after) }
    }
}

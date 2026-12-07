package com.solitairevision

import com.solitairevision.debug.*
import com.solitairevision.domain.*
import com.solitairevision.solver.*
import com.solitairevision.tracker.*
import org.junit.Assert.*
import org.junit.Test

class FoundationRescueTest {
    private fun fixture(seed: Int)=ReplayCodec.decode(javaClass.getResource("/review/rescue-$seed.json")!!.readText())
    @Test fun singleRiskyFoundationUnlocksARealPreviouslyStoppedPosition() {
        val r=fixture(6157)
        val old=MoveAdvisor(foundationRescue=false).advise(r.state,avoid=r.avoidedStates)
        assertEquals(MoveType.NO_SAFE_MOVE,old.move.type)
        val advice=MoveAdvisor().advise(r.state,avoid=r.avoidedStates)
        assertTrue(advice.requiresFoundationRisk)
        assertEquals(36,advice.conservativeStatesExhausted)
        assertEquals(Move(MoveType.TABLEAU_TO_FOUNDATION,source=2),advice.move)
        assertEquals(1,advice.plannedMoves.size)
        assertFalse(FoundationSafety.isSafe(r.state.tableau[2].top!!,r.state))
        val end=StateTransition().apply(r.state,advice.move)
        assertTrue(end.tableau[2].faceDownCount>0 && end.tableau[2].cards.isEmpty())
    }
    @Test fun noRiskOnIncompleteProofUnknownStockOrAvailableConservativeReveal() {
        val r=fixture(6157)
        assertTrue(FoundationRescue().search(r.state,maxSafeTransitions=1).line.isEmpty())
        assertTrue(FoundationRescue().search(r.state,maxSafeStates=1).line.isEmpty())
        assertTrue(FoundationRescue().search(r.state,maxRiskTransitions=0).line.isEmpty())
        val unknown=r.state.copy(stock=r.state.stock.copy(remaining=r.state.stock.remaining.map { null }))
        assertTrue(FoundationRescue().search(unknown).line.isEmpty())
        val initial=kotlinx.serialization.json.Json.decodeFromString<GameState>(javaClass.getResource("/review/position-59.json")!!.readText())
        assertTrue(FoundationRescue().search(initial).line.isEmpty())
    }
    @Test fun riskPlanRemainsLegalAndContinuesThroughConfirmedMoves() {
        val r=fixture(6101)
        var advice=MoveAdvisor().advise(r.state,avoid=r.avoidedStates)
        assertTrue(advice.requiresFoundationRisk)
        assertTrue(advice.plannedMoves.size>1)
        val tracker=SessionTracker(); tracker.observe(ObservedGameState(r.state,0)); tracker.recommend(advice)
        var state=r.state
        var previous=r.copy(advisorVersion=6,recommendation=advice)
        val line=advice.plannedMoves
        for((index,move) in line.withIndex()) {
            assertFalse(state.requiresObservation)
            assertTrue(RuleValidator().legal(state,move))
            state=StateTransition().apply(state,move)
            assertTrue(StateHasher.key(state) !in r.avoidedStates)
            val observed=tracker.observe(ObservedGameState(state,index+1L))
            assertFalse(observed.rescanRequired); assertTrue(observed.moveConfirmed)
            if(index<line.lastIndex) {
                advice=observed.planContinuation!!
                val record=previous.copy(timestamp=index+1L,state=observed.state!!,recommendation=advice,
                    playerMoveConfirmed=true,confirmedActions=1,continuedPlan=true,avoidedStates=tracker.visited)
                ReplayCodec.validateContinuation(previous,record)
                tracker.recommend(advice); previous=record
            } else assertNull(observed.planContinuation)
        }
        assertTrue(state.tableau.any { it.faceDownCount>0 && it.cards.isEmpty() })
    }
    @Test fun riskySearchHonorsHistoryAndNeverInventsAFoundationReturn() {
        val r=fixture(6157)
        val result=FoundationRescue().search(r.state)
        assertEquals(1,result.riskyPlacements)
        assertEquals(result,FoundationRescue().search(r.state))
        val visited=StateHasher.key(StateTransition().apply(r.state,result.line.first()))
        val blocked=FoundationRescue().search(r.state,avoid=setOf(visited),maxRiskTransitions=200)
        var state=r.state
        for(move in blocked.line) {
            val before=state
            state=StateTransition().apply(state,move)
            assertNotEquals(visited,StateHasher.key(state))
            assertTrue(Suit.entries.all { state.foundation(it)>=before.foundation(it) })
        }
    }
}

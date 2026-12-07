package com.solitairevision.vision

import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.solitairevision.domain.*
import com.solitairevision.solver.*
import com.solitairevision.tracker.SessionTracker
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StrategyDeviceTest {
    @Test fun necessaryFoundationRescueHasBoundedPhoneLatency() {
        val context=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().context
        for(seed in listOf(6101,6157)) {
            val record=context.assets.open("review/rescue-$seed.json").bufferedReader().use { com.solitairevision.debug.ReplayCodec.decode(it.readText()) }
            val start=SystemClock.elapsedRealtime()
            val advice=MoveAdvisor().advise(record.state,avoid=record.avoidedStates)
            val elapsed=SystemClock.elapsedRealtime()-start
            assertTrue(advice.requiresFoundationRisk)
            assertTrue(elapsed<5000)
            var end=record.state
            for(move in advice.plannedMoves) end=StateTransition().apply(end,move)
            assertTrue(end.tableau.any { it.faceDownCount>0 && it.cards.isEmpty() })
            println("Foundation rescue $seed: ${advice.searchTransitions} transitions in $elapsed ms")
        }
    }
    @Test fun namedStockRunAcceptsSkippedFramesOnAndroid() {
        fun c(rank: Int,suit: Suit=Suit.SPADES)=Card(Rank.entries[rank-1],suit)
        val state=GameState(tableau=List(7) { if(it==0) TableauColumn(cards=listOf(c(8,Suit.HEARTS))) else TableauColumn() },
            stock=StockState(listOf(c(10),c(9),c(7))))
        val draws=List(3) { Move(MoveType.DRAW_STOCK) }
        val advice=RecommendedMove(draws.first(),1f,0f,ReasonCode.STOCK_ADVANCE_REQUIRED,
            plannedMoves=draws+Move(MoveType.WASTE_TO_TABLEAU,destination=0))
        assertEquals("Draw until ${c(7)} (3 taps)",advice.instruction(state))
        val tracker=SessionTracker()
        tracker.observe(ObservedGameState(state,0)); tracker.recommend(advice)
        val end=advice.knownStockRun(state)!!.states.last().copy(waste=WasteState(listOf(c(7))))
        val result=tracker.observe(ObservedGameState(end,1))
        assertTrue(result.moveConfirmed); assertEquals(3,result.confirmedActions)
        assertEquals(listOf(c(10),c(9),c(7)),result.state!!.waste.cards)
        assertFalse(result.rescanRequired)
    }
    @Test fun defersSpeculativePlacementWhileLearningStockOnAndroid() {
        fun c(rank: Int,suit: Suit=Suit.SPADES)=Card(Rank.entries[rank-1],suit)
        val state=GameState(tableau=List(7) { if(it==0) TableauColumn(cards=listOf(c(8))) else TableauColumn() },
            stock=StockState(listOf(null)),waste=WasteState(listOf(c(7,Suit.HEARTS))))
        val advice=MoveAdvisor(informationFirst=true).advise(state)
        assertEquals(MoveType.DRAW_STOCK,advice.move.type)
        assertTrue(advice.planSummary.contains("learn stock"))
        assertEquals(1,advice.plannedMoves.size)
    }
    @Test fun plansBeyondNineStockDrawsOnAndroid() {
        fun c(rank: Int,suit: Suit=Suit.SPADES)=Card(Rank.entries[rank-1],suit)
        val state=GameState(tableau=listOf(TableauColumn(),TableauColumn(5,listOf(c(12,Suit.HEARTS))),
            TableauColumn(1,listOf(c(8))),TableauColumn(1,listOf(c(8,Suit.CLUBS))),
            TableauColumn(1,listOf(c(8,Suit.DIAMONDS))),TableauColumn(1,listOf(c(8,Suit.HEARTS))),
            TableauColumn(1,listOf(c(10)))),
            stock=StockState((3..4).flatMap { r -> Suit.entries.map { c(r,it) } }+c(13,Suit.CLUBS)),
            waste=WasteState(listOf(c(13,Suit.HEARTS))))
        val start=SystemClock.elapsedRealtime()
        val advice=MoveAdvisor().advise(state)
        val elapsed=SystemClock.elapsedRealtime()-start
        assertEquals(MoveType.DRAW_STOCK,advice.move.type)
        assertEquals(9,advice.plannedMoves.count { it.type==MoveType.DRAW_STOCK })
        assertTrue(advice.planSummary.contains("uncover column 2"))
        assertTrue(advice.searchTransitions<=20800)
        var next=state
        for(move in advice.plannedMoves) next=StateTransition().apply(next,move)
        assertTrue(next.tableau[1].cards.isEmpty())
        println("Strategy: ${advice.plannedMoves.size}-move plan, ${advice.searchTransitions} simulations in $elapsed ms")
    }
}

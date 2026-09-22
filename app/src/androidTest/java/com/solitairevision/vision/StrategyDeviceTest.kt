package com.solitairevision.vision

import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.solitairevision.domain.*
import com.solitairevision.solver.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StrategyDeviceTest {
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
        assertTrue(advice.searchTransitions<=8000)
        var next=state
        for(move in advice.plannedMoves) next=StateTransition().apply(next,move)
        assertTrue(next.tableau[1].cards.isEmpty())
        println("Strategy: ${advice.plannedMoves.size}-move plan, ${advice.searchTransitions} simulations in $elapsed ms")
    }
}

package com.solitairevision

import com.solitairevision.domain.*
import com.solitairevision.solver.*
import org.junit.Assert.*
import org.junit.Test

fun c(rank: Int, suit: Suit = Suit.SPADES) = Card(Rank.entries[rank - 1], suit)
fun board(vararg columns: TableauColumn) = GameState(tableau = columns.toList() + List(7 - columns.size) { TableauColumn() })

class RulesTest {
    private val validator = RuleValidator()
    @Test fun allRankAndColorPairs() {
        for (parent in Rank.entries) for (child in Rank.entries) for (a in Suit.entries) for (b in Suit.entries)
            assertEquals(parent.value == child.value + 1 && a.color != b.color, validator.stacks(Card(child,b),Card(parent,a)))
    }
    @Test fun emptyColumnsAndHiddenCards() {
        for (rank in 1..13) assertEquals(rank == 13, validator.accepts(c(rank), TableauColumn()))
        assertFalse(validator.accepts(c(13), TableauColumn(1)))
    }
    @Test fun foundationProgressionAllSuitsAndRanks() {
        for (suit in Suit.entries) for (rank in 0..13) for (candidate in 1..13) {
            val state = GameState(foundations = Suit.entries.map { Foundation(it, if (it == suit) rank else 0) })
            assertEquals(candidate == rank + 1, validator.toFoundation(c(candidate,suit),state))
        }
    }
    @Test fun movesStackAndExposesHidden() {
        val state = board(TableauColumn(cards=listOf(c(7))), TableauColumn(1,listOf(c(6,Suit.HEARTS), c(5), c(4,Suit.HEARTS),c(3))))
        val move = Move(MoveType.TABLEAU_TO_TABLEAU,1,0,0)
        assertTrue(validator.legal(state,move))
        val next = StateTransition().apply(state,move)
        assertEquals(5,next.tableau[0].cards.size)
        assertTrue(validator.legal(next,Move(MoveType.FLIP_TABLEAU,source=1)))
        assertTrue(StateTransition().apply(next,Move(MoveType.FLIP_TABLEAU,source=1)).requiresObservation)
        assertEquals(4,state.tableau[1].cards.size)
    }
    @Test fun foundationsNeverReturn() {
        val state = board(TableauColumn(cards=listOf(c(1))))
        val next = StateTransition().apply(state,Move(MoveType.TABLEAU_TO_FOUNDATION,source=0))
        assertEquals(1,next.foundation(Suit.SPADES))
        assertTrue(MoveGenerator().generate(next).isEmpty())
        assertFalse(MoveType.entries.any { it.name.startsWith("FOUNDATION_TO") })
    }
    @Test fun invalidBoardsRejected() {
        assertTrue(validator.errors(board(TableauColumn(cards=listOf(c(8),c(7))))).isNotEmpty())
        assertTrue(validator.errors(board(TableauColumn(cards=listOf(c(8))),TableauColumn(cards=listOf(c(8))))).isNotEmpty())
    }
    @Test fun drawThreeAndRedealPreserveOrder() {
        val cards = listOf(c(3),c(7),c(9),c(11))
        val rules = RuleValidator(GameRules(3,1))
        val transition = StateTransition(rules)
        var state = GameState(stock=StockState(remaining=cards))
        state = transition.apply(state,Move(MoveType.DRAW_STOCK))
        assertEquals(c(9),state.waste.top)
        state = transition.apply(state,Move(MoveType.DRAW_STOCK))
        state = transition.apply(state,Move(MoveType.RECYCLE_STOCK))
        assertEquals(cards,state.stock.remaining)
        state = transition.apply(transition.apply(state,Move(MoveType.DRAW_STOCK)),Move(MoveType.DRAW_STOCK))
        assertFalse(rules.legal(state,Move(MoveType.RECYCLE_STOCK)))
    }
}

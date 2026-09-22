package com.solitairevision

import com.solitairevision.domain.*
import com.solitairevision.solver.*
import org.junit.Assert.*
import org.junit.Test

class StrategyTest {
    private fun kingChoice() = board(TableauColumn(),TableauColumn(5,listOf(c(12,Suit.HEARTS))),
        TableauColumn(1,listOf(c(8))),TableauColumn(1,listOf(c(8,Suit.CLUBS))),
        TableauColumn(1,listOf(c(8,Suit.DIAMONDS))),TableauColumn(1,listOf(c(8,Suit.HEARTS))),
        TableauColumn(1,listOf(c(10))))
        .copy(stock=StockState((3..4).flatMap { r -> Suit.entries.map { c(r,it) } }+c(13,Suit.CLUBS)),
            waste=WasteState(listOf(c(13,Suit.HEARTS))))

    private fun runLine(state: GameState, result: StrategicResult, rules: GameRules = GameRules()): GameState {
        var next=state
        val validator=RuleValidator(rules)
        for(move in result.line) {
            assertFalse("Plan crosses an observation boundary",next.requiresObservation)
            assertTrue("Illegal planned action $move",validator.legal(next,move))
            if(move.type==MoveType.TABLEAU_TO_FOUNDATION) assertTrue(FoundationSafety.isSafe(next.tableau[move.source].top!!,next))
            if(move.type==MoveType.WASTE_TO_FOUNDATION) assertTrue(FoundationSafety.isSafe(next.waste.top!!,next))
            next=StateTransition(validator).apply(next,move)
        }
        assertEquals(next.won || (result.line.isNotEmpty() && (next.requiresObservation ||
            next.tableau.any { it.faceDownCount>0 && it.cards.isEmpty() })),result.reachesObservationOrWin)
        return next
    }

    @Test fun skipsWrongKingToReachUsefulKingBeyondOldHorizon() {
        val state=kingChoice()
        assertEquals(MoveType.WASTE_TO_TABLEAU,SearchEngine().search(state).move!!.type)
        val result=StrategicSearchEngine().search(state)
        assertEquals(MoveType.DRAW_STOCK,result.line.first().type)
        assertEquals(9,result.line.count { it.type==MoveType.DRAW_STOCK })
        val end=runLine(state,result)
        assertTrue(end.tableau[1].cards.isEmpty())
        assertTrue(result.explanation.contains("uncover column 2"))
    }

    @Test fun recyclesToUsefulKingWithoutWastingPlacementDepth() {
        val state=kingChoice().let { it.copy(stock=StockState(),waste=WasteState(it.stock.remaining+it.waste.cards)) }
        val result=StrategicSearchEngine().search(state,depth=1)
        assertEquals(MoveType.RECYCLE_STOCK,result.line.first().type)
        assertTrue(runLine(state,result).tableau[1].cards.isEmpty())
        val rules=GameRules(maxRedeals=0)
        val restricted=StrategicSearchEngine(rules).search(state)
        assertFalse(restricted.line.any { it.type==MoveType.RECYCLE_STOCK })
        runLine(state,restricted,rules)
    }

    @Test fun unknownStockStopsPlanBeforeFutureKnownCards() {
        val state=kingChoice().let { it.copy(stock=it.stock.copy(remaining=listOf(null)+it.stock.remaining)) }
        val result=StrategicSearchEngine().search(state)
        val end=runLine(state,result)
        assertFalse(result.explanation.contains("uncover column 2"))
        assertFalse(end.tableau[1].cards.isEmpty())
        if(result.line.any { it.type==MoveType.DRAW_STOCK }) assertTrue(end.requiresObservation)
    }

    @Test fun drawThreeMacroUsesOnlyReachableWasteTops() {
        val state=kingChoice()
        val rules=GameRules(drawCount=3,maxRedeals=0)
        val result=StrategicSearchEngine(rules).search(state)
        assertEquals(3,result.line.count { it.type==MoveType.DRAW_STOCK })
        assertTrue(runLine(state,result,rules).tableau[1].cards.isEmpty())
        val unreachable=state.copy(stock=state.stock.copy(remaining=listOf(c(13,Suit.CLUBS))+state.stock.remaining.dropLast(1)))
        val other=StrategicSearchEngine(rules).search(unreachable)
        assertFalse(runLine(unreachable,other,rules).tableau[1].cards.isEmpty())
    }

    @Test fun choosesDeeperHiddenColumnWhenRevealCostsAreEqual() {
        val state=board(TableauColumn(cards=listOf(c(8,Suit.HEARTS))),TableauColumn(1,listOf(c(7))),
            TableauColumn(5,listOf(c(7,Suit.CLUBS))))
        assertEquals(1,SearchEngine().search(state).move!!.source)
        assertEquals(2,StrategicSearchEngine().search(state).line.first().source)
    }

    @Test fun planCanFinishAllFoundations() {
        val state=GameState(tableau=List(7) { if(it<4) TableauColumn(cards=listOf(c(13,Suit.entries[it]))) else TableauColumn() },
            foundations=Suit.entries.map { Foundation(it,12) })
        val result=StrategicSearchEngine().search(state)
        assertTrue(runLine(state,result).won)
        assertTrue(result.explanation.contains("finish"))
    }

    @Test fun allWorkIncludingStockTurnsIsBoundedAndDeterministic() {
        val state=kingChoice()
        for(budget in listOf(0,1,10,100,8000)) {
            val result=StrategicSearchEngine().search(state,12,maxNodes=budget)
            assertTrue(result.transitions<=budget)
            assertEquals(result,StrategicSearchEngine().search(state,12,maxNodes=budget))
            runLine(state,result)
        }
    }

    @Test fun sessionHistoryAppliesToIntermediateMacroPositions() {
        val state=kingChoice()
        val drawn=StateTransition().apply(state,Move(MoveType.DRAW_STOCK))
        val result=StrategicSearchEngine().search(state,avoid=setOf(StateHasher.key(drawn)))
        assertNotEquals(MoveType.DRAW_STOCK,result.line.firstOrNull()?.type)
        var next=state
        for(move in result.line) {
            next=StateTransition().apply(next,move)
            assertNotEquals(StateHasher.key(drawn),StateHasher.key(next))
        }
    }
}

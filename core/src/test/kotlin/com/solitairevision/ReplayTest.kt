package com.solitairevision

import com.solitairevision.debug.*
import com.solitairevision.domain.*
import com.solitairevision.solver.*
import org.junit.Assert.*
import org.junit.Test

class ReplayTest {
    @Test fun diagnosticCountDriftDoesNotHideDifferentPlansOrMoves() {
        val a=RecommendedMove(Move(MoveType.DRAW_STOCK),1f,0f,ReasonCode.STOCK_ADVANCE_REQUIRED,
            plannedMoves=listOf(Move(MoveType.DRAW_STOCK)),searchTransitions=42)
        assertTrue(ReplayCodec.sameDecision(a,a.copy(searchTransitions=43)))
        assertFalse(ReplayCodec.sameDecision(a,a.copy(plannedMoves=emptyList())))
        assertFalse(ReplayCodec.sameDecision(a,a.copy(move=Move(MoveType.DEAD_END))))
        assertFalse(ReplayCodec.sameDecision(a,a.copy(searchLimited=true)))
    }
    @Test fun unchangedBoardReuseUpdatesConfidenceAndRejectsChangedState() {
        val state=board(TableauColumn(2,listOf(c(7))),TableauColumn(cards=listOf(c(8,Suit.HEARTS))))
        val before=ReplayRecord(timestamp=1,state=state,rules=GameRules(),searchDepth=5,threshold=.92f,
            recommendation=MoveAdvisor().advise(state),playerMoveConfirmed=false,advisorVersion=6)
        val after=before.copy(timestamp=2,state=state.copy(confidence=.95f),
            recommendation=before.recommendation.copy(visionConfidence=.95f),reusedRecommendation=true)
        ReplayCodec.validateReuse(before,after)
        assertThrows(IllegalArgumentException::class.java) {
            ReplayCodec.validateReuse(before,after.copy(state=state.copy(stock=StockState(listOf(null)))))
        }
        val swapped=state.copy(tableau=state.tableau.toMutableList().also { it[0]=state.tableau[1]; it[1]=state.tableau[0] })
        assertEquals(StateHasher.key(state),StateHasher.key(swapped))
        assertThrows(IllegalArgumentException::class.java) { ReplayCodec.validateReuse(before,after.copy(state=swapped)) }
        val legacyName=ReplayCodec.encode(before).replace("\"continuedPlan\"","\"continuedStockPlan\"")
        assertEquals(before,ReplayCodec.decode(legacyName))
    }
    @Test fun versionsThreeAndFourPreserveTheirDifferentStockChoices() {
        val state=board(TableauColumn(cards=listOf(c(8)))).copy(waste=WasteState(listOf(c(7,Suit.HEARTS))),
            stock=StockState(listOf(null)))
        for(version in 3..4) {
            val recommendation=MoveAdvisor(informationFirst=version==4,foundationRescue=false).advise(state)
            assertEquals(if(version==3) MoveType.WASTE_TO_TABLEAU else MoveType.DRAW_STOCK,recommendation.move.type)
            val record=ReplayRecord(timestamp=0,state=state,rules=GameRules(),searchDepth=5,threshold=.92f,
                recommendation=recommendation,playerMoveConfirmed=false,advisorVersion=version)
            assertEquals(recommendation,ReplayCodec.replay(ReplayCodec.decode(ReplayCodec.encode(record))))
        }
    }
    @Test fun cardOnlyRoundTripReproducesAdvisor() {
        val state=board(TableauColumn(2,listOf(c(7))),TableauColumn(cards=listOf(c(8,Suit.HEARTS))))
        val record=ReplayRecord(timestamp=123,state=state,rules=GameRules(),searchDepth=5,threshold=.92f,
            recommendation=MoveAdvisor().advise(state),playerMoveConfirmed=true,advisorVersion=6)
        val json=ReplayCodec.encode(record)
        assertEquals(record,ReplayCodec.decode(json))
        assertEquals(record.recommendation,ReplayCodec.replay(ReplayCodec.decode(json)))
        assertFalse(json.contains("bitmap",ignoreCase=true))
    }
    @Test(expected=IllegalArgumentException::class) fun rejectsUnknownSchemaVersion() {
        val state=GameState()
        ReplayCodec.decode(ReplayCodec.encode(ReplayRecord(99,0,state,GameRules(),1,.92f,recommendation=MoveAdvisor().advise(state),playerMoveConfirmed=false)))
    }
}

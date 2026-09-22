package com.solitairevision

import com.solitairevision.debug.*
import com.solitairevision.domain.*
import com.solitairevision.solver.*
import org.junit.Assert.*
import org.junit.Test

class ReplayTest {
    @Test fun versionsThreeAndFourPreserveTheirDifferentStockChoices() {
        val state=board(TableauColumn(cards=listOf(c(8)))).copy(waste=WasteState(listOf(c(7,Suit.HEARTS))),
            stock=StockState(listOf(null)))
        for(version in 3..4) {
            val recommendation=MoveAdvisor(informationFirst=version==4).advise(state)
            assertEquals(if(version==3) MoveType.WASTE_TO_TABLEAU else MoveType.DRAW_STOCK,recommendation.move.type)
            val record=ReplayRecord(timestamp=0,state=state,rules=GameRules(),searchDepth=5,threshold=.92f,
                recommendation=recommendation,playerMoveConfirmed=false,advisorVersion=version)
            assertEquals(recommendation,ReplayCodec.replay(ReplayCodec.decode(ReplayCodec.encode(record))))
        }
    }
    @Test fun cardOnlyRoundTripReproducesAdvisor() {
        val state=board(TableauColumn(2,listOf(c(7))),TableauColumn(cards=listOf(c(8,Suit.HEARTS))))
        val record=ReplayRecord(timestamp=123,state=state,rules=GameRules(),searchDepth=5,threshold=.92f,
            recommendation=MoveAdvisor().advise(state),playerMoveConfirmed=true,advisorVersion=4)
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

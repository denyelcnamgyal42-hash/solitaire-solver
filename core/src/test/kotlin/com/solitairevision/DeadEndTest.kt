package com.solitairevision

import com.solitairevision.debug.*
import com.solitairevision.domain.*
import com.solitairevision.solver.*
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class DeadEndTest {
    private fun fixture(number: Int): GameState = javaClass.getResourceAsStream("/review/position-$number.json")!!.bufferedReader().use {
        Json.decodeFromString<GameState>(it.readText())
    }
    @Test fun recordedGameStopsBeforeExtraStockCycles() {
        val state=fixture(60)
        val proof=DeadEndChecker().check(state)
        assertEquals(DeadEndStatus.DEAD_END,proof.status)
        assertEquals(5088,proof.states) // Independently enumerated during the game review.
        val advice=MoveAdvisor().advise(state)
        assertEquals(MoveType.DEAD_END,advice.move.type)
        assertEquals(ReasonCode.EXHAUSTIVE_DEAD_END,advice.reasonCode)
        assertEquals(proof.states,advice.exhaustedStates)
        assertEquals(MoveType.DRAW_STOCK,MoveAdvisor(checkDeadEnds=false).advise(state).move.type)
    }
    @Test fun finalPositionExhaustsAllLegalFoundationAlternatives() {
        val state=fixture(86)
        val proof=DeadEndChecker().check(state)
        assertEquals(DeadEndStatus.DEAD_END,proof.status)
        assertEquals(96,proof.states)
        assertEquals(MoveType.DEAD_END,MoveAdvisor().advise(state,avoid=setOf(StateHasher.key(state))).move.type)
    }
    @Test fun drawThreeAndFiniteRedealsUseTheirActualRules() {
        val state=fixture(86)
        assertEquals(DeadEndStatus.DEAD_END,DeadEndChecker(GameRules(drawCount=3)).check(state).status)
        assertEquals(DeadEndStatus.DEAD_END,DeadEndChecker(GameRules(drawCount=3,maxRedeals=3)).check(state).status)
    }
    @Test fun optimizedMoveEnumerationMatchesExhaustiveLegality() {
        val random=kotlin.random.Random(42)
        val deck=Suit.entries.flatMap { s -> Rank.entries.map { Card(it,s) } }
        repeat(100) { n ->
            val cards=deck.shuffled(random)
            val state=GameState(tableau=List(7) { i -> TableauColumn(i%3,cards.drop(i*3).take(n%4)) },
                stock=StockState(if(n%2==0) cards.takeLast(4) else emptyList(),redeals=n%3),
                waste=WasteState(if(n%3==0) emptyList() else cards.takeLast(2)),requiresObservation=n%9==0)
            val validator=RuleValidator(GameRules(drawCount=n%3+1,maxRedeals=if(n%2==0)null else 1,kingsOnlyEmpty=n%2==0))
            val exhaustive=buildList {
                for(i in 0..6) {
                    add(Move(MoveType.FLIP_TABLEAU,source=i));add(Move(MoveType.TABLEAU_TO_FOUNDATION,source=i))
                    for(j in 0..6) for(k in state.tableau[i].cards.indices) add(Move(MoveType.TABLEAU_TO_TABLEAU,i,j,k))
                    add(Move(MoveType.WASTE_TO_TABLEAU,destination=i))
                }
                add(Move(MoveType.WASTE_TO_FOUNDATION));add(Move(MoveType.DRAW_STOCK));add(Move(MoveType.RECYCLE_STOCK))
            }.filter { validator.legal(state,it) }
            assertEquals(exhaustive,MoveGenerator(validator).generate(state))
        }
    }
    @Test fun earlierRevealIsNeverReportedAsDeadEnd() {
        assertEquals(DeadEndStatus.CONTINUATION_FOUND,DeadEndChecker().check(fixture(59)).status)
        assertNotEquals(MoveType.DEAD_END,MoveAdvisor().advise(fixture(59)).move.type)
    }
    @Test fun budgetsCannotBeMistakenForProof() {
        val state=fixture(60)
        assertEquals(DeadEndStatus.INCONCLUSIVE,DeadEndChecker().check(state,maxStates=0).status)
        assertEquals(DeadEndStatus.INCONCLUSIVE,DeadEndChecker().check(state,maxStates=1).status)
        assertEquals(DeadEndStatus.INCONCLUSIVE,DeadEndChecker().check(state,maxTransitions=1).status)
    }
    @Test fun incompleteKnowledgeAndInvalidStatesAreNotProved() {
        val state=fixture(60)
        val unknownStock=state.copy(stock=state.stock.copy(remaining=state.stock.remaining.toMutableList().also { it[0]=null }))
        val unknownWaste=state.copy(waste=WasteState(state.waste.cards.toMutableList().also { it[0]=null }))
        for(s in listOf(unknownStock,unknownWaste,state.copy(stock=state.stock.copy(countKnown=false)),
            state.copy(requiresObservation=true),GameState(),state.copy(confidence=Float.NaN)))
            assertEquals(DeadEndStatus.NOT_APPLICABLE,DeadEndChecker().check(s).status)
        assertEquals(DeadEndStatus.NOT_APPLICABLE,DeadEndChecker(GameRules(maxRedeals=3)).check(
            state.copy(stock=state.stock.copy(redealCountKnown=false))).status)
        assertEquals(MoveType.RESCAN_REQUIRED,MoveAdvisor().advise(state.copy(confidence=.79f)).move.type)
    }
    @Test fun unsafeButLegalFoundationCanExposeAHiddenCard() {
        val foundations=Suit.entries.map { Foundation(it,if(it==Suit.SPADES)2 else 1) }
        val visible=c(3,Suit.SPADES)
        val hidden=c(4,Suit.SPADES)
        val stock=Suit.entries.flatMap { s -> Rank.entries.map { Card(it,s) } }.filter {
            it.rank.value>foundations.first { f -> f.suit==it.suit }.rank && it!=visible && it!=hidden
        }
        val state=GameState(tableau=List(7) { if(it==0) TableauColumn(1,listOf(visible)) else TableauColumn() },
            foundations=foundations,stock=StockState(stock))
        assertFalse(FoundationSafety.isSafe(visible,state))
        assertEquals(DeadEndStatus.CONTINUATION_FOUND,DeadEndChecker().check(state).status)
    }
    @Test fun wonAndReachableWinAreNotDeadEnds() {
        val state=GameState(tableau=List(7) { if(it<4) TableauColumn(cards=listOf(c(13,Suit.entries[it]))) else TableauColumn() },
            foundations=Suit.entries.map { Foundation(it,12) })
        assertEquals(DeadEndStatus.CONTINUATION_FOUND,DeadEndChecker().check(state).status)
        val won=GameState(foundations=Suit.entries.map { Foundation(it,13) })
        assertEquals(DeadEndStatus.CONTINUATION_FOUND,DeadEndChecker().check(won).status)
        assertEquals("GAME COMPLETE",MoveAdvisor().advise(won).move.describe(won))
    }
    @Test fun replayRetainsLegacyBehaviorAndNewProofEvidence() {
        val state=fixture(86)
        for(version in 1..2) {
            val recommendation=MoveAdvisor(checkDeadEnds=version==2,strategic=false).advise(state)
            val record=ReplayRecord(timestamp=0,state=state,rules=GameRules(),searchDepth=5,threshold=.92f,
                recommendation=recommendation,playerMoveConfirmed=false,advisorVersion=version)
            val decoded=ReplayCodec.decode(ReplayCodec.encode(record))
            assertEquals(recommendation,ReplayCodec.replay(decoded))
        }
    }
}

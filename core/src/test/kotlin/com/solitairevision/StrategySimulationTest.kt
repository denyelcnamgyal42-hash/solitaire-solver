package com.solitairevision

import com.solitairevision.domain.*
import com.solitairevision.solver.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import kotlin.random.Random

/** Small paired regression run, not a statistically validated live-game win rate. */
class StrategySimulationTest {
    internal data class Outcome(val won: Boolean,val steps: Int,val foundations: Int,val hidden: Int,
                                val finalState: GameState? = null, val history: Set<String> = emptySet())
    internal fun play(seed: Int, strategic: Boolean, informationFirst: Boolean = false, enhancedStrategy: Boolean = false): Outcome {
        val deck=Suit.entries.flatMap { suit -> Rank.entries.map { Card(it,suit) } }.shuffled(Random(seed))
        var offset=0
        val hidden=List(7) { mutableListOf<Card>() }
        val tableau=List(7) { column ->
            hidden[column].addAll(deck.subList(offset,offset+column))
            val faceUp=deck[offset+column]
            offset+=column+1
            TableauColumn(column,listOf(faceUp))
        }
        var actualStock=deck.drop(offset)
        // The advisor receives unknown stock slots. Only the simulator holds hidden identities.
        var state=GameState(tableau=tableau,stock=StockState(List(actualStock.size) { null }))
        val history=mutableSetOf<String>()
        val advisor=MoveAdvisor(checkDeadEnds=false,strategic=strategic,informationFirst=informationFirst,foundationRescue=enhancedStrategy)
        val transition=StateTransition()
        var continuation: RecommendedMove?=null
        repeat(500) { step ->
            assertTrue(RuleValidator().errors(state).isEmpty())
            assertEquals(actualStock.size,state.stock.remaining.size)
            state.stock.remaining.forEachIndexed { i,known -> if(known!=null) assertEquals(actualStock[i],known) }
            if(state.won) return Outcome(true,step,52,0)
            val advice=continuation ?: advisor.advise(state,avoid=history)
            continuation=if(enhancedStrategy && (advice.requiresFoundationRisk || advice.knownStockRun(state)!=null)) advice.afterConfirmedMoves(1) else null
            val move=advice.move
            if(move.type==MoveType.NO_SAFE_MOVE) return Outcome(false,step,state.foundations.sumOf { it.rank },hidden.sumOf { it.size },state,history.toSet())
            assertTrue("Seed $seed, step $step, $move",RuleValidator().legal(state,move))
            history.add(StateHasher.key(state))
            val previous=state
            state=transition.apply(state,move)
            when(move.type) {
                MoveType.DRAW_STOCK -> {
                    val observed=actualStock.first()
                    actualStock=actualStock.drop(1)
                    state=state.copy(waste=WasteState(previous.waste.cards+observed),requiresObservation=false)
                }
                MoveType.RECYCLE_STOCK -> actualStock=previous.waste.cards.map { it!! }
                else -> Unit
            }
            // This game automatically flips a newly exposed tableau card; only now reveal its identity.
            state=state.copy(tableau=state.tableau.mapIndexed { i,column ->
                if(column.faceDownCount>0 && column.cards.isEmpty()) {
                    TableauColumn(column.faceDownCount-1,listOf(hidden[i].removeAt(hidden[i].lastIndex)))
                } else column
            },requiresObservation=false)
        }
        fail("Seed $seed failed to terminate within 500 actions (strategic=$strategic)")
        error("unreachable")
    }

    @Test fun pairedHiddenCardGamesPreserveLegalityAndTerminate() {
        val rows=mutableListOf("seed,legacyWon,newWon,legacySteps,newSteps,legacyFoundations,newFoundations,legacyHidden,newHidden")
        var legacyWins=0
        var newWins=0
        for(seed in 0 until 20) {
            val old=play(seed,false)
            val new=play(seed,true)
            if(old.won) legacyWins++
            if(new.won) newWins++
            rows+="$seed,${old.won},${new.won},${old.steps},${new.steps},${old.foundations},${new.foundations},${old.hidden},${new.hidden}"
        }
        File("build/reports/strategy-smoke.csv").also { it.parentFile.mkdirs(); it.writeText(rows.joinToString("\n")+"\n") }
        println("20 paired unseen-card deals: legacy $legacyWins wins, new $newWins wins. Synthetic smoke sample only; no recognition errors simulated.")
    }
}

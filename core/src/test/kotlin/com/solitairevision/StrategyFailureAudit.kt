package com.solitairevision

import com.solitairevision.debug.*
import com.solitairevision.domain.*
import com.solitairevision.solver.*
import java.io.File

fun main(args: Array<String>) {
    val directory=File(args[0]).also { it.mkdirs() }
    for(seed in args.drop(1).map { it.toInt() }) {
        val outcome=StrategySimulationTest().play(seed,true,true,false)
        val state=outcome.finalState ?: continue
        val advice=MoveAdvisor(checkDeadEnds=false,foundationRescue=false).advise(state,avoid=outcome.history)
        val withoutHistory=MoveAdvisor(checkDeadEnds=false,foundationRescue=false).advise(state)
        val proof=DeadEndChecker().check(state)
        val record=ReplayRecord(timestamp=0,state=state,rules=GameRules(),searchDepth=5,threshold=.92f,
            avoidedStates=outcome.history,recommendation=advice,playerMoveConfirmed=false,advisorVersion=4)
        File(directory,"seed-$seed.json").writeText(ReplayCodec.encode(record))
        println("Seed $seed: ${outcome.hidden} hidden, ${outcome.foundations} foundations; all-legal ${proof.status}; without history: ${withoutHistory.planSummary}")
    }
}

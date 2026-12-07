package com.solitairevision.debug

import com.solitairevision.domain.*
import com.solitairevision.solver.*
import java.io.File

/** Counterfactual recommendations using ONLY the information stored in each individual observation. */
fun main(args: Array<String>) {
    require(args.size==2) { "Usage: strategyAudit <observations.jsonl> <report.md>" }
    val rows=mutableListOf<String>()
    var changed=0
    var deadEnds=0
    var total=0
    var maxMillis=0L
    File(args[0]).useLines { lines -> lines.filter { it.isNotBlank() }.forEach { line ->
        val record=ReplayCodec.decode(line)
        val start=System.nanoTime()
        val advice=MoveAdvisor(record.rules).advise(record.state,record.searchDepth,record.threshold,record.avoidedStates)
        maxMillis=maxOf(maxMillis,(System.nanoTime()-start)/1000000)
        total++
        if(advice.move!=record.recommendation.move) changed++
        if(advice.move.type==MoveType.DEAD_END) deadEnds++
        var state=record.state
        val validator=RuleValidator(record.rules)
        for(move in advice.plannedMoves) {
            check(!state.requiresObservation) { "Unknown card crossed at record $total" }
            check(validator.legal(state,move)) { "Illegal plan at record $total" }
            state=StateTransition(validator).apply(state,move)
            check(StateHasher.key(state,record.rules) !in record.avoidedStates) { "History repeated at record $total" }
        }
        val updated=record.copy(advisorVersion=6,recommendation=advice,continuedPlan=false,reusedRecommendation=false)
        check(ReplayCodec.replay(ReplayCodec.decode(ReplayCodec.encode(updated)))==advice) { "Non-deterministic record $total" }
        rows += "| $total | ${record.recommendation.move.describe(record.state)} | ${advice.move.describe(record.state)} | ${advice.planSummary.ifEmpty { advice.reasonCode.name }} | ${advice.searchTransitions} |"
    } }
    val summary="$total observations checked; $changed changed recommendations; $deadEnds dead-end results; slowest first evaluation ${maxMillis}ms on this computer."
    File(args[1]).writeText("""
        # Strategy comparison

        $summary

        Each position uses only its recorded knowledge and history. All proposed sequences are legal, respect that history, stop at unknown cards, and reproduce through advisorVersion 6 replay. The old recommendation is the saved recommendation from that record. This is a fresh-decision comparison; retained plans are checked separately by the session replay.

        This is a decision audit, not a counterfactual full-game simulation or a win-rate measurement. Later recorded states came from the old policy. Different recommendations do not establish that the new policy would win this deal.

        | Record | Saved advice | New advice | Planned objective | Simulated moves |
        | --- | --- | --- | --- | --- |
    """.trimIndent()+"\n"+rows.joinToString("\n")+"\n")
    println(summary)
}

package com.solitairevision

import java.io.File
import java.util.concurrent.Callable
import java.util.concurrent.Executors

/** Paired evaluation with fixed seeds; the candidate is frozen before the held-out run. */
fun main(args: Array<String>) {
    val start=args[0].toInt()
    val count=args[1].toInt()
    require(start>=0 && count>0)
    val report=File(args[2]).also { it.parentFile.mkdirs() }
    val extended=args.getOrNull(4)=="extended"
    val baseline=if(extended) "v4" else "v3"
    report.writeText("seed,${baseline}Won,candidateWon,${baseline}Steps,candidateSteps,${baseline}Foundations,candidateFoundations,${baseline}Hidden,candidateHidden\n")
    var oldWins=0
    var newWins=0
    var gains=0
    var losses=0
    val workers=args.getOrNull(3)?.toInt() ?: 1
    require(workers in 1..4)
    val executor=Executors.newFixedThreadPool(workers)
    try {
        // Each seed has its own simulator and random generator; results are written in seed order.
        val futures=(start until start+count).map { seed -> executor.submit(Callable {
            val simulator=StrategySimulationTest()
            simulator.play(seed,true,extended) to simulator.play(seed,true,true,extended)
        }) }
        for((index,future) in futures.withIndex()) {
            val seed=start+index
            val (old,new)=future.get()
            if(old.won) oldWins++
            if(new.won) newWins++
            if(!old.won && new.won) gains++
            if(old.won && !new.won) losses++
            report.appendText("$seed,${old.won},${new.won},${old.steps},${new.steps},${old.foundations},${new.foundations},${old.hidden},${new.hidden}\n")
            if((seed-start+1)%10==0) println("${seed-start+1}/$count deals: $baseline=$oldWins candidate=$newWins gains=$gains losses=$losses")
        }
        println("Final paired result: $baseline=$oldWins/$count candidate=$newWins/$count; gains=$gains losses=$losses; perfect observations, no live win-rate claim.")
    } finally { executor.shutdownNow() }
}

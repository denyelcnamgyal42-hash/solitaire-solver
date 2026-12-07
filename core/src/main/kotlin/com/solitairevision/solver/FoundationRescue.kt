package com.solitairevision.solver

import com.solitairevision.domain.*
import java.util.PriorityQueue

data class FoundationRescueResult(val line: List<Move> = emptyList(), val conservativeStates: Int = 0,
                                  val transitions: Int = 0, val riskyPlacements: Int = 0)

/** An exception to conservative foundation safety, never a declaration of safety.
 * First exhaust the conservative graph, independent of history. Only then seek a
 * history-respecting route to a reveal/win, preferring fewer risky placements. */
class FoundationRescue(private val rules: GameRules = GameRules()) {
    private val validator=RuleValidator(rules)
    private val transition=StateTransition(validator)
    private fun frontier(s: GameState)=s.won || s.requiresObservation || s.tableau.any { it.faceDownCount>0 && it.cards.isEmpty() }
    private data class Cost(val risks: Int,val steps: Int): Comparable<Cost> {
        override fun compareTo(other: Cost)=compareValuesBy(this,other,Cost::risks,Cost::steps)
    }
    private data class Node(val state: GameState,val cost: Cost,val previous: Node?,val move: Move?,val order: Int)
    fun search(state: GameState,avoid: Set<String> = emptySet(),maxSafeStates: Int = 4000,
               maxSafeTransitions: Int = 30000,maxRiskStates: Int = 12000,maxRiskTransitions: Int = 150000): FoundationRescueResult {
        require(minOf(maxSafeStates,maxSafeTransitions,maxRiskStates,maxRiskTransitions)>=0)
        val count=state.tableau.sumOf { it.faceDownCount+it.cards.size }+state.foundations.sumOf { it.rank }+
            state.stock.remaining.size+state.waste.cards.size
        if(frontier(state) || count!=52 || validator.errors(state).isNotEmpty() || !state.stock.countKnown ||
            (state.stock.remaining+state.waste.cards).any { it==null } ||
            (rules.maxRedeals!=null && !state.stock.redealCountKnown) || maxSafeStates==0) return FoundationRescueResult()
        val safe=SearchEngine(rules)
        val seen=hashSetOf(StateHasher.structural(state,rules))
        val queue=ArrayDeque<GameState>().apply { add(state) }
        var work=0
        while(queue.isNotEmpty()) {
            val current=queue.removeFirst()
            for(move in safe.safeMoves(current)) {
                if(work>=maxSafeTransitions) return FoundationRescueResult(transitions=work)
                work++
                val next=transition.apply(current,move)
                if(frontier(next)) return FoundationRescueResult(transitions=work)
                val key=StateHasher.structural(next,rules)
                if(key in seen) continue
                if(seen.size>=maxSafeStates) return FoundationRescueResult(transitions=work)
                seen.add(key);queue.add(next)
            }
        }
        val safeStates=seen.size
        if(maxRiskStates==0) return FoundationRescueResult(conservativeStates=safeStates,transitions=work)
        val root=Node(state,Cost(0,0),null,null,0)
        val pending=PriorityQueue(compareBy<Node> { it.cost }.thenBy { it.order }).apply { add(root) }
        val costs=mutableMapOf(StateHasher.structural(state,rules) to root.cost)
        val generator=MoveGenerator(validator)
        var riskWork=0
        var order=1
        while(pending.isNotEmpty()) {
            val node=pending.remove()
            if(costs[StateHasher.structural(node.state,rules)]!=node.cost) continue
            if(frontier(node.state)) {
                val line=generateSequence(node) { it.previous }.mapNotNull { it.move }.toList().asReversed()
                return FoundationRescueResult(line,safeStates,work+riskWork,node.cost.risks)
            }
            for(move in generator.generate(node.state)) {
                if(riskWork>=maxRiskTransitions) return FoundationRescueResult(conservativeStates=safeStates,transitions=work+riskWork)
                riskWork++
                val next=transition.apply(node.state,move)
                if(avoid.isNotEmpty() && StateHasher.key(next,rules) in avoid) continue
                val card=when(move.type) {
                    MoveType.TABLEAU_TO_FOUNDATION -> node.state.tableau[move.source].top
                    MoveType.WASTE_TO_FOUNDATION -> node.state.waste.top
                    else -> null
                }
                val cost=Cost(node.cost.risks+if(card!=null && !FoundationSafety.isSafe(card,node.state)) 1 else 0,node.cost.steps+1)
                val key=StateHasher.structural(next,rules)
                if(costs[key]?.let { it<=cost }==true) continue
                if(key !in costs && costs.size>=maxRiskStates) return FoundationRescueResult(conservativeStates=safeStates,transitions=work+riskWork)
                costs[key]=cost
                pending.add(Node(next,cost,node,move,order++))
            }
        }
        return FoundationRescueResult(conservativeStates=safeStates,transitions=work+riskWork)
    }
}

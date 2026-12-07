package com.solitairevision.solver

import com.solitairevision.domain.*
import java.util.Collections
import java.util.IdentityHashMap

data class StrategicResult(
    val line: List<Move>, val score: Int, val transitions: Int, val limited: Boolean, val explanation: String,
    val reachesObservationOrWin: Boolean = false
)

/** Plans only through observed cards. Stock turns consume work, but not placement depth. */
class StrategicSearchEngine(private val rules: GameRules = GameRules(), private val informationFirst: Boolean = true) {
    private val validator = RuleValidator(rules)
    private val transition = StateTransition(validator)
    private val safe = SearchEngine(rules)
    private data class Node(val state: GameState, val line: List<Move>, val decisions: Int, val score: Int)
    private data class Cost(val decisions: Int, val steps: Int)
    private data class StockPhase(val stock: List<Card?>, val waste: List<Card?>, val observation: Boolean,
                                  val countKnown: Boolean, val redealCountKnown: Boolean) {
        companion object {
            fun of(state: GameState)=StockPhase(state.stock.remaining,state.waste.cards,state.requiresObservation,
                state.stock.countKnown,state.stock.redealCountKnown)
        }
    }

    fun search(state: GameState, depth: Int = 5, maxNodes: Int = 8000, beamWidth: Int = 64,
               avoid: Set<String> = emptySet()): StrategicResult {
        require(maxNodes >= 0 && beamWidth > 0)
        if(state.won) return StrategicResult(emptyList(),0,0,false,"All four foundations are complete.",true)
        val baseline = value(state)
        var work = 0
        var limited = maxNodes == 0
        var best: Node? = null
        var fallback: Node? = null
        var information: Node? = null
        val seen = mutableMapOf(StateHasher.structural(state,rules) to mutableListOf(Cost(0,0)))
        fun score(next: GameState, line: List<Move>): Int {
            val reveal = next.tableau.filter { it.faceDownCount > 0 && it.cards.isEmpty() }
            return value(next) - baseline - line.size * 2 + when {
                next.won -> 100000
                reveal.isNotEmpty() -> 10000 + reveal.maxOf { it.faceDownCount } * 30 - line.size * 60
                else -> 0
            }
        }
        fun terminal(s: GameState) = s.won || s.requiresObservation ||
            s.tableau.any { it.faceDownCount > 0 && it.cards.isEmpty() }
        fun advance(current: GameState, move: Move): GameState? {
            if (work >= maxNodes) { limited = true; return null }
            work++ // Count EVERY simulated transition, including duplicate states and stock turns.
            return transition.apply(current,move).takeUnless { avoid.isNotEmpty() && StateHasher.key(it,rules) in avoid }
        }
        fun consider(next: GameState, line: List<Move>, decisions: Int): Node? {
            val costs = seen.getOrPut(StateHasher.structural(next,rules)) { mutableListOf() }
            val cost = Cost(decisions,line.size)
            if (costs.any { it.decisions <= decisions && it.steps <= line.size }) return null
            costs.removeAll { decisions <= it.decisions && line.size <= it.steps }
            costs.add(cost)
            val node = Node(next,line,decisions,score(next,line))
            if (node.score > 0 && (best == null || node.score > best!!.score)) best = node
            return node
        }
        fun expand(node: Node): List<Node> {
            val children = mutableListOf<Node>()
            var current = node.state
            var prefix = node.line
            var turns = 0
            // Repeating a stock phase without playing cannot improve it, even with finite redeals.
            val phases = mutableSetOf(StockPhase.of(current))
            while (work < maxNodes) {
                val moves = safe.safeMoves(current)
                for (move in moves) {
                    if (move.type in stockMoves) continue
                    // Tableau moves commute with pure stock turns; waste plays do not.
                    if (turns > 0 && move.type !in wasteMoves) continue
                    val next = advance(current,move) ?: continue
                    val child = consider(next,prefix+move,node.decisions+1) ?: continue
                    if (!terminal(next)) children.add(child)
                }
                val turn = moves.firstOrNull { it.type in stockMoves } ?: break
                val next = advance(current,turn) ?: break
                val line = prefix+turn
                if (!phases.add(StockPhase.of(next))) break
                if (node.line.isEmpty() && fallback == null)
                    fallback = Node(next,line,0,score(next,line))
                if (next.requiresObservation) {
                    if(node.line.isEmpty() && informationFirst && rules.drawCount==1 && rules.maxRedeals==null)
                        information=Node(next,line,0,score(next,line))
                    consider(next,line,node.decisions+1)
                    break // Never search past an unseen card.
                }
                current = next
                prefix = line
                turns++
            }
            if (work >= maxNodes) limited = true
            return children
        }
        var frontier = listOf(Node(state,emptyList(),0,0))
        val levels = depth.coerceIn(1,12) * 2
        for (level in 1..levels) {
            val children = frontier.flatMap { if(work < maxNodes) expand(it) else emptyList() }
            if (children.isEmpty() || work >= maxNodes) break
            val sorted = children.sortedByDescending { it.score }
            // Keep alternatives to the first move alive instead of filling the beam with one branch.
            val diverse = sorted.groupBy { it.line.first() }.values.flatMap { it.take(2) }
                .sortedByDescending { it.score }.take(beamWidth)
            // consider() rejects duplicate state/cost pairs, so distinct children
            // cannot be equal Nodes. Identity membership avoids repeatedly comparing
            // their full boards and long stock-draw plans while retaining exact order.
            val retained=Collections.newSetFromMap(IdentityHashMap<Node,Boolean>()).apply { addAll(diverse) }
            frontier = (diverse + sorted.filterNot { it in retained }).take(beamWidth)
            if (children.size > frontier.size || level == levels) limited = true
        }
        val productive = best?.state?.let { next -> next.won ||
            next.tableau.any { it.faceDownCount>0 && it.cards.isEmpty() } ||
            next.foundations.sumOf { it.rank }>state.foundations.sumOf { it.rank } } == true
        // With unlimited draw-one redeals, inspecting stock preserves every play option.
        // Do not commit a waste card merely for a small placement/access bonus first.
        val selected = if(information!=null && !productive) information else best ?: fallback
        val explanation = selected?.let {
            val column = it.state.tableau.indexOfFirst { c -> c.faceDownCount > 0 && c.cards.isEmpty() }
            val goal = when {
                it.state.won -> "finish the foundations"
                column >= 0 -> "uncover column ${column+1}"
                it === information -> "learn stock before committing cards"
                it.state.requiresObservation -> "observe the next unknown card"
                it === fallback -> "check the next stock position"
                it.state.foundations.sumOf { f -> f.rank } > state.foundations.sumOf { f -> f.rank } -> "advance the foundations"
                else -> "improve access to cards"
            }
            "Plan: $goal (${it.line.size} ${if(it.line.size==1) "move" else "moves"})"
        } ?: "No productive line found within the search limits."
        return StrategicResult(selected?.line.orEmpty(),selected?.score ?: 0,work,limited,explanation,
            selected?.state?.let(::terminal) == true)
    }

    private fun value(state: GameState): Int {
        var score = state.foundations.sumOf { it.rank } * 40
        // Getting known cards out of the stock improves access; avoid rewarding stock turns themselves.
        score -= (state.stock.remaining.size + state.waste.cards.size) * 12
        val roots = state.tableau.mapNotNull { it.cards.firstOrNull() }
        for (column in state.tableau) {
            val top = column.top ?: continue
            // Reward distinct useful receiving cards, not the number of reversible shuffles.
            if (roots.any { it !in column.cards && validator.stacks(it,top) }) score += 6
        }
        val usefulKing = state.tableau.any { it.faceDownCount > 0 && it.cards.firstOrNull()?.rank == Rank.KING } ||
            (state.stock.remaining + state.waste.cards).any { it?.rank == Rank.KING }
        if (usefulKing && state.tableau.any { it.isEmpty }) score += 8
        return score
    }

    private companion object {
        val stockMoves = setOf(MoveType.DRAW_STOCK,MoveType.RECYCLE_STOCK)
        val wasteMoves = setOf(MoveType.WASTE_TO_TABLEAU,MoveType.WASTE_TO_FOUNDATION)
    }
}

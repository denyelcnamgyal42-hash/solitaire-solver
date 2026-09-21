package com.solitairevision.solver

import com.solitairevision.domain.*

data class SearchResult(val move: Move?, val score: Int, val visited: Int)
class SearchEngine(private val rules: GameRules = GameRules()) {
    private val validator = RuleValidator(rules)
    private val transition = StateTransition(validator)
    private val generator = MoveGenerator(validator)
    private val heuristic = HeuristicEvaluator()
    fun safeMoves(state: GameState): List<Move> = generator.generate(state).filter { move ->
        when (move.type) {
            MoveType.TABLEAU_TO_FOUNDATION -> FoundationSafety.isSafe(state.tableau[move.source].top!!,state)
            MoveType.WASTE_TO_FOUNDATION -> FoundationSafety.isSafe(state.waste.top!!,state)
            MoveType.TABLEAU_TO_TABLEAU -> !(move.cardIndex == 0 && state.tableau[move.source].faceDownCount == 0 && state.tableau[move.destination].isEmpty)
            else -> true
        }
    }
    private data class Node(val state: GameState, val first: Move, val score: Int, val depth: Int)
    fun search(state: GameState, depth: Int = 5, maxNodes: Int = 2500, beamWidth: Int = 64, avoid: Set<String> = emptySet()): SearchResult {
        val seen = mutableSetOf(StateHasher.key(state,rules))
        var visited = 0
        val baseline = heuristic.evaluate(state)
        fun expand(current: GameState, first: Move?, level: Int): List<Node> = safeMoves(current).mapNotNull { move ->
            if (visited >= maxNodes) return@mapNotNull null
            val next = transition.apply(current,move)
            val key = StateHasher.key(next,rules)
            if (key in avoid || !seen.add(key)) return@mapNotNull null
            visited++
            val rootMove = first ?: move
            val score = heuristic.evaluate(next) - baseline + heuristic.priority(state,rootMove) - level * 3 +
                if (move.type == MoveType.FLIP_TABLEAU) 250 else 0
            Node(next,rootMove,score,level)
        }
        var frontier = expand(state,null,1)
        // Keep exploring neutral rearrangements, but do not let one mask a valid
        // stock advance when no line demonstrates positive progress.
        fun eligible(node: Node) = node.score > 0 || node.first.type in listOf(MoveType.DRAW_STOCK,MoveType.RECYCLE_STOCK)
        var best = frontier.filter(::eligible).maxByOrNull { it.score }
        for (level in 2..depth.coerceIn(1,12)) {
            if (visited >= maxNodes) break
            frontier = frontier.sortedByDescending { it.score }.take(beamWidth).flatMap {
                if (it.state.requiresObservation || it.state.won) emptyList() else expand(it.state,it.first,level)
            }
            val candidate = frontier.filter(::eligible).maxByOrNull { it.score }
            if (candidate != null && (best == null || candidate.score > best.score)) best = candidate
            if (frontier.isEmpty()) break
        }
        // Unproductive rearrangements require demonstrated lookahead progress.
        val selected = best
        return SearchResult(selected?.first,selected?.score ?: 0,visited)
    }
}

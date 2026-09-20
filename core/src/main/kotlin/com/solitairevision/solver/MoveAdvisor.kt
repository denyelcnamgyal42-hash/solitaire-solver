package com.solitairevision.solver

import com.solitairevision.domain.*

class MoveAdvisor(private val rules: GameRules = GameRules()) {
    fun advise(state: GameState, searchDepth: Int = 5, threshold: Float = .92f, avoid: Set<String> = emptySet()): RecommendedMove {
        if (state.requiresObservation || state.confidence < threshold.coerceAtLeast(.80f) || RuleValidator(rules).errors(state).isNotEmpty())
            return RecommendedMove(Move(MoveType.RESCAN_REQUIRED),state.confidence,0f,ReasonCode.UNCERTAIN_OBSERVATION)
        val result = SearchEngine(rules).search(state,searchDepth,avoid=avoid)
        val move = result.move ?: Move(MoveType.NO_SAFE_MOVE)
        return RecommendedMove(move,state.confidence,if (result.move == null) .5f else .85f,
            if (result.move == null) ReasonCode.NO_PROGRESS else HeuristicEvaluator().reason(state,move),result.score)
    }
}

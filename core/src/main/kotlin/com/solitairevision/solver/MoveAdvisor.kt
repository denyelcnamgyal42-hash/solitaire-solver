package com.solitairevision.solver

import com.solitairevision.domain.*

class MoveAdvisor(private val rules: GameRules = GameRules(), private val checkDeadEnds: Boolean = true,
                  private val strategic: Boolean = true, private val informationFirst: Boolean = true) {
    fun advise(state: GameState, searchDepth: Int = 5, threshold: Float = .92f, avoid: Set<String> = emptySet()): RecommendedMove {
        if (state.requiresObservation || state.confidence < threshold.coerceAtLeast(.80f) || RuleValidator(rules).errors(state).isNotEmpty())
            return RecommendedMove(Move(MoveType.RESCAN_REQUIRED),state.confidence,0f,ReasonCode.UNCERTAIN_OBSERVATION)
        val plan = if(strategic) StrategicSearchEngine(rules,informationFirst).search(state,searchDepth,avoid=avoid) else null
        // A legal path to an observation or win is already a witness that this position
        // is not dead. Avoid a second, potentially much larger search for that same fact.
        if (checkDeadEnds && plan?.reachesObservationOrWin != true) {
            val proof = DeadEndChecker(rules).check(state)
            if (proof.status == DeadEndStatus.DEAD_END)
                return RecommendedMove(Move(MoveType.DEAD_END),state.confidence,0f,ReasonCode.EXHAUSTIVE_DEAD_END,
                    exhaustedStates=proof.states)
        }
        if (plan != null) {
            val result = plan
            val move = result.line.firstOrNull() ?: Move(MoveType.NO_SAFE_MOVE)
            return RecommendedMove(move,state.confidence,0f,
                if(result.line.isEmpty()) ReasonCode.NO_PROGRESS else HeuristicEvaluator().reason(state,move),result.score,
                plannedMoves=result.line,planSummary=result.explanation,searchTransitions=result.transitions,searchLimited=result.limited)
        }
        val result = SearchEngine(rules).search(state,searchDepth,avoid=avoid)
        val move = result.move ?: Move(MoveType.NO_SAFE_MOVE)
        return RecommendedMove(move,state.confidence,if (result.move == null) .5f else .85f,
            if (result.move == null) ReasonCode.NO_PROGRESS else HeuristicEvaluator().reason(state,move),result.score)
    }
}

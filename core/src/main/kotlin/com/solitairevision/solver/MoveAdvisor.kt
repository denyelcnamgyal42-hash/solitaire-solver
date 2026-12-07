package com.solitairevision.solver

import com.solitairevision.domain.*

class MoveAdvisor(private val rules: GameRules = GameRules(), private val checkDeadEnds: Boolean = true,
                  private val strategic: Boolean = true, private val informationFirst: Boolean = true,
                  private val foundationRescue: Boolean = true, private val expandedSearch: Boolean = false) {
    fun advise(state: GameState, searchDepth: Int = 5, threshold: Float = .92f, avoid: Set<String> = emptySet()): RecommendedMove {
        if (state.requiresObservation || state.confidence < threshold.coerceAtLeast(.80f) || RuleValidator(rules).errors(state).isNotEmpty())
            return RecommendedMove(Move(MoveType.RESCAN_REQUIRED),state.confidence,0f,ReasonCode.UNCERTAIN_OBSERVATION)
        val plan = if(strategic) StrategicSearchEngine(rules,informationFirst)
            .search(state,if(expandedSearch) (searchDepth+1).coerceAtMost(12) else searchDepth,
                maxNodes=if(expandedSearch) 24000 else 8000,beamWidth=if(expandedSearch) 128 else 64,avoid=avoid) else null
        // A legal path to an observation or win is already a witness that this position
        // is not dead. Avoid a second, potentially much larger search for that same fact.
        if (checkDeadEnds && plan?.reachesObservationOrWin != true) {
            val proof = DeadEndChecker(rules).check(state)
            if (proof.status == DeadEndStatus.DEAD_END)
                return RecommendedMove(Move(MoveType.DEAD_END),state.confidence,0f,ReasonCode.EXHAUSTIVE_DEAD_END,
                    exhaustedStates=proof.states)
        }
        if (plan != null) {
            if(foundationRescue && !plan.reachesObservationOrWin && plan.line.none {
                    it.type==MoveType.TABLEAU_TO_FOUNDATION || it.type==MoveType.WASTE_TO_FOUNDATION }) {
                val rescue=FoundationRescue(rules).search(state,avoid)
                if(rescue.line.isNotEmpty()) {
                    var end=state
                    val transition=StateTransition(RuleValidator(rules))
                    rescue.line.forEach { end=transition.apply(end,it) }
                    val column=end.tableau.indexOfFirst { it.faceDownCount>0 && it.cards.isEmpty() }
                    val goal=if(end.won) "finish foundations" else "uncover column ${column+1}"
                    return RecommendedMove(rescue.line.first(),state.confidence,0f,ReasonCode.NECESSARY_FOUNDATION_RISK,
                        plannedMoves=rescue.line,planSummary="Plan: $goal; foundation risk required (${rescue.line.size} moves)",
                        searchTransitions=plan.transitions+rescue.transitions,searchLimited=true,requiresFoundationRisk=true,
                        conservativeStatesExhausted=rescue.conservativeStates)
                }
            }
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

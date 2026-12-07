package com.solitairevision.solver

import com.solitairevision.domain.*

/** A verified, uninterrupted draw-one prefix ending at a card the plan will play. */
data class KnownStockRun(val target: Card, val states: List<GameState>) {
    val taps: Int get() = states.size
    val instruction: String get() = "Draw until $target ($taps ${if(taps==1) "tap" else "taps"})"
}

fun RecommendedMove.knownStockRun(state: GameState, rules: GameRules = GameRules()): KnownStockRun? {
    if(rules.drawCount!=1 || move.type!=MoveType.DRAW_STOCK || plannedMoves.firstOrNull()!=move ||
        !state.stock.countKnown || state.requiresObservation) return null
    val draws=plannedMoves.takeWhile { it.type==MoveType.DRAW_STOCK }
    val play=plannedMoves.getOrNull(draws.size) ?: return null
    if(play.type!=MoveType.WASTE_TO_TABLEAU && play.type!=MoveType.WASTE_TO_FOUNDATION) return null
    val validator=RuleValidator(rules)
    val transition=StateTransition(validator)
    val states=mutableListOf<GameState>()
    var next=state
    for(draw in draws) {
        if(next.stock.remaining.firstOrNull()==null || !validator.legal(next,draw)) return null
        next=transition.apply(next,draw)
        if(next.requiresObservation) return null
        states.add(next)
    }
    if(!validator.legal(next,play)) return null
    return next.waste.top?.let { KnownStockRun(it,states) }
}

fun RecommendedMove.instruction(state: GameState, rules: GameRules = GameRules()): String =
    knownStockRun(state,rules)?.instruction ?: move.describe(state)

fun RecommendedMove.afterConfirmedMoves(count: Int): RecommendedMove? {
    require(count>0 && count<=plannedMoves.size)
    require(requiresFoundationRisk || plannedMoves.take(count).all { it.type==MoveType.DRAW_STOCK })
    val remaining=plannedMoves.drop(count)
    return if(remaining.isNotEmpty() && (requiresFoundationRisk || remaining.first().type==MoveType.DRAW_STOCK)) copy(
        move=remaining.first(),plannedMoves=remaining,
        planSummary=planSummary.substringBeforeLast(" (")+" (${remaining.size} moves)") else null
}

package com.solitairevision.domain

import kotlinx.serialization.Serializable

@Serializable enum class Color { RED, BLACK }
@Serializable enum class Suit(val color: Color, val symbol: String) {
    SPADES(Color.BLACK, "♠"), CLUBS(Color.BLACK, "♣"), DIAMONDS(Color.RED, "♦"), HEARTS(Color.RED, "♥")
}
@Serializable enum class Rank(val value: Int, val label: String) {
    ACE(1,"A"), TWO(2,"2"), THREE(3,"3"), FOUR(4,"4"), FIVE(5,"5"), SIX(6,"6"),
    SEVEN(7,"7"), EIGHT(8,"8"), NINE(9,"9"), TEN(10,"10"), JACK(11,"J"), QUEEN(12,"Q"), KING(13,"K")
}
@Serializable data class Card(val rank: Rank, val suit: Suit) {
    val color: Color get() = suit.color
    override fun toString() = rank.label + suit.symbol
}
@Serializable sealed class CardState {
    @Serializable data object Unknown : CardState()
    @Serializable data class Visible(val card: Card) : CardState()
}
@Serializable data class TableauColumn(val faceDownCount: Int = 0, val cards: List<Card> = emptyList()) {
    init { require(faceDownCount >= 0) }
    val top: Card? get() = cards.lastOrNull()
    val hidden: List<CardState> get() = List(faceDownCount) { CardState.Unknown }
    val isEmpty: Boolean get() = faceDownCount == 0 && cards.isEmpty()
}
@Serializable data class Foundation(val suit: Suit, val rank: Int = 0) { init { require(rank in 0..13) } }
@Serializable data class KnownStockCycle(val cards: List<Card> = emptyList(), val complete: Boolean = false, val currentIndex: Int = 0)
@Serializable data class StockState(
    // Next draw is first. Nulls explicitly represent unknown physical cards.
    val remaining: List<Card?> = emptyList(),
    val knownCycle: KnownStockCycle = KnownStockCycle(),
    val redeals: Int = 0,
    val countKnown: Boolean = true,
    val redealCountKnown: Boolean = true
) { init { require(redeals >= 0) } }
@Serializable data class WasteState(val cards: List<Card?> = emptyList()) { val top: Card? get() = cards.lastOrNull() }
@Serializable data class GameRules(val drawCount: Int = 1, val maxRedeals: Int? = null, val kingsOnlyEmpty: Boolean = true) {
    init { require(drawCount in 1..3); require(maxRedeals == null || maxRedeals >= 0) }
}
@Serializable data class GameState(
    val tableau: List<TableauColumn> = List(7) { TableauColumn() },
    val foundations: List<Foundation> = Suit.entries.map { Foundation(it) },
    val stock: StockState = StockState(),
    val waste: WasteState = WasteState(),
    val confidence: Float = 1f,
    val requiresObservation: Boolean = false
) {
    init { require(tableau.size == 7); require(foundations.map { it.suit }.toSet() == Suit.entries.toSet()); require(foundations.size == 4) }
    fun foundation(suit: Suit) = foundations.first { it.suit == suit }.rank
    val won: Boolean get() = foundations.all { it.rank == 13 }
}
@Serializable enum class MoveType {
    TABLEAU_TO_TABLEAU, WASTE_TO_TABLEAU, TABLEAU_TO_FOUNDATION, WASTE_TO_FOUNDATION,
    DRAW_STOCK, RECYCLE_STOCK, FLIP_TABLEAU, NO_SAFE_MOVE, RESCAN_REQUIRED, DEAD_END
}
@Serializable data class Move(val type: MoveType, val source: Int = -1, val destination: Int = -1, val cardIndex: Int = -1)
@Serializable enum class ReasonCode {
    REVEALS_HIDDEN_CARD, SAFE_FOUNDATION_ADVANCE, CREATES_EMPTY_COLUMN, UNBLOCKS_TABLEAU,
    PLAYS_STOCK_CARD, ONLY_LEGAL_PROGRESS, STOCK_ADVANCE_REQUIRED, UNCERTAIN_OBSERVATION, NO_PROGRESS, EXHAUSTIVE_DEAD_END,
    NECESSARY_FOUNDATION_RISK
}
@Serializable data class RecommendedMove(val move: Move, val visionConfidence: Float, val solverConfidence: Float, val reasonCode: ReasonCode, val score: Int = 0, val exhaustedStates: Int = 0,
    val plannedMoves: List<Move> = emptyList(), val planSummary: String = "", val searchTransitions: Int = 0, val searchLimited: Boolean = false,
    val requiresFoundationRisk: Boolean = false, val conservativeStatesExhausted: Int = 0)
@Serializable data class ObservedGameState(val state: GameState, val timestamp: Long, val errors: List<String> = emptyList())

fun Move.describe(state: GameState): String {
    val card = when (type) {
        MoveType.TABLEAU_TO_TABLEAU -> state.tableau.getOrNull(source)?.cards?.getOrNull(cardIndex)
        MoveType.TABLEAU_TO_FOUNDATION -> state.tableau.getOrNull(source)?.top
        else -> state.waste.top
    }
    return when (type) {
        MoveType.TABLEAU_TO_TABLEAU, MoveType.WASTE_TO_TABLEAU -> "$card → ${state.tableau.getOrNull(destination)?.top ?: "COLUMN ${destination + 1}"}"
        MoveType.TABLEAU_TO_FOUNDATION, MoveType.WASTE_TO_FOUNDATION -> "$card → FOUNDATION"
        MoveType.FLIP_TABLEAU -> "FLIP COLUMN ${source + 1}"
        MoveType.NO_SAFE_MOVE -> if(state.won) "GAME COMPLETE" else "NO MOVE FOUND"
        MoveType.DEAD_END -> "DEAD END DETECTED"
        else -> type.name.replace('_', ' ')
    }
}

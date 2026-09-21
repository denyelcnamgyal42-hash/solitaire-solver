package com.solitairevision.solver

import com.solitairevision.domain.*

enum class DeadEndStatus { NOT_APPLICABLE, CONTINUATION_FOUND, INCONCLUSIVE, DEAD_END }
data class DeadEndResult(val status: DeadEndStatus, val states: Int = 0, val transitions: Int = 0)

/** Exhausts the known part of a deal. Reaching ANY hidden-card flip or win
 * invalidates a dead-end proof; no hidden identity is ever guessed.
 * All legal foundation moves are included, even those the advisor avoids.
 */
class DeadEndChecker(private val rules: GameRules = GameRules()) {
    private data class Key(val columns: List<TableauColumn>, val foundations: List<Int>,
        val stock: List<Card?>, val waste: List<Card?>, val redeals: Int?)
    private val columnOrder=Comparator<TableauColumn> { a,b ->
        var order=a.faceDownCount.compareTo(b.faceDownCount)
        if(order==0) order=a.cards.size.compareTo(b.cards.size)
        if(order==0) for(i in a.cards.indices) {
            order=(a.cards[i].rank.value*4+a.cards[i].suit.ordinal).compareTo(b.cards[i].rank.value*4+b.cards[i].suit.ordinal)
            if(order!=0) break
        }
        order
    }
    // Known counts and observation flags cannot change before a frontier. Cycle
    // metadata doesn't affect legality. Structural keys avoid repeated card text.
    private fun key(s: GameState)=Key(s.tableau.sortedWith(columnOrder),Suit.entries.map { s.foundation(it) },
        s.stock.remaining,s.waste.cards,s.stock.redeals.takeIf { rules.maxRedeals!=null })
    fun check(state: GameState, maxStates: Int = 12_000, maxTransitions: Int = 150_000): DeadEndResult {
        require(maxStates >= 0 && maxTransitions >= 0)
        val validator = RuleValidator(rules)
        val count = state.tableau.sumOf { it.faceDownCount + it.cards.size } +
            state.foundations.sumOf { it.rank } + state.stock.remaining.size + state.waste.cards.size
        if (state.requiresObservation || count != 52 || validator.errors(state).isNotEmpty() ||
            !state.stock.countKnown || (state.stock.remaining + state.waste.cards).any { it == null } ||
            (rules.maxRedeals != null && !state.stock.redealCountKnown))
            return DeadEndResult(DeadEndStatus.NOT_APPLICABLE)
        fun frontier(s: GameState) = s.won || s.requiresObservation || s.tableau.any { it.faceDownCount > 0 && it.cards.isEmpty() }
        if (frontier(state)) return DeadEndResult(DeadEndStatus.CONTINUATION_FOUND, 1)
        if (maxStates == 0 || maxTransitions == 0) return DeadEndResult(DeadEndStatus.INCONCLUSIVE)
        val generator = MoveGenerator(validator)
        val transition = StateTransition(validator)
        val seen = hashSetOf(key(state))
        val queue = ArrayDeque<GameState>().apply { add(state) }
        var transitions = 0
        // Deliberately independent of session history and heuristic beam pruning.
        // Exhaustion is sound only if every reachable legal branch was considered.
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            for (move in generator.generate(current)) {
                if (transitions >= maxTransitions) return DeadEndResult(DeadEndStatus.INCONCLUSIVE, seen.size, transitions)
                transitions++
                val next = transition.apply(current, move)
                if (frontier(next)) return DeadEndResult(DeadEndStatus.CONTINUATION_FOUND, seen.size, transitions)
                val key = key(next)
                if (key in seen) continue
                if (seen.size >= maxStates) return DeadEndResult(DeadEndStatus.INCONCLUSIVE, seen.size, transitions)
                seen.add(key)
                queue.addLast(next)
            }
        }
        return DeadEndResult(DeadEndStatus.DEAD_END, seen.size, transitions)
    }
}

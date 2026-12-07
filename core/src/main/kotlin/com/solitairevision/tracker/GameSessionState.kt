package com.solitairevision.tracker

import com.solitairevision.domain.*
import com.solitairevision.solver.*

data class GameSessionState(val state: GameState? = null, val recommendation: RecommendedMove? = null,
    val moveConfirmed: Boolean = false, val rescanRequired: Boolean = false, val message: String = "New session",
    val planContinuation: RecommendedMove? = null, val confirmedActions: Int = 0)

class SessionTracker(private val rules: GameRules = GameRules()) {
    var session=GameSessionState(); private set
    private val history=linkedSetOf<String>()
    private var pending: GameState?=null
    private val stockTracker=StockTracker(rules)
    val visited: Set<String> get() = history.toSet()
    fun reset() { session=GameSessionState(); history.clear(); pending=null }
    fun recommend(move: RecommendedMove) { session=session.copy(recommendation=move,planContinuation=null) }
    fun observe(observed: ObservedGameState): GameSessionState {
        val now=observed.state
        if(observed.errors.isNotEmpty() || now.confidence<.80f || RuleValidator(rules).errors(now).isNotEmpty()) {
            pending=null
            session=session.copy(rescanRequired=true,moveConfirmed=false,message="Invalid observation; full rescan required")
            return session
        }
        val before=session.state
        if(before==null) return adopt(now,"Session started")
        if(Suit.entries.any { now.foundation(it)<before.foundation(it) }) {
            pending=null
            session=session.copy(rescanRequired=true,moveConfirmed=false,message="Foundation regressed. Rescan, or Reset Game if this is a new deal.")
            return session
        }
        if(visibleEqual(before,now)) { pending=null; session=session.copy(state=before.copy(confidence=now.confidence),rescanRequired=false,moveConfirmed=false,
            planContinuation=null,confirmedActions=0); return session }
        // Only infer skipped frames inside the exact known draw prefix shown to the user.
        // No recycling, unseen cards, or unobserved tableau/foundation moves are inferred.
        val advice=session.recommendation
        val run=advice?.knownStockRun(before,rules)
        val matches=run?.states?.withIndex()?.filter { visibleEqual(it.value,now) }.orEmpty()
        if(matches.size==1) {
            val match=matches.single()
            val count=match.index+1
            val accepted=stockTracker.synchronize(match.value.copy(confidence=now.confidence))
            if(RuleValidator(rules).errors(accepted).isEmpty()) {
                pending=null
                (listOf(before)+run!!.states.take(count-1)).forEach { remember(it) }
                val continuation=advice!!.afterConfirmedMoves(count)?.copy(visionConfidence=now.confidence)
                session=GameSessionState(accepted,moveConfirmed=true,message="Observed $count planned stock draw(s)",
                    planContinuation=continuation,confirmedActions=count)
                return session
            }
        }
        val candidates=MoveGenerator(RuleValidator(rules)).generate(before).mapNotNull { move ->
            reconcile(before,move,now)?.let { move to it }
        }
        if(candidates.size==1) {
            val (move,state)=candidates.single()
            pending=null; remember(before)
            val confirmed=move==session.recommendation?.move
            val continuation=advice?.takeIf { confirmed && it.requiresFoundationRisk }?.afterConfirmedMoves(1)
                ?.copy(visionConfidence=now.confidence)
            session=GameSessionState(state,moveConfirmed=confirmed,message="Observed ${move.type}",confirmedActions=1,
                planContinuation=continuation)
            return session
        }
        // Unexpected observations are not applied on the first parse. Require another full parse.
        if(pending!=null && visibleEqual(pending!!,now)) {
            history.clear(); pending=null
            return adopt(now,"Board resynchronized; uncertain stock history discarded")
        }
        pending=now
        session=session.copy(rescanRequired=true,moveConfirmed=false,message="Unexpected change; full rescan required")
        return session
    }
    private fun adopt(now: GameState,message: String): GameSessionState {
        session=GameSessionState(stockTracker.synchronize(now),message=message); return session
    }
    private fun remember(state: GameState) {
        history.add(StateHasher.key(state,rules))
        if(history.size>512) history.remove(history.first())
    }
    private fun reconcile(before: GameState,move: Move,now: GameState): GameState? {
        var expected=StateTransition(RuleValidator(rules)).apply(before,move)
        if(move.type==MoveType.FLIP_TABLEAU) {
            val col=before.tableau[move.source]; val actual=now.tableau[move.source]
            if(actual.faceDownCount!=col.faceDownCount-1 || actual.cards.size!=1) return null
            expected=expected.copy(tableau=expected.tableau.toMutableList().also { it[move.source]=actual },requiresObservation=false)
        }
        if(move.type==MoveType.DRAW_STOCK && (now.waste.top==null || now.waste.top==before.waste.top)) return null
        expected=stockTracker.afterMove(before,move,expected,now) ?: return null
        // Many Klondike apps flip the newly exposed card as part of the player's move.
        val columns=expected.tableau.toMutableList()
        for(i in columns.indices) {
            val wanted=columns[i]; val actual=now.tableau[i]
            if(wanted.faceDownCount>0 && wanted.cards.isEmpty() && actual.faceDownCount==wanted.faceDownCount-1 && actual.cards.size==1) columns[i]=actual
        }
        expected=expected.copy(tableau=columns,confidence=now.confidence)
        if(!visibleEqual(expected,now) || RuleValidator(rules).errors(expected).isNotEmpty()) return null
        return expected
    }
    companion object {
        fun visibleEqual(a: GameState,b: GameState)=a.tableau==b.tableau && a.foundations==b.foundations &&
            a.waste.top==b.waste.top && a.waste.cards.isEmpty()==b.waste.cards.isEmpty() && a.stock.remaining.isEmpty()==b.stock.remaining.isEmpty()
    }
}

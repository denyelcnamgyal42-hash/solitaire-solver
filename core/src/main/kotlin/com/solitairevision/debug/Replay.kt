package com.solitairevision.debug

import com.solitairevision.domain.*
import com.solitairevision.solver.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
@Serializable data class ReplayRecord(
    val version: Int = 1, val timestamp: Long, val state: GameState, val rules: GameRules,
    val searchDepth: Int, val threshold: Float, val avoidedStates: Set<String> = emptySet(),
    val recommendation: RecommendedMove, val playerMoveConfirmed: Boolean,
    val advisorVersion: Int = 1,
    val confirmedActions: Int = if(playerMoveConfirmed) 1 else 0,
    @kotlinx.serialization.json.JsonNames("continuedStockPlan") val continuedPlan: Boolean = false,
    val reusedRecommendation: Boolean = false
)
object ReplayCodec {
    private val json=Json { encodeDefaults=true }
    fun encode(record: ReplayRecord)=json.encodeToString(record)
    // Work counters are diagnostic, not a move or plan. Keep comparing every
    // behavioral field and report work-counter drift separately in the CLI.
    fun sameDecision(expected: RecommendedMove,actual: RecommendedMove)=
        expected.copy(searchTransitions=0)==actual.copy(searchTransitions=0)
    // Replay tracks physical column indices; symmetry-normalized search keys are
    // insufficient here because advice names a particular source/destination.
    private fun physicalState(state: GameState)=state.copy(confidence=1f,
        stock=state.stock.copy(knownCycle=KnownStockCycle()))
    fun decode(line: String)=json.decodeFromString<ReplayRecord>(line).also {
        require(it.version==1) { "Unsupported replay version" }
        require(it.advisorVersion in 1..6) { "Unsupported advisor version" }
    }
    fun replay(record: ReplayRecord): RecommendedMove {
        require(!record.continuedPlan && !record.reusedRecommendation) { "A retained plan requires its preceding observation" }
        return MoveAdvisor(record.rules,checkDeadEnds=record.advisorVersion>=2,
        strategic=record.advisorVersion>=3,informationFirst=record.advisorVersion>=4,
        foundationRescue=record.advisorVersion>=6,expandedSearch=record.advisorVersion==5)
        .advise(record.state,record.searchDepth,record.threshold,record.avoidedStates)
    }
    fun validateReuse(previous: ReplayRecord,record: ReplayRecord) {
        require(record.advisorVersion>=6)
        require(record.reusedRecommendation && !record.continuedPlan && !record.playerMoveConfirmed && record.confirmedActions==0)
        require(record.advisorVersion==previous.advisorVersion && record.rules==previous.rules &&
            record.searchDepth==previous.searchDepth && record.threshold==previous.threshold && record.avoidedStates==previous.avoidedStates)
        require(physicalState(record.state)==physicalState(previous.state))
        require(record.recommendation==previous.recommendation.copy(visionConfidence=record.state.confidence))
    }
    fun validateContinuation(previous: ReplayRecord,record: ReplayRecord) {
        require(record.advisorVersion>=5 && record.continuedPlan && record.playerMoveConfirmed)
        if(previous.recommendation.requiresFoundationRisk) require(record.advisorVersion>=6)
        require(previous.rules==record.rules)
        val run=previous.recommendation.knownStockRun(previous.state,record.rules)
        require(record.confirmedActions>0)
        if(!previous.recommendation.requiresFoundationRisk) require(run!=null && record.confirmedActions<run.taps)
        if(record.confirmedActions>1) require(run!=null && record.confirmedActions<=run.taps)
        var reached=previous.state
        require(record.confirmedActions<previous.recommendation.plannedMoves.size)
        for(move in previous.recommendation.plannedMoves.take(record.confirmedActions)) {
            require(!reached.requiresObservation)
            reached=StateTransition(RuleValidator(record.rules)).apply(reached,move)
        }
        require(physicalState(reached)==physicalState(record.state))
        require(previous.recommendation.afterConfirmedMoves(record.confirmedActions)?.copy(visionConfidence=record.state.confidence)==record.recommendation)
        var state=record.state
        val validator=RuleValidator(record.rules)
        for(move in record.recommendation.plannedMoves) {
            require(!state.requiresObservation && validator.legal(state,move))
            state=StateTransition(validator).apply(state,move)
            require(StateHasher.key(state,record.rules) !in record.avoidedStates)
        }
    }
}
fun main(args: Array<String>) {
    require(args.size==1) { "Usage: replay <observations.jsonl>" }
    var count=0
    var previous: ReplayRecord?=null
    var continuations=0
    var reused=0
    var workCounterDifferences=0
    File(args[0]).useLines { lines -> lines.filter { it.isNotBlank() }.forEach { line ->
        val record=ReplayCodec.decode(line); count++
        if(record.reusedRecommendation) {
            ReplayCodec.validateReuse(requireNotNull(previous),record); reused++
        } else if(record.continuedPlan) {
            ReplayCodec.validateContinuation(requireNotNull(previous),record); continuations++
        } else {
            val actual=ReplayCodec.replay(record)
            check(ReplayCodec.sameDecision(record.recommendation,actual)) { "Replay mismatch at record $count: expected ${record.recommendation}, got $actual" }
            if(actual.searchTransitions!=record.recommendation.searchTransitions) workCounterDifferences++
        }
        previous=record
    } }
    check(count>0) { "Replay contains no observations" }
    println("$count observations checked: ${count-continuations-reused} deterministic decisions, $continuations validated continuations, $reused unchanged-board reuses")
    if(workCounterDifferences>0) println("Diagnostic note: $workCounterDifferences search-work counts differed; all compared moves, plans, scores, reasons and limits matched.")
}

package com.solitairevision.debug

import com.solitairevision.domain.*
import com.solitairevision.solver.MoveAdvisor
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable data class ReplayRecord(
    val version: Int = 1, val timestamp: Long, val state: GameState, val rules: GameRules,
    val searchDepth: Int, val threshold: Float, val avoidedStates: Set<String> = emptySet(),
    val recommendation: RecommendedMove, val playerMoveConfirmed: Boolean,
    val advisorVersion: Int = 1
)
object ReplayCodec {
    private val json=Json { encodeDefaults=true }
    fun encode(record: ReplayRecord)=json.encodeToString(record)
    fun decode(line: String)=json.decodeFromString<ReplayRecord>(line).also {
        require(it.version==1) { "Unsupported replay version" }
        require(it.advisorVersion in 1..4) { "Unsupported advisor version" }
    }
    fun replay(record: ReplayRecord)=MoveAdvisor(record.rules,checkDeadEnds=record.advisorVersion>=2,
        strategic=record.advisorVersion>=3,informationFirst=record.advisorVersion>=4)
        .advise(record.state,record.searchDepth,record.threshold,record.avoidedStates)
}
fun main(args: Array<String>) {
    require(args.size==1) { "Usage: replay <observations.jsonl>" }
    var count=0
    File(args[0]).useLines { lines -> lines.filter { it.isNotBlank() }.forEach { line ->
        val record=ReplayCodec.decode(line); val actual=ReplayCodec.replay(record); count++
        check(actual==record.recommendation) { "Replay mismatch at record $count: expected ${record.recommendation}, got $actual" }
    } }
    check(count>0) { "Replay contains no observations" }
    println("$count observations reproduced deterministically")
}

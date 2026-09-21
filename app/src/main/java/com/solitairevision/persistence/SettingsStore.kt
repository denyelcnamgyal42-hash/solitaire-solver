package com.solitairevision.persistence

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.solitairevision.domain.GameRules
import com.solitairevision.vision.*
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore by preferencesDataStore("assistant")
data class AppSettings(
    val geometry: BoardGeometry = BoardGeometry(), val rules: GameRules = GameRules(),
    val threshold: Float = .92f, val scanHz: Int = 2, val searchDepth: Int = 5,
    val showConfidence: Boolean = true, val recordSessions: Boolean = false,
    val overlayX: Int = 8, val overlayY: Int = 80
)
class SettingsStore(private val context: Context) {
    private val key=stringPreferencesKey("settings")
    val flow=context.dataStore.data.map { prefs -> runCatching { decode(JSONObject(prefs[key] ?: "{}")) }.getOrDefault(AppSettings()) }
    suspend fun save(settings: AppSettings) { context.dataStore.edit { it[key]=encode(settings).toString() } }
    suspend fun position(x: Int, y: Int) { context.dataStore.edit { prefs ->
        val settings=runCatching { decode(JSONObject(prefs[key] ?: "{}")) }.getOrDefault(AppSettings())
        prefs[key]=encode(settings.copy(overlayX=x,overlayY=y)).toString()
    } }
    companion object {
        private fun rect(r: NormalizedRect)=JSONArray(listOf(r.left,r.top,r.right,r.bottom))
        private fun rect(a: JSONArray)=NormalizedRect(a.getDouble(0).toFloat(),a.getDouble(1).toFloat(),a.getDouble(2).toFloat(),a.getDouble(3).toFloat())
        fun encode(s: AppSettings): JSONObject = JSONObject().apply {
            put("draw",s.rules.drawCount); put("redeals",s.rules.maxRedeals ?: -1); put("kings",s.rules.kingsOnlyEmpty)
            put("threshold",s.threshold); put("hz",s.scanHz); put("depth",s.searchDepth); put("confidence",s.showConfidence); put("record",s.recordSessions)
            put("x",s.overlayX); put("y",s.overlayY)
            put("geometry",JSONObject().apply {
                put("board",rect(s.geometry.board)); put("stock",rect(s.geometry.stock)); put("waste",rect(s.geometry.waste))
                put("tableau",JSONArray(s.geometry.tableau.map { rect(it) })); put("foundations",JSONArray(s.geometry.foundations.map { rect(it) }))
                put("rank",rect(s.geometry.rank)); put("suit",rect(s.geometry.suit)); put("cardAspect",s.geometry.cardAspect)
                put("calibrated",s.geometry.calibrated); put("frameAspect",s.geometry.frameAspect)
                put("hiddenStep",s.geometry.hiddenStepRatio); put("faceUpStep",s.geometry.faceUpStepRatio)
            })
        }
        fun decode(j: JSONObject): AppSettings {
            val g=j.optJSONObject("geometry")
            val geometry=if(g==null) BoardGeometry() else BoardGeometry(rect(g.getJSONArray("board")),
                List(7) { rect(g.getJSONArray("tableau").getJSONArray(it)) },rect(g.getJSONArray("stock")),rect(g.getJSONArray("waste")),
                List(4) { rect(g.getJSONArray("foundations").getJSONArray(it)) },rect(g.getJSONArray("rank")),rect(g.getJSONArray("suit")),
                g.getDouble("cardAspect").toFloat(),g.getBoolean("calibrated"),g.optDouble("frameAspect",0.0).toFloat(),
                g.optDouble("hiddenStep").toFloat().takeIf { it.isFinite() && it in .05f..1f },g.optDouble("faceUpStep").toFloat().takeIf { it.isFinite() && it in .05f..1f })
            return AppSettings(geometry,GameRules(j.optInt("draw",1),j.optInt("redeals",-1).takeIf { it>=0 },j.optBoolean("kings",true)),
                j.optDouble("threshold",.92).toFloat().coerceIn(.80f,1f),j.optInt("hz",2).coerceIn(1,3),j.optInt("depth",5).coerceIn(1,12),
                j.optBoolean("confidence",true),j.optBoolean("record",false),j.optInt("x",8),j.optInt("y",80))
        }
    }
}

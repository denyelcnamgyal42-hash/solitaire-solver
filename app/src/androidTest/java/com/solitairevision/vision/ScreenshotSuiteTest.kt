package com.solitairevision.vision

import android.graphics.BitmapFactory
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.solitairevision.persistence.SettingsStore
import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.opencv.android.OpenCVLoader
import android.graphics.Bitmap
import com.solitairevision.solver.RuleValidator
import org.json.JSONObject
import java.io.File

@RunWith(AndroidJUnit4::class)
class ScreenshotSuiteTest {
    @Test fun livePhoneEmptyColumn() {
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val assets=instrumentation.context.assets
        assumeTrue(assets.list("").orEmpty().contains("phone-empty-column.png"))
        assertTrue(OpenCVLoader.initLocal())
        val settings=instrumentation.targetContext.assets.open("target_profile.json").bufferedReader().use { SettingsStore.decode(JSONObject(it.readText())) }
        val frame=assets.open("phone-empty-column.png").use { BitmapFactory.decodeStream(it) }
        try { TemplateBank().use { bank ->
            bank.load(instrumentation.targetContext.assets)
            val result=BoardParser(CardClassifier(bank)).parse(frame,settings.geometry,settings.threshold)
            assertTrue("${result.errors}; ${result.cards.filter { it.confidence<settings.threshold }}",result.safe)
            val state=result.observation!!.state
            assertEquals(listOf(0,0,0,2,0,5,6),state.tableau.map { it.faceDownCount })
            assertEquals(listOf("KH QS JD","","5S","7D 6C 5H 4C 3H","KD","9D 8S 7H 6S 5D","8H 7S 6D 5C 4D 3C"),
                state.tableau.map { col -> col.cards.joinToString(" ") { "${it.rank.label}${it.suit.name.first()}" } })
            assertEquals(com.solitairevision.domain.MoveType.DRAW_STOCK,com.solitairevision.solver.MoveAdvisor().advise(state).move.type)
        } } finally { frame.recycle() }
    }
    @Test fun targetScreenshotFixtures() {
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val assets=instrumentation.context.assets
        assumeTrue("Place real screenshots and cases.json in vision_samples",assets.list("").orEmpty().contains("cases.json"))
        assertTrue(OpenCVLoader.initLocal())
        val cases=assets.open("cases.json").bufferedReader().use { JSONArray(it.readText()) }
        assertTrue("Fixture suite must not be empty",cases.length()>0)
        assumeTrue("Target screenshot files are local and not committed",(0 until cases.length()).all { assets.list("").orEmpty().contains(cases.getJSONObject(it).getString("image")) })
        TemplateBank().use { bank ->
            bank.load(instrumentation.targetContext.assets)
            for(i in 0 until cases.length()) {
                val case=cases.getJSONObject(i)
                val bitmap=assets.open(case.getString("image")).use { BitmapFactory.decodeStream(it) }
                try {
                    val settings=SettingsStore.decode(case.getJSONObject("settings"))
                    val result=BoardParser(CardClassifier(bank)).parse(bitmap,settings.geometry,settings.threshold)
                    assertTrue("${case.getString("image")}: ${result.errors}; low cards: ${result.cards.filter { it.confidence<settings.threshold }}",result.safe)
                    val expected=case.getJSONArray("cards")
                    val actual=result.cards.mapNotNull { it.card?.toString() }.sorted()
                    assertEquals(case.getString("image"),List(expected.length()) { expected.getString(it) }.sorted(),actual)
                    if(i==0) {
                        val scaled=Bitmap.createScaledBitmap(bitmap,bitmap.width*2,bitmap.height*2,true)
                        try {
                            val result2=BoardParser(CardClassifier(bank)).parse(scaled,settings.geometry,settings.threshold)
                            assertTrue("2x scale: ${result2.errors}",result2.safe)
                            assertEquals(actual,result2.cards.mapNotNull { it.card?.toString() }.sorted())
                        } finally { scaled.recycle() }
                    }
                } finally { bitmap.recycle() }
            }
        }
    }
    @Test fun auditAllProvidedScreenshots() {
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val assets=instrumentation.context.assets
        val screenshots=assets.list("").orEmpty().filter { it.endsWith(".jpeg") }
        assumeTrue("No target screenshots supplied",screenshots.isNotEmpty())
        assertTrue(OpenCVLoader.initLocal())
        val settings=instrumentation.targetContext.assets.open("target_profile.json").bufferedReader().use { SettingsStore.decode(JSONObject(it.readText())) }
        val report=JSONArray();var accepted=0
        TemplateBank().use { bank ->
            bank.load(instrumentation.targetContext.assets)
            for(name in screenshots) {
                val frame=assets.open(name).use { BitmapFactory.decodeStream(it) }
                try {
                    val result=BoardParser(CardClassifier(bank)).parse(frame,settings.geometry,settings.threshold)
                    report.put(JSONObject().put("image",name).put("safe",result.safe).put("errors",JSONArray(result.errors))
                        .put("cards",JSONArray(result.cards.map { "${it.card}:${it.confidence}" })))
                    if(!result.safe) android.util.Log.i("TargetAudit","$name: ${result.errors}; low: ${result.cards.filter { it.confidence<settings.threshold }}")
                    if(result.safe) {
                        accepted++
                        assertTrue(RuleValidator().errors(result.observation!!.state).isEmpty())
                        assertTrue(result.cards.all { it.card!=null && it.confidence>=settings.threshold })
                    }
                } finally { frame.recycle() }
            }
        }
        File(instrumentation.targetContext.filesDir,"target_validation.json").writeText(report.toString(2))
        println("Target corpus: $accepted / ${screenshots.size} confidently parsed; ambiguous frames rejected")
        assertTrue("No supplied board could be recognized",accepted>0)
    }
}

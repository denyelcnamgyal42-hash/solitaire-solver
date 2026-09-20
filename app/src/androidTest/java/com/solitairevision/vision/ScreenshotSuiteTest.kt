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

@RunWith(AndroidJUnit4::class)
class ScreenshotSuiteTest {
    @Test fun targetScreenshotFixtures() {
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val assets=instrumentation.context.assets
        assumeTrue("Place real screenshots and cases.json in vision_samples",assets.list("").orEmpty().contains("cases.json"))
        assertTrue(OpenCVLoader.initLocal())
        val cases=assets.open("cases.json").bufferedReader().use { JSONArray(it.readText()) }
        assertTrue("Fixture suite must not be empty",cases.length()>0)
        TemplateBank().use { bank ->
            bank.load(instrumentation.targetContext.assets)
            for(i in 0 until cases.length()) {
                val case=cases.getJSONObject(i)
                val bitmap=assets.open(case.getString("image")).use { BitmapFactory.decodeStream(it) }
                try {
                    val settings=SettingsStore.decode(case.getJSONObject("settings"))
                    val result=BoardParser(CardClassifier(bank)).parse(bitmap,settings.geometry,settings.threshold)
                    assertTrue("${case.getString("image")}: ${result.errors}",result.safe)
                    val expected=case.getJSONArray("cards")
                    val actual=result.cards.mapNotNull { it.card?.toString() }.sorted()
                    assertEquals(List(expected.length()) { expected.getString(it) }.sorted(),actual)
                } finally { bitmap.recycle() }
            }
        }
    }
}

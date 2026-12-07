package com.solitairevision.vision

import android.graphics.BitmapFactory
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.solitairevision.capture.FrameProcessor
import com.solitairevision.debug.*
import com.solitairevision.persistence.SettingsStore
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.opencv.android.OpenCVLoader
import org.json.JSONArray

@RunWith(AndroidJUnit4::class)
class PipelineTimingTest {
    @Test fun cachedAndUncachedRecognitionAgreeOnEveryReviewedBoard() {
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        assertTrue(OpenCVLoader.initLocal())
        val assets=instrumentation.context.assets
        val cases=assets.open("cases.json").bufferedReader().use { JSONArray(it.readText()) }
        TemplateBank(cacheMatches=true).use { cached -> TemplateBank(cacheMatches=false).use { reference ->
            cached.load(instrumentation.targetContext.assets); reference.load(instrumentation.targetContext.assets)
            val fast=BoardParser(CardClassifier(cached)); val slow=BoardParser(CardClassifier(reference))
            for(i in 0 until cases.length()) {
                val case=cases.getJSONObject(i)
                val settings=SettingsStore.decode(case.getJSONObject("settings"))
                val frame=assets.open(case.getString("image")).use { BitmapFactory.decodeStream(it) }
                try {
                    val expected=slow.parse(frame,settings.geometry,settings.threshold)
                    repeat(2) {
                        val actual=fast.parse(frame,settings.geometry,settings.threshold)
                        assertEquals(expected.cards,actual.cards)
                        assertEquals(expected.errors,actual.errors)
                        assertEquals(expected.observation?.state,actual.observation?.state)
                    }
                } finally { frame.recycle() }
            }
            val sample=android.graphics.Bitmap.createBitmap(32,48,android.graphics.Bitmap.Config.ARGB_8888)
            try {
                sample.eraseColor(android.graphics.Color.WHITE)
                cached.match(sample,"slot_")
                sample.setPixel(4,4,android.graphics.Color.RED)
                assertEquals(reference.match(sample,"slot_"),cached.match(sample,"slot_"))
                cached.add("slot_extra",sample); reference.add("slot_extra",sample)
                assertEquals(reference.match(sample,"slot_"),cached.match(sample,"slot_"))
            } finally { sample.recycle() }
        } }
    }
    @Test fun realBoardPipelineMeasuresStagesAndReusesUnchangedAdvice() {
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        assertTrue(OpenCVLoader.initLocal())
        val settings=instrumentation.targetContext.assets.open("target_profile.json").bufferedReader().use {
            SettingsStore.decode(JSONObject(it.readText())).copy(recordSessions=false)
        }
        val frame=instrumentation.context.assets.open("phone-empty-column.png").use { BitmapFactory.decodeStream(it) }
        val oldVisible=AssistantRuntime.uiVisible
        try { FrameProcessor(instrumentation.targetContext).use { processor ->
            AssistantRuntime.uiVisible=false
            AssistantRuntime.paused.value=false
            AssistantRuntime.captureVisible.value=true
            AssistantRuntime.reset=true
            AssistantRuntime.debug.value=DebugSnapshot()
            processor.process(frame,settings)
            assertNull(AssistantRuntime.debug.value.timing)
            processor.process(frame,settings)
            assertNull(AssistantRuntime.debug.value.timing)
            processor.process(frame,settings)
            val initial=AssistantRuntime.debug.value
            assertNotNull(initial.recommendation)
            assertNotNull(initial.timing)
            assertFalse(initial.timing!!.preview)
            assertNotNull(initial.timing!!.observedChangeToAdviceMs)
            // A rejected frame used to latch parsed=true forever, even after
            // the problem disappeared, unless the user tapped Rescan again.
            AssistantRuntime.rescan=true
            processor.process(frame,settings.copy(threshold=1f))
            assertTrue(AssistantRuntime.debug.value.status.startsWith("RESCAN"))
            assertNull(AssistantRuntime.debug.value.recommendation)
            processor.process(frame,settings)
            assertNull(AssistantRuntime.debug.value.recommendation) // retry is throttled
            android.os.SystemClock.sleep(1600)
            processor.process(frame,settings)
            assertEquals(initial.recommendation,AssistantRuntime.debug.value.recommendation)
            repeat(5) {
                AssistantRuntime.rescan=true
                processor.process(frame,settings,manualPreview=true)
                val debug=AssistantRuntime.debug.value
                assertEquals(initial.recommendation,debug.recommendation)
                assertTrue(debug.timing!!.reusedPlan)
                assertTrue(debug.timing!!.preview)
                assertNull(debug.timing!!.observedChangeToAdviceMs)
                val t=debug.timing!!
                assertTrue(t.processingMs>=t.frameChecksMs+t.recognitionMs+t.trackingMs+t.solverMs)
            }
        } } finally {
            frame.recycle(); AssistantRuntime.uiVisible=oldVisible
            AssistantRuntime.reset=true; AssistantRuntime.debug.value=DebugSnapshot()
        }
    }
}

package com.solitairevision.vision

import android.graphics.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.solitairevision.domain.*
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.opencv.android.OpenCVLoader

@RunWith(AndroidJUnit4::class)
class VisionTest {
    @Before fun nativeLibrary() { assertTrue(OpenCVLoader.initLocal()) }
    @Test fun missingTemplatesFailClosed() {
        val frame=Bitmap.createBitmap(400,800,Bitmap.Config.ARGB_8888)
        TemplateBank().use { bank ->
            val result=BoardParser(CardClassifier(bank)).parse(frame,BoardGeometry(calibrated=true))
            assertFalse(result.safe)
            assertTrue(result.errors.any { it.contains("Missing templates") })
        }
        frame.recycle()
    }
    @Test fun exactSyntheticCardRecognized() {
        val bitmap=Bitmap.createBitmap(200,280,Bitmap.Config.ARGB_8888)
        val canvas=Canvas(bitmap); canvas.drawColor(android.graphics.Color.WHITE)
        val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply { color=android.graphics.Color.RED; textSize=36f; typeface=Typeface.DEFAULT_BOLD }
        canvas.drawText("6",8f,42f,paint); canvas.drawText("♥",8f,80f,paint)
        val geometry=BoardGeometry()
        TemplateBank().use { bank ->
            val r=crop(bitmap,geometry.rank); val s=crop(bitmap,geometry.suit)
            bank.add("rank_6",r); bank.add("suit_hearts",s); r.recycle(); s.recycle()
            val result=CardClassifier(bank).classify(bitmap,Rect(0,0,200,280),geometry,"synthetic")
            assertEquals(Card(Rank.SIX,Suit.HEARTS),result.card)
            assertTrue(result.confidence>=.99f)
        }
        bitmap.recycle()
    }
    @Test fun blackCaptureRequiresRepeatedFrames() {
        val bitmap=Bitmap.createBitmap(200,400,Bitmap.Config.ARGB_8888)
        val validator=FrameValidator()
        assertFalse(validator.blocked(bitmap)); assertFalse(validator.blocked(bitmap)); assertTrue(validator.blocked(bitmap))
        bitmap.eraseColor(android.graphics.Color.GREEN)
        assertFalse(validator.blocked(bitmap)); bitmap.recycle()
    }
    @Test fun normalizedCoordinatesScale() {
        val rect=NormalizedRect(.1f,.2f,.3f,.4f)
        assertEquals(Rect(100,400,300,800),rect.pixels(1000,2000))
    }
}

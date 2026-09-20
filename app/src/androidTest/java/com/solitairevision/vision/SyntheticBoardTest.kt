package com.solitairevision.vision

import android.graphics.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.solitairevision.domain.*
import com.solitairevision.solver.MoveAdvisor
import com.solitairevision.persistence.*
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.opencv.android.OpenCVLoader

@RunWith(AndroidJUnit4::class)
class SyntheticBoardTest {
    @Before fun nativeLibrary() { assertTrue(OpenCVLoader.initLocal()) }
    private fun card(rank: Rank,suit: Suit): Bitmap {
        val bitmap=Bitmap.createBitmap(120,168,Bitmap.Config.ARGB_8888)
        val canvas=Canvas(bitmap); canvas.drawColor(android.graphics.Color.WHITE)
        val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply { color=if(suit.color==com.solitairevision.domain.Color.RED) android.graphics.Color.RED else android.graphics.Color.BLACK; textSize=22f; typeface=Typeface.DEFAULT_BOLD }
        canvas.drawText(rank.label,5f,26f,paint); canvas.drawText(suit.symbol,5f,49f,paint)
        return bitmap
    }
    private fun slot(back: Boolean): Bitmap {
        val bitmap=Bitmap.createBitmap(120,168,Bitmap.Config.ARGB_8888)
        val canvas=Canvas(bitmap); canvas.drawColor(if(back) android.graphics.Color.BLUE else android.graphics.Color.rgb(10,80,40))
        val paint=Paint().apply { color=android.graphics.Color.WHITE; strokeWidth=4f }
        if(back) for(x in 10..110 step 20) canvas.drawLine(x.toFloat(),8f,x.toFloat(),160f,paint)
        else { canvas.drawLine(10f,10f,110f,158f,paint); canvas.drawLine(110f,10f,10f,158f,paint) }
        return bitmap
    }
    @Test fun fullSyntheticBoardParsesAndRecommendsAce() {
        val geometry=BoardGeometry(board=NormalizedRect(0f,0f,1f,1f),
            stock=NormalizedRect(.02f,.02f,.14f,.132f),waste=NormalizedRect(.16f,.02f,.28f,.132f),
            foundations=List(4) { NormalizedRect(.44f+it*.14f,.02f,.56f+it*.14f,.132f) },
            tableau=List(7) { NormalizedRect(.02f+it*.14f,.30f,.14f+it*.14f,.98f) },calibrated=true,frameAspect=1000f/1500)
        val frame=Bitmap.createBitmap(1000,1500,Bitmap.Config.ARGB_8888)
        val canvas=Canvas(frame); canvas.drawColor(android.graphics.Color.rgb(10,80,40))
        val empty=slot(false); val back=slot(true)
        TemplateBank().use { bank ->
            Rank.entries.forEach { rank -> val sample=card(rank,Suit.SPADES); val symbol=crop(sample,geometry.rank); bank.add("rank_${rank.label}",symbol);symbol.recycle();sample.recycle() }
            Suit.entries.forEach { suit -> val sample=card(Rank.ACE,suit); val symbol=crop(sample,geometry.suit); bank.add("suit_${suit.name.lowercase()}",symbol);symbol.recycle();sample.recycle() }
            bank.add("slot_empty",empty); bank.add("slot_back",back)
            (listOf(geometry.waste)+geometry.foundations+geometry.tableau).forEach { rect ->
                val p=rect.pixels(frame.width,frame.height); canvas.drawBitmap(empty,p.left.toFloat(),p.top.toFloat(),null)
            }
            val stock=geometry.stock.pixels(1000,1500); canvas.drawBitmap(back,stock.left.toFloat(),stock.top.toFloat(),null)
            val ace=card(Rank.ACE,Suit.SPADES); val column=geometry.tableau[0].pixels(1000,1500)
            canvas.drawBitmap(ace,column.left.toFloat(),column.top.toFloat(),null);ace.recycle()
            val result=BoardParser(CardClassifier(bank)).parse(frame,geometry)
            assertTrue(result.errors.joinToString("; "),result.safe)
            assertEquals(Card(Rank.ACE,Suit.SPADES),result.observation!!.state.tableau[0].top)
            assertEquals(51,result.observation.state.stock.remaining.size)
            assertEquals(MoveType.TABLEAU_TO_FOUNDATION,MoveAdvisor().advise(result.observation.state).move.type)
            assertFalse(frame.isRecycled)
            // A second board exercises overlapped back strips and a move that reveals one.
            val parent=card(Rank.EIGHT,Suit.HEARTS);canvas.drawBitmap(parent,column.left.toFloat(),column.top.toFloat(),null);parent.recycle()
            val second=geometry.tableau[1].pixels(1000,1500)
            canvas.drawBitmap(back,second.left.toFloat(),second.top.toFloat(),null)
            val child=card(Rank.SEVEN,Suit.SPADES);canvas.drawBitmap(child,second.left.toFloat(),second.top+24f,null);child.recycle()
            val strip=Bitmap.createBitmap(back,0,0,120,24);bank.add("slot_back__strip",strip);strip.recycle()
            val stacked=BoardParser(CardClassifier(bank)).parse(frame,geometry)
            assertTrue(stacked.errors.joinToString("; "),stacked.safe)
            assertEquals(1,stacked.observation!!.state.tableau[1].faceDownCount)
            assertEquals(Move(MoveType.TABLEAU_TO_TABLEAU,1,0,0),MoveAdvisor().advise(stacked.observation.state).move)
        }
        frame.recycle();empty.recycle();back.recycle()
    }
    @Test fun persistenceRoundTripPreservesCalibrationAndRules() {
        val settings=AppSettings(geometry=BoardGeometry(calibrated=true,frameAspect=.45f),rules=GameRules(3,2),scanHz=3,overlayX=42,overlayY=66)
        assertEquals(settings,SettingsStore.decode(SettingsStore.encode(settings)))
    }
}

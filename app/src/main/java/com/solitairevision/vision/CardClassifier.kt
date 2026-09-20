package com.solitairevision.vision

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Rect
import com.solitairevision.domain.*
import org.opencv.android.Utils
import org.opencv.core.*
import org.opencv.imgproc.Imgproc

data class SymbolMatch(val label: String?, val confidence: Float)
class TemplateBank : AutoCloseable {
    private val images=linkedMapOf<String,Mat>()
    val labels get() = images.keys.toSet()
    fun add(label: String, bitmap: Bitmap) { images.put(label,normalized(bitmap))?.release() }
    fun load(assets: AssetManager) {
        assets.list("card_templates").orEmpty().filter { it.endsWith(".png") }.sorted().forEach { name ->
            assets.open("card_templates/$name").use { input -> BitmapFactory.decodeStream(input)?.let { add(name.removeSuffix(".png"),it); it.recycle() } }
        }
    }
    fun match(bitmap: Bitmap, prefix: String): SymbolMatch {
        val query=normalized(bitmap); val result=Mat()
        return try {
            val candidates=images.filterKeys { it.startsWith(prefix) }.map { (label,template) ->
                Imgproc.matchTemplate(query,template,result,Imgproc.TM_CCOEFF_NORMED)
                label to (result.get(0,0)?.firstOrNull()?.takeIf { it.isFinite() }?.toFloat() ?: 0f)
            }.sortedByDescending { it.second }
            val best=candidates.firstOrNull() ?: return SymbolMatch(null,0f)
            val runner=candidates.firstOrNull { it.first.substringBefore("__") != best.first.substringBefore("__") }?.second ?: 0f
            // Ambiguous ranks/suits never pass, even if both correlations are high.
            SymbolMatch(best.first.substringBefore("__"),(if(best.second-runner<.04f) best.second.coerceAtMost(.79f) else best.second).coerceIn(0f,1f))
        } finally { query.release(); result.release() }
    }
    override fun close() { images.values.forEach { it.release() }; images.clear() }
    companion object {
        fun normalized(bitmap: Bitmap): Mat {
            val rgba=Mat(); val gray=Mat(); val resized=Mat(); val binary=Mat()
            try {
                Utils.bitmapToMat(bitmap,rgba); Imgproc.cvtColor(rgba,gray,Imgproc.COLOR_RGBA2GRAY)
                Imgproc.resize(gray,resized,Size(32.0,48.0),0.0,0.0,Imgproc.INTER_AREA)
                Imgproc.threshold(resized,binary,0.0,255.0,Imgproc.THRESH_BINARY or Imgproc.THRESH_OTSU)
                return binary
            } finally { rgba.release(); gray.release(); resized.release() }
        }
    }
}
class RankClassifier(private val bank: TemplateBank) { fun classify(bitmap: Bitmap)=bank.match(bitmap,"rank_") }
class SuitClassifier(private val bank: TemplateBank) { fun classify(bitmap: Bitmap)=bank.match(bitmap,"suit_") }
class CardClassifier(private val bank: TemplateBank) {
    val missing: List<String> get() = (Rank.entries.map { "rank_${it.label}" } + Suit.entries.map { "suit_${it.name.lowercase()}" } + listOf("slot_empty","slot_back"))
        .filter { expected -> bank.labels.none { it.substringBefore("__")==expected } }
    fun slot(bitmap: Bitmap)=bank.match(bitmap,"slot_")
    fun classify(frame: Bitmap, rect: Rect, geometry: BoardGeometry, label: String): DetectedCard {
        if(rect.left<0 || rect.top<0 || rect.right>frame.width || rect.bottom>frame.height || rect.width()<8 || rect.height()<8) return DetectedCard(null,0f,rect,label)
        val card=copyRegion(frame,rect)
        val rankBitmap=crop(card,geometry.rank); val suitBitmap=crop(card,geometry.suit)
        return try {
            val rank=RankClassifier(bank).classify(rankBitmap); val suit=SuitClassifier(bank).classify(suitBitmap)
            val r=Rank.entries.find { "rank_${it.label}"==rank.label }; val s=Suit.entries.find { "suit_${it.name.lowercase()}"==suit.label }
            var confidence=minOf(rank.confidence,suit.confidence)
            if(s!=null) {
                var red=0; var dark=0
                for(y in 0 until suitBitmap.height) for(x in 0 until suitBitmap.width) {
                    val p=suitBitmap.getPixel(x,y)
                    if(Color.red(p)>Color.green(p)*1.35 && Color.red(p)>Color.blue(p)*1.35 && Color.red(p)>70) red++
                    if(Color.red(p)<100 && Color.green(p)<100 && Color.blue(p)<100) dark++
                }
                if((s.color==com.solitairevision.domain.Color.RED && red<3) || (s.color==com.solitairevision.domain.Color.BLACK && (dark<3 || red>dark))) confidence=0f
            }
            DetectedCard(if(r!=null && s!=null) Card(r,s) else null,confidence,rect,label)
        } finally { rankBitmap.recycle(); suitBitmap.recycle(); card.recycle() }
    }
}
fun crop(bitmap: Bitmap, rect: NormalizedRect): Bitmap {
    val p=rect.pixels(bitmap.width,bitmap.height)
    return copyRegion(bitmap,p)
}
fun copyRegion(bitmap: Bitmap,rect: Rect): Bitmap {
    val result=Bitmap.createBitmap(bitmap,rect.left,rect.top,rect.width().coerceAtLeast(1),rect.height().coerceAtLeast(1))
    return if(result===bitmap) bitmap.copy(Bitmap.Config.ARGB_8888,false) else result
}

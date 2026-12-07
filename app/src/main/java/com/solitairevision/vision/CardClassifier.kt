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
import kotlin.math.roundToInt

data class SymbolMatch(val label: String?, val confidence: Float)
class TemplateBank(private val cacheMatches: Boolean = true) : AutoCloseable {
    private val images=linkedMapOf<String,Mat>()
    private val histograms=linkedMapOf<String,FloatArray>()
    private data class MatchKey(val prefix: String,val width: Int,val height: Int,val hash: Int)
    private data class CachedMatch(val pixels: IntArray,val match: SymbolMatch)
    private val matches=java.util.LinkedHashMap<MatchKey,CachedMatch>(64,.75f,true)
    private var cachedPixels=0
    private fun clearMatches() { matches.clear(); cachedPixels=0 }
    val labels get() = images.keys.toSet()
    fun add(label: String, bitmap: Bitmap) {
        clearMatches()
        images.put(label,normalized(bitmap,label.startsWith("rank_") || label.startsWith("suit_")))?.release()
        if(label.startsWith("slot_")) histograms[label]=histogram(bitmap)
    }
    fun load(assets: AssetManager) {
        assets.list("card_templates").orEmpty().filter { it.endsWith(".png") }.sorted().forEach { name ->
            assets.open("card_templates/$name").use { input -> BitmapFactory.decodeStream(input)?.let { add(name.removeSuffix(".png"),it); it.recycle() } }
        }
    }
    fun match(bitmap: Bitmap, prefix: String): SymbolMatch {
        // Exact input equality, including color, is required. Hash collisions never
        // reuse a recognition result. Bound retained pixels to 4 MiB plus overhead.
        val pixels=if(cacheMatches && bitmap.width.toLong()*bitmap.height<=128_000)
            IntArray(bitmap.width*bitmap.height).also { bitmap.getPixels(it,0,bitmap.width,0,0,bitmap.width,bitmap.height) } else null
        val key=pixels?.let { MatchKey(prefix,bitmap.width,bitmap.height,it.contentHashCode()) }
        if(key!=null) matches[key]?.let { if(it.pixels.contentEquals(pixels!!)) return it.match }
        val match=matchUncached(bitmap,prefix)
        if(key!=null) {
            matches.put(key,CachedMatch(pixels,match))?.let { cachedPixels-=it.pixels.size }
            cachedPixels+=pixels.size
            // A board checks several vertical alignments for every card; 128
            // entries evicts early symbols before the next frame can reuse them.
            while(matches.size>1_024 || cachedPixels>1_000_000) {
                val iterator=matches.entries.iterator(); cachedPixels-=iterator.next().value.pixels.size; iterator.remove()
            }
        }
        return match
    }
    private fun matchUncached(bitmap: Bitmap,prefix: String): SymbolMatch {
        val query=normalized(bitmap,prefix!="slot_"); val result=Mat()
        val colorHistogram=if(prefix=="slot_") histogram(bitmap) else null
        return try {
            val candidates=images.filterKeys { it.startsWith(prefix) }.map { (label,template) ->
                Imgproc.matchTemplate(query,template,result,Imgproc.TM_CCOEFF_NORMED)
                val correlation=result.get(0,0)?.firstOrNull()?.takeIf { it.isFinite() }?.toFloat() ?: 0f
                val score=if(colorHistogram!=null) {
                    // Position-independent color agreement handles decorative back strips.
                    // A structural correlation floor still rejects unrelated flat color fields.
                    if(correlation<=.30f) 0f else histograms[label]!!.indices.sumOf { i -> kotlin.math.sqrt((colorHistogram[i]*histograms[label]!![i]).toDouble()) }.toFloat()
                } else correlation
                label to score
            }.sortedByDescending { it.second }
            val best=candidates.firstOrNull() ?: return SymbolMatch(null,0f)
            val runner=candidates.firstOrNull { it.first.substringBefore("__") != best.first.substringBefore("__") }?.second ?: 0f
            // Ambiguous ranks/suits never pass, even if both correlations are high.
            SymbolMatch(best.first.substringBefore("__"),(if(best.second-runner<.04f) best.second.coerceAtMost(.79f) else best.second).coerceIn(0f,1f))
        } finally { query.release(); result.release() }
    }
    override fun close() { images.values.forEach { it.release() }; images.clear(); histograms.clear(); clearMatches() }
    companion object {
        private fun histogram(bitmap: Bitmap): FloatArray {
            val counts=FloatArray(64)
            val pixels=IntArray(bitmap.width*bitmap.height)
            bitmap.getPixels(pixels,0,bitmap.width,0,0,bitmap.width,bitmap.height)
            for(p in pixels) counts[(Color.red(p)/64)*16+(Color.green(p)/64)*4+Color.blue(p)/64]++
            for(i in counts.indices) counts[i]/=pixels.size.toFloat()
            return counts
        }
        fun normalized(bitmap: Bitmap,symbol: Boolean = false): Mat {
            val rgba=Mat(); val gray=Mat(); val resized=Mat(); val binary=Mat()
            try {
                Utils.bitmapToMat(bitmap,rgba); Imgproc.cvtColor(rgba,gray,Imgproc.COLOR_RGBA2GRAY)
                if(symbol) {
                    val ink=Mat(); val points=Mat(); val contrast=Mat(); val padded=Mat()
                    try {
                        Imgproc.threshold(gray,ink,0.0,255.0,Imgproc.THRESH_BINARY_INV or Imgproc.THRESH_OTSU)
                        Core.findNonZero(ink,points)
                        if(!points.empty()) {
                            val bounds=Imgproc.boundingRect(points)
                            Core.normalize(gray,contrast,0.0,255.0,Core.NORM_MINMAX)
                            val content=contrast.submat(bounds)
                            val pad=(maxOf(bounds.width,bounds.height)*.12f).roundToInt().coerceAtLeast(1)
                            try { Core.copyMakeBorder(content,padded,pad,pad,pad,pad,Core.BORDER_CONSTANT,Scalar(255.0)) } finally { content.release() }
                            Imgproc.resize(padded,resized,Size(32.0,48.0),0.0,0.0,Imgproc.INTER_LINEAR)
                        } else Imgproc.resize(gray,resized,Size(32.0,48.0))
                        // Keep antialiased grayscale strokes: hard binary resizing amplifies JPEG shifts.
                        Imgproc.GaussianBlur(resized,binary,Size(3.0,3.0),.7)
                        return binary
                    } finally { ink.release(); points.release(); contrast.release(); padded.release() }
                }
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
                // Read the crop once instead of crossing Bitmap's native boundary
                // for each pixel. Keep the color checks and thresholds identical.
                val suitPixels=IntArray(suitBitmap.width*suitBitmap.height)
                suitBitmap.getPixels(suitPixels,0,suitBitmap.width,0,0,suitBitmap.width,suitBitmap.height)
                for(p in suitPixels) {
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

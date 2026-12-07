package com.solitairevision.capture

import com.solitairevision.vision.BoardGeometry
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

/** Only calibrated card regions can affect recognition. Include a two-pixel
 * guard around each region for the downsampling filter and card borders. */
internal class BoardStability(geometry: BoardGeometry) {
    private val mask=BooleanArray(128*192)
    init {
        for((_,r) in geometry.regions()) {
            val left=(floor(r.left*128).toInt()-2).coerceAtLeast(0)
            val right=(ceil(r.right*128).toInt()+2).coerceAtMost(128)
            val top=(floor(r.top*192).toInt()-2).coerceAtLeast(0)
            val bottom=(ceil(r.bottom*192).toInt()+2).coerceAtMost(192)
            for(y in top until bottom) for(x in left until right) mask[y*128+x]=true
        }
    }
    fun changed(current: IntArray, previous: IntArray): Boolean {
        require(current.size==mask.size && previous.size==mask.size)
        var different=0
        for(i in current.indices) if(mask[i]) {
            val a=current[i]; val b=previous[i]
            val difference=abs((a shr 16 and 255)-(b shr 16 and 255))+
                abs((a shr 8 and 255)-(b shr 8 and 255))+abs((a and 255)-(b and 255))
            if(difference>20 && ++different>=2) return true
        }
        return false
    }
}

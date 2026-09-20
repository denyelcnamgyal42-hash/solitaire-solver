package com.solitairevision.vision

import android.graphics.Bitmap
import android.graphics.Rect
import org.opencv.android.Utils
import org.opencv.core.*
import org.opencv.imgproc.Imgproc

class CardDetector {
    // Horizontal card borders, including the exposed narrow strips of overlapped cards.
    fun tops(frame: Bitmap, column: Rect): List<Int> {
        val bitmap=Bitmap.createBitmap(frame,column.left,column.top,column.width(),column.height())
        val rgba=Mat(); val gray=Mat(); val edges=Mat()
        try {
            Utils.bitmapToMat(bitmap,rgba); Imgproc.cvtColor(rgba,gray,Imgproc.COLOR_RGBA2GRAY); Imgproc.Canny(gray,edges,60.0,150.0)
            val rows=mutableListOf<Int>(); val bytes=ByteArray(edges.cols())
            for(y in 0 until edges.rows()) {
                edges.get(y,0,bytes)
                val count=(edges.cols()/8 until edges.cols()*7/8).count { bytes[it].toInt()!=0 }
                if(count>edges.cols()*.50 && (rows.isEmpty() || y-rows.last()>edges.cols()*.09)) rows.add(y)
            }
            return rows.map { it+column.top }
        } finally { bitmap.recycle(); rgba.release(); gray.release(); edges.release() }
    }
}

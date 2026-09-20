package com.solitairevision.vision

import android.graphics.Bitmap
import org.opencv.android.Utils
import org.opencv.core.*
import org.opencv.imgproc.Imgproc

class BoardDetector {
    // Largest saturated region proposes a crop. User must verify it before analysis.
    fun detect(frame: Bitmap): NormalizedRect? {
        val rgba=Mat(); val rgb=Mat(); val hsv=Mat(); val mask=Mat(); val hierarchy=Mat()
        val contours=mutableListOf<MatOfPoint>()
        return try {
            Utils.bitmapToMat(frame,rgba); Imgproc.cvtColor(rgba,rgb,Imgproc.COLOR_RGBA2RGB); Imgproc.cvtColor(rgb,hsv,Imgproc.COLOR_RGB2HSV)
            Core.inRange(hsv,Scalar(0.0,65.0,25.0),Scalar(180.0,255.0,245.0),mask)
            Imgproc.findContours(mask,contours,hierarchy,Imgproc.RETR_EXTERNAL,Imgproc.CHAIN_APPROX_SIMPLE)
            val rect=contours.maxByOrNull { Imgproc.contourArea(it) }?.let { Imgproc.boundingRect(it) }
            rect?.takeIf { it.area()>frame.width*frame.height*.25 }?.let {
                NormalizedRect(it.x.toFloat()/frame.width,it.y.toFloat()/frame.height,(it.x+it.width).toFloat()/frame.width,(it.y+it.height).toFloat()/frame.height)
            }
        } finally { contours.forEach { it.release() }; listOf(rgba,rgb,hsv,mask,hierarchy).forEach { it.release() } }
    }
}

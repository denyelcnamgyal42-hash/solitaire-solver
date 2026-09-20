package com.solitairevision.vision

import android.graphics.Rect
import com.solitairevision.domain.*

enum class VisionConfidence { HIGH, MEDIUM, UNSAFE;
    companion object { fun of(value: Float) = if(value >= .92f) HIGH else if(value >= .80f) MEDIUM else UNSAFE }
}
data class DetectedCard(val card: Card?, val confidence: Float, val roi: Rect, val label: String)
data class VisionResult(val observation: ObservedGameState?, val cards: List<DetectedCard>, val board: Rect, val errors: List<String>) {
    val safe get() = observation != null && errors.isEmpty()
}

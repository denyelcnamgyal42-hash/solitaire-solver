package com.solitairevision.vision

import android.graphics.Rect
import kotlin.math.roundToInt

data class NormalizedRect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    init { require(left >= 0 && top >= 0 && right <= 1 && bottom <= 1 && right > left && bottom > top) }
    fun pixels(width: Int, height: Int): Rect = Rect((left*width).roundToInt(),(top*height).roundToInt(),(right*width).roundToInt().coerceAtMost(width),(bottom*height).roundToInt().coerceAtMost(height))
    fun inside(parent: NormalizedRect) = NormalizedRect(parent.left + left*(parent.right-parent.left), parent.top + top*(parent.bottom-parent.top),
        parent.left + right*(parent.right-parent.left), parent.top + bottom*(parent.bottom-parent.top))
}
data class BoardGeometry(
    val board: NormalizedRect = NormalizedRect(0f,.08f,1f,.94f),
    val tableau: List<NormalizedRect> = List(7) { NormalizedRect(.02f + it*.14f,.27f,.14f+it*.14f,.98f) },
    val stock: NormalizedRect = NormalizedRect(.02f,.02f,.14f,.21f),
    val waste: NormalizedRect = NormalizedRect(.16f,.02f,.28f,.21f),
    val foundations: List<NormalizedRect> = List(4) { NormalizedRect(.44f+it*.14f,.02f,.56f+it*.14f,.21f) },
    val rank: NormalizedRect = NormalizedRect(.03f,.025f,.29f,.17f),
    val suit: NormalizedRect = NormalizedRect(.03f,.18f,.27f,.31f),
    val cardAspect: Float = 1.4f,
    val calibrated: Boolean = false,
    val frameAspect: Float = 0f,
    val hiddenStepRatio: Float? = null,
    val faceUpStepRatio: Float? = null
) {
    init { require(tableau.size == 7 && foundations.size == 4); require(cardAspect in 1f..2f) }
    fun regions() = listOf("stock" to stock, "waste" to waste) + foundations.mapIndexed { i,r -> "foundation ${i+1}" to r } + tableau.mapIndexed { i,r -> "column ${i+1}" to r }
}

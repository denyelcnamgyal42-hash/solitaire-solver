package com.solitairevision.vision

import android.graphics.Bitmap
import android.graphics.Color

class FrameValidator {
    private var blackFrames = 0
    fun blocked(bitmap: Bitmap): Boolean {
        var lit = 0
        var count = 0
        // Ignore system bars. A compact overlay cannot make a black board valid.
        for(y in bitmap.height/8 until bitmap.height*7/8 step (bitmap.height/50).coerceAtLeast(1))
            for(x in bitmap.width/10 until bitmap.width*9/10 step (bitmap.width/40).coerceAtLeast(1)) {
                val p=bitmap.getPixel(x,y); count++
                if(Color.red(p)>18 || Color.green(p)>18 || Color.blue(p)>18) lit++
            }
        blackFrames = if(lit < count*.015) blackFrames+1 else 0
        return blackFrames >= 3
    }
}

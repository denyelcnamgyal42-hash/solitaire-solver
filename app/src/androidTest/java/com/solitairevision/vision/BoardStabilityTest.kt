package com.solitairevision.vision

import com.solitairevision.capture.BoardStability
import org.junit.Assert.*
import org.junit.Test

class BoardStabilityTest {
    private val region=NormalizedRect(.25f,.25f,.75f,.75f)
    private val geometry=BoardGeometry(tableau=List(7) { region },stock=region,waste=region,foundations=List(4) { region })
    @Test fun decorativeChangesDoNotResetButCardChangesDo() {
        val detector=BoardStability(geometry)
        val before=IntArray(128*192)
        val after=before.copyOf()
        after[0]=0xffffff; after[1]=0xffffff
        assertFalse(detector.changed(after,before))
        after[96*128+64]=0xffffff
        assertFalse(detector.changed(after,before)) // original two-pixel requirement
        after[96*128+65]=0xffffff
        assertTrue(detector.changed(after,before))
    }
    @Test fun guardAndEveryRegionRemainSensitive() {
        val detector=BoardStability(geometry)
        val before=IntArray(128*192); val after=before.copyOf()
        after[47*128+31]=0xffffff; after[47*128+32]=0xffffff
        assertTrue(detector.changed(after,before))
        val full=BoardGeometry()
        for((_,r) in full.regions()) {
            val changed=before.copyOf()
            val x=((r.left+r.right)*64).toInt(); val y=((r.top+r.bottom)*96).toInt()
            changed[y*128+x]=0xffffff; changed[y*128+x+1]=0xffffff
            assertTrue(BoardStability(full).changed(changed,before))
        }
    }
}

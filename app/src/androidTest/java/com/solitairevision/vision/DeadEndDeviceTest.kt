package com.solitairevision.vision

import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.solitairevision.debug.ReplayCodec
import com.solitairevision.domain.MoveType
import com.solitairevision.solver.MoveAdvisor
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DeadEndDeviceTest {
    @Test fun recordedPositionStopsWithoutMoreDrawsOnAndroid() {
        val stateJson=InstrumentationRegistry.getInstrumentation().context.assets.open("review/position-60.json")
            .bufferedReader().use { it.readText() }
        val record=ReplayCodec.decode("""{"timestamp":0,"state":$stateJson,"rules":{},"searchDepth":5,"threshold":0.92,
            "recommendation":{"move":{"type":"NO_SAFE_MOVE"},"visionConfidence":1.0,"solverConfidence":0.0,"reasonCode":"NO_PROGRESS"},
            "playerMoveConfirmed":false,"advisorVersion":2}""")
        val start=SystemClock.elapsedRealtime()
        val advice=MoveAdvisor(record.rules).advise(record.state)
        val elapsed=SystemClock.elapsedRealtime()-start
        assertEquals(MoveType.DEAD_END,advice.move.type)
        assertEquals(5088,advice.exhaustedStates)
        println("Dead-end check: ${advice.exhaustedStates} configurations in $elapsed ms")
        // Wall-clock speed depends on the host/emulator. Core tests enforce
        // deterministic state/transition limits; report device speed separately.
    }
}

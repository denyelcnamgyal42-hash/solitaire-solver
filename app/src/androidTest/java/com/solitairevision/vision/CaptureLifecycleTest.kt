package com.solitairevision.vision

import android.content.Intent
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.*
import com.solitairevision.capture.ScreenCaptureService
import com.solitairevision.debug.AssistantRuntime
import com.solitairevision.ui.MainActivity
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Exercises only this app and Android's consent UI. Never interacts with a game. */
@RunWith(AndroidJUnit4::class)
class CaptureLifecycleTest {
    private fun awaitCondition(predicate: ()->Boolean) {
        val end=SystemClock.elapsedRealtime()+15000
        while(!predicate() && SystemClock.elapsedRealtime()<end) SystemClock.sleep(100)
        assertTrue("Timed out waiting for capture lifecycle",predicate())
    }
    @Test fun consentCaptureBackgroundPauseAndStop() {
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val context=instrumentation.targetContext
        val device=UiDevice.getInstance(instrumentation)
        device.executeShellCommand("appops set com.solitairevision SYSTEM_ALERT_WINDOW allow")
        device.executeShellCommand("pm grant com.solitairevision android.permission.POST_NOTIFICATIONS")
        context.startActivity(Intent(context,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        try {
            assertTrue(device.wait(Until.hasObject(By.text("Start Assistant")),10000))
            device.findObject(By.text("Start Assistant")).click()
            assertTrue(device.wait(Until.hasObject(By.text("A single app")),10000))
            device.findObject(By.text("A single app")).click()
            device.wait(Until.findObject(By.text("Entire screen")),5000).click()
            device.wait(Until.findObject(By.text("Start")),5000).click()
            awaitCondition { AssistantRuntime.running.value }
            device.pressHome()
            AssistantRuntime.capturePreview=true
            awaitCondition { AssistantRuntime.preview.value!=null }
            assertTrue(AssistantRuntime.preview.value!!.width>0)
            assertTrue(device.wait(Until.hasObject(By.text("Pause")),5000))
            device.findObject(By.text("Pause")).click()
            awaitCondition { AssistantRuntime.paused.value }
            device.wait(Until.findObject(By.text("Resume")),5000).click()
            awaitCondition { !AssistantRuntime.paused.value }
            assertTrue(AssistantRuntime.running.value)
        } finally {
            context.stopService(Intent(context,ScreenCaptureService::class.java))
            awaitCondition { !AssistantRuntime.running.value }
        }
    }
}

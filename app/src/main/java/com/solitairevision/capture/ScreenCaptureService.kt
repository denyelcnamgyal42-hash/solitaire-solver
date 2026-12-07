package com.solitairevision.capture

import android.app.*
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.*
import android.view.WindowManager
import com.solitairevision.debug.*
import com.solitairevision.persistence.*
import com.solitairevision.ui.MainActivity
import kotlinx.coroutines.*
import org.opencv.android.OpenCVLoader
import java.util.concurrent.atomic.AtomicBoolean
import com.solitairevision.overlay.AssistantOverlay

class ScreenCaptureService: Service() {
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Default)
    private val captureThread=HandlerThread("screen-capture")
    private lateinit var handler: Handler
    private var projection: MediaProjection?=null
    private var display: VirtualDisplay?=null
    private var reader: ImageReader?=null
    private var processor: FrameProcessor?=null
    private var overlay: AssistantOverlay?=null
    @Volatile private var settings=AppSettings()
    private val busy=AtomicBoolean(false)
    private var lastFrame=0L
    @Volatile private var closing=false
    private val callback=object: MediaProjection.Callback() {
        override fun onStop() { stopSelf() }
        override fun onCapturedContentResize(width: Int,height: Int) {
            if(width>0 && height>0 && !closing && display!=null && (reader?.width!=width || reader?.height!=height)) {
                display?.surface=null; reader?.close(); reader=createReader(width,height)
                display?.resize(width,height,resources.displayMetrics.densityDpi); display?.surface=reader?.surface
                AssistantRuntime.rescan=true
            }
        }
        override fun onCapturedContentVisibilityChanged(isVisible: Boolean) {
            AssistantRuntime.captureVisible.value=isVisible
            if(!isVisible) AssistantRuntime.debug.value=DebugSnapshot("Selected application is not visible")
            AssistantRuntime.rescan=true
        }
    }
    override fun onCreate() {
        super.onCreate(); captureThread.start(); handler=Handler(captureThread.looper)
        scope.launch { SettingsStore(this@ScreenCaptureService).flow.collect { settings=it; AssistantRuntime.rescan=true } }
    }
    @Suppress("DEPRECATION")
    override fun onStartCommand(intent: Intent?,flags: Int,startId: Int): Int {
        if(intent?.action=="STOP") { stopSelf(); return START_NOT_STICKY }
        if(projection!=null) return START_NOT_STICKY
        val data=intent?.getParcelableExtra<Intent>("consent")
        if(data==null) { stopSelf(); return START_NOT_STICKY }
        try {
            val manager=getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(NotificationChannel("capture","Screen observation",NotificationManager.IMPORTANCE_LOW))
            val stop=PendingIntent.getService(this,1,Intent(this,ScreenCaptureService::class.java).setAction("STOP"),PendingIntent.FLAG_IMMUTABLE)
            val open=PendingIntent.getActivity(this,2,Intent(this,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE)
            val notification=Notification.Builder(this,"capture").setSmallIcon(android.R.drawable.ic_menu_view)
                .setContentTitle("Solitaire Vision Assistant").setContentText("Observing screen • no automated interaction")
                .setContentIntent(open).setOngoing(true).addAction(Notification.Action.Builder(null,"Stop",stop).build()).build()
            if(Build.VERSION.SDK_INT>=29) startForeground(1,notification,ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION) else startForeground(1,notification)
            check(OpenCVLoader.initLocal()) { "OpenCV could not initialize" }
            processor=FrameProcessor(this)
            projection=getSystemService(MediaProjectionManager::class.java).getMediaProjection(Activity.RESULT_OK,data)
            projection!!.registerCallback(callback,handler)
            val metrics=resources.displayMetrics
            val bounds=if(Build.VERSION.SDK_INT>=30) getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds else android.graphics.Rect(0,0,metrics.widthPixels,metrics.heightPixels)
            reader=createReader(bounds.width(),bounds.height())
            display=projection!!.createVirtualDisplay("Solitaire observation",bounds.width(),bounds.height(),metrics.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,reader!!.surface,null,handler)
            AssistantRuntime.running.value=true; AssistantRuntime.paused.value=false
            AssistantRuntime.captureVisible.value=true
            AssistantRuntime.debug.value=DebugSnapshot("Capture active — return to Solitaire")
            overlay=AssistantOverlay(this,scope).also { it.show() }
        } catch(e: Exception) {
            AssistantRuntime.debug.value=DebugSnapshot("Capture failed: ${e.message}")
            stopSelf()
        }
        return START_NOT_STICKY
    }
    private fun createReader(width: Int,height: Int): ImageReader = ImageReader.newInstance(width,height,PixelFormat.RGBA_8888,2).apply {
        setOnImageAvailableListener({ source ->
            val image=runCatching { source.acquireLatestImage() }.getOrNull() ?: return@setOnImageAvailableListener
            try {
                val now=SystemClock.elapsedRealtime()
                if(AssistantRuntime.paused.value && !AssistantRuntime.capturePreview) return@setOnImageAvailableListener
                if(AssistantRuntime.uiVisible && !AssistantRuntime.capturePreview) return@setOnImageAvailableListener
                if(closing || now-lastFrame<1000L/settings.scanHz || !busy.compareAndSet(false,true)) return@setOnImageAvailableListener
                lastFrame=now
                val plane=image.planes[0]
                val paddedWidth=plane.rowStride/plane.pixelStride
                val padded=Bitmap.createBitmap(paddedWidth,image.height,Bitmap.Config.ARGB_8888)
                padded.copyPixelsFromBuffer(plane.buffer)
                val frame=Bitmap.createBitmap(padded,0,0,image.width,image.height)
                if(frame!==padded) padded.recycle()
                val copyMs=SystemClock.elapsedRealtime()-now
                scope.launch {
                    try { processor?.process(frame,settings,captureStartedAt=now,captureCopyMs=copyMs) }
                    catch(e: Exception) {
                        android.util.Log.e("SolitaireScan","Frame processing failed",e)
                        AssistantRuntime.debug.value=DebugSnapshot("RESCAN REQUIRED: ${e.message ?: e.javaClass.simpleName}")
                    }
                    finally { frame.recycle(); busy.set(false) }
                }
            } catch(e: Exception) { busy.set(false); AssistantRuntime.debug.value=DebugSnapshot("Capture frame unavailable: ${e.message}") }
            finally { image.close() }
        },handler)
    }
    override fun onDestroy() {
        closing=true
        overlay?.close(); overlay=null
        AssistantRuntime.running.value=false
        handler.post {
            reader?.setOnImageAvailableListener(null,null); display?.release(); display=null; reader?.close(); reader=null
            projection?.unregisterCallback(callback); projection?.stop(); projection=null
            scope.launch {
                while(busy.get()) delay(10)
                processor?.close(); processor=null; scope.cancel()
            }
            captureThread.quitSafely()
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }
    override fun onBind(intent: Intent?) = null
}

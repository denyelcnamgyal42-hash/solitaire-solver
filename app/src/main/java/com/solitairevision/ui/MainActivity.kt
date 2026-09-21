package com.solitairevision.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import android.graphics.BitmapFactory
import android.provider.Settings
import android.content.Intent
import android.net.Uri
import com.solitairevision.persistence.*
import com.solitairevision.debug.AssistantRuntime
import kotlinx.coroutines.launch
import org.opencv.android.OpenCVLoader
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.Manifest
import com.solitairevision.capture.ScreenCaptureService
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import android.content.pm.PackageManager

class MainActivity : ComponentActivity() {
    private val exportReplay=registerForActivityResult(ActivityResultContracts.CreateDocument("application/x-ndjson")) { uri ->
        if(uri!=null) lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(com.solitairevision.debug.SessionRecorder(this@MainActivity).export()) } }
        }
    }
    private val notificationPermission=registerForActivityResult(ActivityResultContracts.RequestPermission()) { launchProjection() }
    private fun launchProjection() { capturePermission.launch(getSystemService(MediaProjectionManager::class.java).createScreenCaptureIntent()) }
    private val capturePermission=registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if(result.resultCode==RESULT_OK && result.data!=null) startForegroundService(Intent(this,ScreenCaptureService::class.java).putExtra("consent",result.data))
        else AssistantRuntime.debug.value=com.solitairevision.debug.DebugSnapshot("Screen capture consent was not granted")
    }
    private val importer=registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if(uri!=null) runCatching { contentResolver.openInputStream(uri)?.use { AssistantRuntime.preview.value=BitmapFactory.decodeStream(it) } }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        OpenCVLoader.initLocal()
        val store=SettingsStore(this)
        setContent {
            val settings by store.flow.collectAsState(AppSettings())
            val frame by AssistantRuntime.preview.collectAsState()
            var page by remember { mutableStateOf("Home") }
            MaterialTheme { Surface(Modifier.fillMaxSize()) { Column(Modifier.statusBarsPadding().navigationBarsPadding()) {
                Row { listOf("Home","Calibration","Debug","Settings").forEach { name -> TextButton(onClick={page=name}) { Text(name) } } }
                when(page) {
                    "Calibration" -> CalibrationScreen(frame,settings.geometry,{importer.launch("image/*")},{lifecycleScope.launch { kotlinx.coroutines.delay(3000); AssistantRuntime.capturePreview=true }},
                        { lifecycleScope.launch { store.save(settings.copy(geometry=it)); AssistantRuntime.rescan=true } })
                    "Settings" -> SettingsScreen(settings) { lifecycleScope.launch { store.save(it); AssistantRuntime.reset=true } }
                    "Debug" -> DebugScreen(AssistantRuntime.debug.collectAsState().value,frame,
                        { lifecycleScope.launch { kotlinx.coroutines.delay(3000); AssistantRuntime.capturePreview=true } },
                        { frame?.let { image -> lifecycleScope.launch(kotlinx.coroutines.Dispatchers.Default) {
                            com.solitairevision.capture.FrameProcessor(this@MainActivity).use { processor ->
                                AssistantRuntime.rescan=true; processor.process(image,settings,true); processor.process(image,settings,true)
                            }
                        } } })
                    else -> Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                        Text("Solitaire Vision Assistant",style=MaterialTheme.typography.headlineMedium)
                        Text("Observation only. Make every move yourself.")
                        Text("Overlay: ${if(Settings.canDrawOverlays(this@MainActivity)) "granted" else "permission required"}")
                        Text("Calibration: ${if(settings.geometry.calibrated) "saved" else "required"}")
                        Text("Vision templates: ${assets.list("card_templates").orEmpty().count { it.endsWith(".png") }} PNG files")
                        if(assets.list("").orEmpty().contains("target_profile.json")) TextButton(onClick={
                            lifecycleScope.launch {
                                val profile=assets.open("target_profile.json").bufferedReader().use { SettingsStore.decode(org.json.JSONObject(it.readText())) }
                                store.save(settings.copy(geometry=profile.geometry)); AssistantRuntime.reset=true
                            }
                        }) { Text("Use supplied game profile") }
                        Text("The supplied profile uses portrait Entire screen capture, matching your screenshots.")
                        Button(onClick={startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:$packageName")))}) { Text("Grant overlay permission") }
                        val running by AssistantRuntime.running.collectAsState()
                        Text(AssistantRuntime.debug.collectAsState().value.status)
                        Button(enabled=!running,onClick={
                            if(!Settings.canDrawOverlays(this@MainActivity)) startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:$packageName")))
                            else {
                                if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                else launchProjection()
                            }
                        }) { Text("Start Assistant") }
                        Button(enabled=running,onClick={stopService(Intent(this@MainActivity,ScreenCaptureService::class.java))}) { Text("Stop Assistant") }
                        Button(onClick={AssistantRuntime.reset=true}) { Text("Reset Game") }
                        TextButton(onClick={exportReplay.launch("solitaire-observations.jsonl")}) { Text("Export card-only replay") }
                        TextButton(onClick={lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO) { com.solitairevision.debug.SessionRecorder(this@MainActivity).clear() }}) { Text("Delete local replays") }
                    }
                }
            } } }
        }
    }
    override fun onStart() { super.onStart(); AssistantRuntime.uiVisible=true }
    override fun onStop() { AssistantRuntime.uiVisible=false; super.onStop() }
}

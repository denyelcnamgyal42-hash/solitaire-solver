# Architecture

```text
MainActivity → Android consent → ScreenCaptureService
                                      ↓
                             ImageReader (RGBA)
                                      ↓
                  throttle / single in-flight processor
                                      ↓
           black-frame validation → 128×192 change comparison
                                      ↓
                     two successive stable comparisons
                                      ↓
       BoardParser → confidence / duplicates / sequence validation
                                      ↓
          SessionTracker + StockTracker → MoveAdvisor / StrategicSearchEngine
                                      ↓
              StateFlow → WindowManager overlay + Compose debug
                                      ↓
                    optional card-only JSONL recorder
```

## Boundaries

`core/src/main/kotlin/com/solitairevision/` contains domain, solver, tracker and replay code with no Android dependency. Models are immutable data classes and serializable. Physical stock slots are nullable cards; tableau hidden cards are explicit `CardState.Unknown` values derived from counts. Foundations contain suit-specific ranks 0–13.

`app/src/main/java/com/solitairevision/` contains `capture/`, `vision/`, `overlay/`, `persistence/`, `debug/`, and `ui/`. `SettingsStore` uses Preferences DataStore with a versionable JSON value. A single process owns the session. The service shares immutable diagnostic snapshots through Flow. Settings changes trigger a fresh parse; rule changes/reset recreate the tracker.

## Resource ownership

The service registers MediaProjection callbacks before constructing one VirtualDisplay. Resize swaps the ImageReader surface on that same display. It closes every Image, drops excess frames, recycles frame bitmaps, releases the display/reader/projection, closes OpenCV templates after in-flight processing ends, removes the overlay and cancels the service scope. Mats and contours are released in finally blocks. An explicitly requested screenshot preview is retained only in memory; Compose owns references until replaced.

The image listener runs on a HandlerThread; parsing/search uses coroutines on Default. There is at most one in-flight frame and no frame queue. Analysis runs at 1–3 FPS, skips stable boards after parsing, and avoids processing the assistant's foreground UI. Pause drops frames before bitmap conversion unless a preview was requested. Overlay updates run on Main.

## Fail-closed behavior

Changing/invalid/blocked frames clear the displayed recommendation immediately. Missing templates, low confidence, aspect mismatch, impossible visible sequences, duplicate cards, or ambiguous transitions require rescan. Unexpected states need two matching full parses before rebasing; foundation rank regression always requires correction or an explicit new-game reset. A resync discards uncertain stock history rather than assigning invented cards.

The source application's touch input, process memory, security settings and network traffic are never accessed. The app contains no AccessibilityService and no touch injection code. UIAutomator exists only in the separate instrumentation-test APK to test this app and Android's consent dialog.

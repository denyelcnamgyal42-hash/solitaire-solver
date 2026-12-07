# Solitaire Vision Assistant

An offline, observation-only Android assistant for Klondike. Kotlin, Compose, MediaProjection, a foreground service, OpenCV template recognition, and a deterministic Kotlin solver. It displays advice in a floating overlay; the player makes every move manually.

**Card templates and a layout profile for your supplied game are bundled.** They were derived from the 100 local screenshots. Tap **Use supplied game profile** on Home and choose portrait **Entire screen** capture. The Android parser is tested against hand-reviewed cards and the supplied image corpus. Uncertain or unsupported layouts still produce **RESCAN REQUIRED**. A live run on your phone remains necessary to verify capture behavior and timing.

## Build and install

Requirements: JDK 17, Android SDK platform 35 and build tools 35.0.0, Android 8+ device (API 26+). The project uses the SDK installed in the development environment. Gradle 8.11.1 is included via its checksum-pinned wrapper. AGP 8.9.2, Kotlin 2.1.20 and OpenCV 4.11.0 are pinned.

Set `JAVA_HOME` and `ANDROID_HOME`, or configure `sdk.dir` in an ignored `local.properties`. Open the project in Android Studio or run:

```powershell
.\gradlew.bat assembleDebug :core:test
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

On this workstation, `tools/build.ps1` also detects the existing JDK/SDK under the local `jarvis-ai` project's `.tools` directory. It does not modify that project. Other machines should use their own environment variables. On macOS/Linux, run `bash ./gradlew` with the same task names.

Development dependency downloads require network access on the first build. The installed application has **no INTERNET permission**, backend, AI API, Firebase, or API key.

## First use

1. For the supplied game, tap **Use supplied game profile**; matching templates are already bundled. For another theme, prepare templates using [the template tool](tools/template_builder/README.md) and rebuild/reinstall.
2. Open the assistant and grant **Display over other apps**. Return to the assistant.
3. Tap **Start Assistant**. Allow notifications if prompted, then grant Android screen-capture consent. **Choose Entire screen for the supplied profile**, which includes system bars in its coordinates. Single-app sharing excludes the overlay but changes the captured bounds and therefore requires separate calibration. Every new session needs fresh consent.
4. The supplied profile already contains the verified screenshot geometry. If your phone layout differs, open **Calibration**. Import a board screenshot, or request a frame and return to Solitaire within three seconds. The requested frame remains in memory for calibration; return to the assistant afterward.
5. Select **board**, adjust its crop, then verify stock, waste, four foundations and all seven tableau regions. Foundation indices correspond to ♠, ♣, ♦, ♥. Assign each rectangle to its actual suit position. For tableau regions, align the top with the first card, set the exact card width, and include the full possible stack height. Verify rank/suit corner regions and card aspect. Save calibration.
6. Return to Solitaire. After stable frames are recognized, the overlay displays a move. Move the card yourself. The assistant confirms the resulting board and generates fresh advice.

Drag the overlay's title to move it; tap the title to fold it. **Pause** suspends analysis. **Rescan** forces a fresh parse. Use **Stop Assistant** or the persistent notification's **Stop** action to release capture. Start at a fresh deal for the most complete stock/redeal knowledge; **Reset Game** discards session history. If finite redeals are configured and the prior redeal count is unknown, recycling is not recommended.

## Screens and diagnostics

- **Home:** permissions, template count, calibration, start/stop, reset, replay export/deletion.
- **Calibration:** screenshot preview, automatic crop proposal, editable normalized geometry, local persistence.
- **Settings:** draw count, redeal limit, recognition threshold, 1–3 scans/second, search depth (1 = fast advisor), confidence, optional card-only recording.
- **Debug:** screenshot preview with board/card rectangles; cards/confidences; tableau, foundations and stock order; legal moves; selected move, score, reason and confirmation; foundation safety decisions and parse errors. **Analyze preview** runs the same parser/solver on an imported screenshot.

Enable recording in Settings to save JSONL observations in app-private storage. Records contain card state, timestamp, solver settings, recommendation and prior move confirmation; no screenshots, OCR text, accounts or credentials. Logs rotate at approximately 2 MB, retaining at most five files. Export via Android's document picker or delete from Home. Backups are disabled.

## Tests

```powershell
.\gradlew.bat :core:test assembleDebug lintDebug
# Start an API 35 emulator first. CaptureLifecycleTest uses this app and system consent UI only.
.\gradlew.bat connectedDebugAndroidTest
.\gradlew.bat :core:replay -PreplayFile=replays/example.jsonl
python -m pip install -r tools/template_builder/requirements.txt
python -m unittest discover -s tools/template_builder
```

Validation includes 73 core JUnit tests, native CV and capture-lifecycle tests, dead-end and strategy device regressions, 14 hand-reviewed real-image fixtures, a live-phone fixture, a 100-image corpus audit, a 2× resolution check, the Python tool test, replay CLI, APK build and lint. The version 4 review covers 200 paired unseen simulated deals; the [version 6 review](docs/STRATEGY_V6_REVIEW.md) records the newer foundation-rescue comparisons. See [testing](docs/TESTING.md), [strategy review](docs/FINAL_STRATEGY_REVIEW.md), [target validation](docs/TARGET_VALIDATION.md) and [milestone log](docs/PROGRESS.md) for results and limitations.

## Architecture and rules

`core/` is Android-independent: immutable state, legality, transitions, foundation safety, bounded search, session/stock tracking and replay. `app/` owns capture, CV, overlay, persistence and Compose. No foundation-to-tableau move exists. Unknown cards stay unknown and terminate lookahead when observation is required. Foundation legality and strategic safety are separate checks.

See [architecture](docs/ARCHITECTURE.md), [game rules](docs/GAME_RULES.md), [solver](docs/SOLVER.md), [vision](docs/VISION.md), and [permissions](docs/ANDROID_PERMISSIONS.md).

## Known limitations and troubleshooting

- **Only the supplied theme/layout has real-image coverage.** The parser targets a stable, calibrated portrait layout with visible card borders and exposed rank/suit corners. Highly compressed back strips, animated/reflowing layouts, and changed themes can require rescan or new calibration/templates. It is not a universal Solitaire recognizer.
- **Confidence is a match score, not a calibrated probability.** The default threshold is .92, with an absolute .80 floor and ambiguity/color/state checks. Inspect debug output before relying on a newly calibrated theme.
- **Bounded partial-information advice is not a guarantee of a win.** Foundation safety is conservative by default. A labeled foundation-risk plan is allowed only after exhaustive conservative search finds no route to a reveal or win; it still cannot guarantee a later win. Some solvable positions will display NO MOVE FOUND. This means the search found no recommendation, not that the deal is proven lost. Search never assumes a hidden card or a return from foundation. Recognition labels describe image matching; no win probability is displayed.
- **DEAD END DETECTED** is a separate result: with fully known stock/waste, the checker exhausted every reachable configuration without finding a hidden-card reveal or win. It includes all legal foundation moves and depends on the recognized board and configured rules. A search limit or unknown stock produces no such claim. Rescan to verify the recognized position.
- **Stock memory needs observations.** Normally make one move/draw at a time and wait for the overlay. When it explicitly says **Draw until [card] (N taps)**, you may draw through that known sequence, stop at the named card, and wait. Unknown stock and recycling are separate instructions. Skipped actions can require resynchronization and loss of uncertain history. Draw-3 only reveals the top card; unobserved cards remain unknown. An incomplete cycle's displayed known-card list omits unknown slots; the debug stock/waste arrays retain them.
- **Black/protected capture:** after repeated black frames, the overlay says “Screen capture is blocked by the source application.” A truly black screen can look identical. Verify a visible board and restart capture if necessary. The assistant never bypasses FLAG_SECURE or Android restrictions.
- **Overlay obscures recognition:** select single-app sharing, or drag the overlay outside board regions. Entire-screen sharing can include the overlay. The assistant does not analyze its own foreground UI.
- Rotation or a capture aspect change requires recalibration. Capture stops when Android revokes consent, the service is stopped, or the process is killed. It does not silently restart a projection.
- Optional source/destination arrows are not implemented. UI text is English. Physical-device battery/thermal behavior and OEM-specific capture behavior still need device testing. Native OpenCV increases APK size.

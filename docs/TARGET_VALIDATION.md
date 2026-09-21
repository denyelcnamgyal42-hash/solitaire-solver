# Supplied game validation

The bundled templates and `target_profile.json` were adapted to the 100 supplied 540 × 1200 portrait JPEGs. The profile uses full-screen coordinates including system bars: select **Use supplied game profile**, then **Entire screen** in Android's capture dialog. A different aspect, theme, or board layout requires calibration and possibly new templates.

## Scope of the evidence

The native Android parser's corpus audit accepted **88 of 100** screenshots at the default **0.92** confidence threshold. Accepted states passed duplicate-card and Klondike consistency checks. The other **12** were rejected, suppressing advice. Rejections included low-confidence nine-of-hearts glyphs and heavily compressed hidden-card strips. The threshold was not reduced to accept them. Rescan may help after a transient frame, but cannot resolve a persistently unsupported layout.

Fourteen manually reviewed screenshots have expected visible-card multisets in `vision_samples/cases.json`; these check recognition against explicit labels rather than only internal consistency. The first case is also checked after scaling to 1080 × 2400. Expected-card checks do not independently label every hidden count, column position, or stock history. The 100-image audit is **coverage at the confidence gate, not a measured 88% accuracy rate**. This corpus was used during template development, so it is not a held-out generalization benchmark.

Recognition changes include grayscale symbol matching that preserves antialiasing, red/black and glyph variants, slot color/structure matching, pixel rounding, and calibrated face-up/hidden-card spacing. Unknown hidden cards remain unknown. Original screenshots remain local and are excluded from Git and the application APK. The app bundles only card/slot crops and geometry; raw screenshots are packaged only into the local instrumentation test APK.

## Reproduction and practical limits

Physical-phone follow-up: the 1080 × 2400 live frame initially rejected an empty second column (slot score 0.912, below 0.92). A reviewed full-resolution empty-slot variant now handles that texture/color distribution without lowering thresholds. `livePhoneEmptyColumn` verifies the complete ordered tableau and hidden counts for the local `phone-empty-column.png` fixture. This regression and the original fourteen fixtures passed; the original corpus audit remains 88/100. Regenerate this additional crop with `tools/template_builder/live_empty_template.py` when the local fixture is available. The updated APK was installed on the connected Android 14 phone; resumed live-capture behavior still needs observation.

Final validation on 2026-09-21: APK build passed; 29 core tests and all 9 Android instrumentation tests passed with no skips, including the fourteen reviewed fixtures and doubled-resolution case. Python template-tool test and deterministic replay passed. Android lint reported 0 errors and 22 warnings (including dependency-update, localization, and style suggestions).

With the original screenshots present, run `gradlew.bat connectedDebugAndroidTest` on the API 35 emulator. Without them, the real-image tests skip; native synthetic tests remain available. See [testing](TESTING.md) for commands and report paths.

The capture lifecycle test exercises Android consent, background capture, overlay pause/resume and stopping. It does not automate the Solitaire app. A live physical-phone session is still needed to verify the actual game's capture permission behavior, frame timing, overlays, display scaling, stock observations, and sustained battery/thermal behavior. Move the assistant panel outside the board when sharing the entire screen. Start from a fresh deal and make one manual action between stable observations.

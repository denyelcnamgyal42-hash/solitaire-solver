# Testing

## Automated commands

From the repository root with JDK 17 and Android SDK 35 configured:

```text
gradlew.bat :core:test assembleDebug lintDebug
gradlew.bat connectedDebugAndroidTest
gradlew.bat :core:replay -PreplayFile=replays/example.jsonl
python -m unittest discover -s tools/template_builder
```

Install Python requirements first. `tools/build.ps1 -Tasks assembleDebug,:core:test` is a local-workstation convenience wrapper.

Core tests cover all rank/color pairings, all foundation progression ranks, 8,788 foundation support combinations, hidden-card frontiers, irreversible foundations, exact stack movement, redeal order/limits, cycle removal/index preservation, draw-3 unknown slots, move confirmation, auto-flips, resynchronization, foundation regression, confidence updates, loop suppression, node bounds and replay round trips.

`StrategyTest` checks multi-step King choice, known-stock macros, draw-three and finite-redeal boundaries, unknown information, history exclusions, complete endgames and deterministic work limits. `StrategyDeviceTest` runs the nine-draw King-choice case on Android. `StrategySimulationTest` runs both policies on 20 identical hidden-card deals with perfect observations and validates every action and termination. See [strategy evaluation](STRATEGY.md) for the outcomes, including the lack of an aggregate win-rate gain in that small sample.

Version 4 adds `InformationStrategyTest` for deferred waste placement, demonstrated progress, rule restrictions, history and complete observe/learn/recycle/play tracking. `StateKeyTest` compares optimized keys with the frozen persistent-format oracle and verifies structural equivalence. Replay tests retain distinct version 3/4 decisions. The optional `:core:strategyBenchmark` task compares version 3 with version 4 on explicitly selected seed ranges; 200 paired unseen deals and the separate confirmation result are recorded in the [final strategy review](FINAL_STRATEGY_REVIEW.md). It does not run as part of ordinary unit tests.

`DeadEndTest` uses card-only fixtures from the reviewed game plus constructed boundaries. It verifies the independently enumerated 5,088-state early dead end and 96-state final position, earlier hidden-card reveals, legal but strategically risky foundation alternatives, reachable wins, node/transition limits, incomplete stock/waste, finite-redeal uncertainty, and old/new replay behavior. `DeadEndDeviceTest` checks the 5,088-state case on Android and records runtime. These tests do not assume unknown hidden-card identities.

Device tests load native OpenCV, test exact synthetic symbols and complete synthetic boards, blocked frames, normalized geometry and configuration serialization. `CaptureLifecycleTest` runs on the tested API 35 emulator and exercises the assistant plus system consent UI: start, full-screen consent, background frame, pause/resume overlay, stop. It grants overlay/notification permissions to this app in the test environment; projection consent still goes through Android's dialog. It never launches or taps a Solitaire game. The lifecycle UI test's labels are English and API-35-specific; other Android versions need an adjusted test selector or manual testing.

`ScreenshotSuiteTest` checks 14 reviewed real screenshots, one doubled-resolution board, and audits the supplied corpus. It skips if the local screenshots are absent (the original JPEGs are deliberately not committed). To add a case, insert verified SettingsStore JSON under `settings` and list every visible card under `cards`. Do not commit private screenshots. Use `docs/TARGET_VALIDATION.md` for the distinction between exact expected-card testing and consistency/confidence auditing.

Reports:

- `core/build/reports/tests/test/index.html`
- `app/build/reports/androidTests/connected/debug/index.html`
- `app/build/reports/lint-results-debug.html`

## Physical-device acceptance still required

Verify portrait calibration on the real phone/game theme; recognition for every rank and suit; all overlap/back-strip layouts; blank/protected capture; single-app sharing and full-screen sharing; drag/collapse/pause/resume; notification Stop; display resize/rotation; screen lock and consent revocation; 15+ minutes of thermal/battery behavior; stock exhaustion/recycle and played-waste removal. Make exactly one manual game action between stable observations.

Confirm that covering any important card or removing templates suppresses advice. Confirm foundation regressions require correction/reset. Compare stock cycle records before and after playing waste cards. Capture card-only replays for solver discrepancies; never record unrelated screen text or account data.

The debug APK is for local validation. No signed release, store publication, universal artwork support or real-device performance certification is claimed.

## Version 6 regression scope

New tests cover known stock targets, skipped frames, partial runs, overshoots, unknown cards, physically indexed replay validation, unchanged-board reuse, stale resynchronization candidates, and foundation-rescue limits/history/continuation. The reviewed final real board still exhausts 664 states. Rescue fixtures 6101 and 6157 are synthetic failed positions with recorded observations, not hidden-deck oracles.

Run phone strategy and dead-end tests after installing both APKs:

```powershell
adb -s DEVICE shell am instrument -w -e class com.solitairevision.vision.StrategyDeviceTest,com.solitairevision.vision.DeadEndDeviceTest com.solitairevision.test/androidx.test.runner.AndroidJUnitRunner
```

See [version 6 review](STRATEGY_V6_REVIEW.md) for paired outcomes and final device measurements.

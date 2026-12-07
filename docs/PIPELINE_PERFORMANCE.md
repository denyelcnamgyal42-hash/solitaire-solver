# Capture-to-advice measurements

The Debug screen and Android `SolitaireTiming` log now separate capture bitmap copying, worker-queue delay, frame checks, recognition, session tracking, and solver time. Processing total includes the remaining per-frame bookkeeping before publication. Template loading at service startup and asynchronous recording after publication are outside this total.

`observedChange` measures from the first sampled changed board through animations/stability waits to publication of valid advice. It excludes the delay between the user's tap and that first sample, and excludes overlay rendering after publication. This is an observed-change latency, not a direct tap measurement. A manual-preview benchmark explicitly reports no live latency.

At the default two scans per second, two unchanged samples take approximately 1,000 ms after the last changed sample. At three scans per second the same gate takes approximately 666 ms. Busy processing, animation and scan scheduling can extend either wait. Recognition confidence, two-sample stability and the configured scan rate are unchanged in this update.

Low-risk optimizations reuse the two 128-by-192 pixel comparison arrays (instead of allocating one every sampled frame) and skip copying full capture bitmaps while the assistant's own UI is foregrounded and no preview is requested. Image recognition algorithms and search strategy are unchanged.

Template matching also reuses results for exactly identical input pixels, dimensions and symbol/slot prefix. A hash only locates a candidate: full pixel equality is mandatory before reuse. Template replacement invalidates the cache. The least-recently-used cache retains at most 1,024 entries and 1,000,000 pixels (approximately 4 MiB plus bookkeeping); inputs above 128,000 pixels bypass it. The initial 128-entry limit thrashed while checking the several vertical alignments of each card, so it was increased without increasing the pixel budget. New or changed crops still run the original matcher with unchanged confidence thresholds.

## Physical-phone measurements, 2026-09-28

Android 14 phone 22101316UP; production `FrameProcessor` using the saved `phone-empty-column.png` board. Five repeated manual previews followed one initial parse. These are small sequential runs, not a controlled live-game latency study.

| Measurement | Timing-only build | Final exact-match cache |
| --- | ---: | ---: |
| Initial recognition, empty cache | 984 ms | 765 ms |
| Repeated recognition, five previews | 842–1,219 ms | 167–174 ms |
| Repeated processing total | 851–1,229 ms | 176–192 ms |
| Initial solver | 16 ms | 15 ms |

Repeated recognition median fell from 871 ms to 169 ms in this fixture. First-parse differences are subject to device/runtime variation; do not attribute them entirely to caching. Changed live boards will have different cache hit rates. Capture copy, worker queueing, actual animations, overlay rendering and tap-to-advice delay were not measured by this fixture.

The final build and Android test APK built successfully; lint reported zero errors and 22 existing warnings. Four physical-device tests passed: both `PipelineTimingTest` methods, `ScreenshotSuiteTest.targetScreenshotFixtures`, and `ScreenshotSuiteTest.livePhoneEmptyColumn`. Cached and uncached parsers agreed exactly on cards, confidence, errors and parsed state across all 14 reviewed boards, including repeated and changed frames. Tests also cover pixel changes, template replacement, fixture ground truth and the two-sample stability gate.

`PipelineTimingTest` passes a real saved phone board through the production processor, checks the two unchanged-frame gate, verifies advice remains identical across repeated parses, and checks confidence-preserving advice reuse. It prints per-stage measurements on the physical phone. This fixture tests processing and buffer reuse, not capture scheduling or live user taps.

To collect a live sample, start the assistant with fresh screen-capture consent, leave Solitaire visible, and make several normal moves with a pause after each advice update. Read only this app's timing tag:

```powershell
adb -s DEVICE logcat -d -s SolitaireTiming:I
```

Logs contain durations and reuse flags, not screenshots or card identities. Timing failures, preview results, unchanged-board rescans and successful changed-board observations must not be pooled as if they were equivalent live moves.

## Card-region stability update, September 30

The live sample documented in GAME_AUDIT_2026_09_30.md showed 3.0–3.7 seconds from first observed change to advice, with only 3–9 ms of solver work. The previous stability comparison included the whole board rectangle, so decorative changes outside all recognition regions could restart the wait.

`BoardStability` now compares only the union of calibrated stock, waste, foundation and full tableau regions, plus a two-pixel guard in the 128-by-192 comparison image. The original color-difference threshold, two-changed-pixel criterion, and two-unchanged-sample gate are retained. Changes inside card regions still postpone recognition. Changing calibration rebuilds the mask and resets stability. Confidence thresholds and move policy are unchanged.

`SolitaireStability` logs first-change-to-recognition, last-change-to-recognition and stable sample count. These help separate continued changes from the final wait, but are not direct animation or tap measurements. No live speedup for this change has yet been measured.

Validation includes tests for ignored decorative changes, sensitivity in every card region and the surrounding guard, plus the existing saved-board recognition and automatic-retry tests. Build and lint passed (zero errors, 20 warnings).

### Live follow-up

Five live advice publications were collected at 03:10:34–03:10:56 on September 30. All five passed deterministic replay. The initial cold parse took 1,216 ms of recognition and 3,473 ms observed-change latency. One unexpected-board observation required a confirming rescan and recovered in 4,911 ms overall; this is not pooled with normal confirmed moves.

The following three publications each confirmed one recommended action. Observed-change-to-advice times were 2,839, 3,115 and 2,380 ms (median 2,839 ms), compared with 3,043–3,671 ms in the earlier four-move sample. These are different positions and small samples, not a controlled speedup measurement. Recognition took 194–476 ms and solver time 21–76 ms.

The new stability logs show 1,055–1,069 ms from the last sampled card-region change to recognition on those three actions. The interval from the first sampled change to the last sampled change was approximately 1.0–1.5 seconds. Thus card-region changes still account for substantial waiting, and the remaining roughly one-second stability gate behaves as configured. These logs do not identify animation duration independently of frame sampling.

Local evidence: `.tools/game-review/live-region-stability-2026-09-30.txt` and `.tools/game-review/region-stability-five-2026-09-30.jsonl`. No settings or code were changed during the follow-up.

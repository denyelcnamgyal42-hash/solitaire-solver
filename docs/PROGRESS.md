# Implementation validation log

Environment: Windows, local JDK 17, Android SDK 35 / build tools 35.0.0, Gradle 8.11.1, AGP 8.9.2. SDK 35 is the installed platform used for this build. Builds download development dependencies; the installed application works offline.

Milestones are recorded here after validation. Screenshot recognition against the actual target game's artwork requires user-provided samples and templates.

Milestone 1: assembleDebug passed; API 35 emulator installation and activity launch passed.

Milestone 2: immutable domain, exact move legality, transitions and unknown-card frontiers. assembleDebug and 7 rule tests passed (including exhaustive rank/color and foundation combinations).

Milestone 3: deterministic bounded beam search, conservative foundation safety, symmetry/cycle hashing, and confidence gating. assembleDebug and 14 tests passed; foundation safety checks cover 8,788 support combinations.

Milestone 4: normalized OpenCV parser, rank/suit templates, color checks, conservative slot/back parsing, template tool and sample instructions. assembleDebug, core tests, and 4 API 35 native vision tests passed. Real-game accuracy requires supplied screenshots; synthetic tests do not establish artwork compatibility.

Milestone 5: Compose calibration preview and editable normalized regions, imported images, board crop proposal, persisted geometry/rules/settings. assembleDebug and all core tests passed.

Milestone 6: real MediaProjection consent, foreground notification, throttled ImageReader capture, resize/stop callbacks and blocked-frame gating. Build/core tests passed. API 35 dumpsys verified active TYPE_SCREEN_CAPTURE and foreground type 0x20 while assistant was backgrounded; no AndroidRuntime crash.

Milestone 7: session tracking confirms observed legal moves, handles auto-flips and unknown draws, and requires a second full parse for unexpected changes. Build and 18 core tests passed.

Milestone 8: compact WindowManager overlay with bounded dragging, folding, rescan, pause/resume, confidence and persisted position. Only overlay bounds receive touches. Build and 18 core tests passed.

Milestone 9: stock cycle reconstruction, unknown draw-3 slots, mid-cycle count uncertainty, removals/index updates and finite-redeal protection. Fixed empty-cycle metadata regression found by session tests. Build and 24 core tests passed.

Milestone 10: stable frames now feed parsing, session/stock tracking, confidence-gated search, overlay, and detailed Compose debugging. Settings/reset/rescan connect to the pipeline. Build and 24 core tests passed; real-game end-to-end validation awaits artwork samples.

Milestone 11: bounded card-only JSONL recording/export, deterministic replay runner, screenshot fixture harness, Python tool tests, finer change detection, repeated stability checks, no self-capture processing, and cleanup fixes. Build, 29 core tests, 7 native/lifecycle tests passed; 1 real-screenshot suite skipped for missing inputs. Replay CLI and Python test passed. Lint: 0 errors; warnings include pinned dependency updates, English-only text, and style suggestions.

Milestone 12 baseline: documentation added and final build/core/device checks passed, including an overlapped hidden-card synthetic board after correcting edge alignment. User then supplied 100 real screenshots; target adaptation and fixture validation are now in progress.

Target adaptation completed: bundled reviewed card/slot templates and full-screen profile, added Home profile loading, improved antialiased glyph matching and calibrated overlap parsing. Final APK build, 29 core tests, all 9 API 35 instrumentation tests (no skips), Python tool test and deterministic replay passed. Fourteen reviewed screenshot fixtures and a doubled-resolution fixture passed. The native corpus audit accepted 88/100 at threshold .92 and rejected 12 uncertain frames; this is confidence-gate coverage, not held-out accuracy. Lint: 0 errors, 22 warnings. Physical-phone/game capture and sustained performance remain to be validated. See TARGET_VALIDATION.md.

Physical-phone empty-column fix: reproduced the reported rejection from a USB diagnostic screenshot; added a reviewed full-resolution empty-slot template at unchanged .92 threshold. Native regression verifies all seven ordered tableau columns and hidden counts. All three screenshot test methods passed (new phone fixture, original fourteen fixtures/2x scale, 100-image audit); audit remains 88/100. APK build/core tests passed and updated APK installed on the Android 14 phone.

Physical-phone solver follow-up: neutral rearrangements could rank above a stock draw and then be discarded by the final progress gate, incorrectly producing NO SAFE MOVE. Search now selects the best eligible recommendation while still exploring neutral intermediate nodes. Regression covers depths 1/5/12 and preserves history-based loop exclusion. All 30 core tests passed; native phone-fixture integration now asserts DRAW_STOCK and passed. APK rebuilt for phone retest.

Stock-loop/prioritization audit: added an integrated advisor/session test that learns a previously unknown stock sequence through observed draws/recycle and stops unproductive repetition, plus a right-column hidden-card reveal versus unknown-stock test. Both pass; 32 core tests total. These establish behavior for the tested scenarios, not a guarantee for missed live observations or resynchronizations that discard stock history. No mandatory right-to-left rule exists in the supplied specification or current validator.

Advice wording correction: changed the user-facing NO SAFE MOVE label to NO MOVE FOUND with an explanation that search failure does not prove the deal lost. Removed the unvalidated solver percentage from the overlay; recognition confidence remains separately labeled. Completed games display GAME COMPLETE. APK build and all 32 core tests passed. This APK is prepared locally and has not yet replaced the active phone installation.

Known-stock dead-end implementation: added exhaustive reachability bounded to 12,000 configurations / 150,000 transitions. It considers all legal foundation alternatives and stops without a proof at any hidden-card frontier, reachable win, incomplete observation, or search limit. The user's early stalled position exhausts exactly 5,088 configurations; the final position exhausts 96, matching the independent review. Added 10 core tests, bringing the total to 42; all pass. Legacy advisorVersion 1 replays retain prior behavior and all 87 recorded observations reproduce; new app logs use advisorVersion 2 with proof-state counts. Optimized move generation and structural state keys reduced the physical-phone check from 3,340 ms to 1,198 ms. The emulator remains substantially slower (10,509 ms after optimization versus 28,351 ms before); device timing is reported separately rather than treated as a hardware-independent correctness assertion. Updated overlay wording and dead-end checking installed on the Android 14 phone. Final Android regression results are recorded below after completion.

Final validation: APK build, 42 core tests, and the 87-record legacy replay pass. The full emulator run passed all 10 other instrumentation methods; its sole failure was the original fixed 10-second timing assertion. After changing timing to a reported measurement and retaining correctness/budget assertions, the dead-end instrumentation regression passed (4,319 ms in that run). Physical-phone regression passed at 1,198 ms. Corpus acceptance remains 88/100, and reviewed fixtures/capture lifecycle pass. Lint: 0 errors, 22 existing warnings. Final APK installed and launched on the phone; settings and recorded JSONL remain present. Temporary phone test package removed. Screen capture requires fresh user consent after the update.

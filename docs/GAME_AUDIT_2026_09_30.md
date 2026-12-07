# Newer-game audit and recognition optimization

## Recording evidence

Retrieved all five retained card-only replay files from the phone on September 30. They contain 1,134 advisor-version-6 observations. Replay validated 1,112 deterministic decisions, six plan continuations and 16 unchanged-board reuses. No behavioral mismatches were found.

The separate observation-local strategy audit regenerated all 1,134 decisions. Zero next moves changed. All generated sequences were legal, avoided the supplied history, stopped at unknown cards, and reproduced deterministically. The slowest first evaluation was 1,358 ms on the computer while other build/audit work was running; this is not a phone latency measurement.

Recorded reasons: 675 stock advances, 185 hidden-card reveals, 126 safe foundation advances, 109 stock-card plays, 18 empty-column moves, 13 exhaustive dead-end reports and eight foundation-risk recommendations. These counts include repeated observations, not just distinct player moves. The largest recorded search involved 27,779 transitions for a foundation-risk decision.

No fully completed win is recorded. The retained files are partial sessions, lack reliable deal boundaries/outcome events, and omit failed scans. They cannot establish a live win rate or prove the original deals unwinnable. The audit verifies legality and reproducibility, not optimality; replaying the same policy is not an independent test of strategic quality. Earlier choices could still have led to better states.

No strategy weights were changed on this evidence. A win-rate claim for a new policy would require a distinct candidate and fresh paired simulations, followed by live validation. In particular, merely widening the search is not supported by the earlier experiments in STRATEGY_V6_REVIEW.md.

Local evidence: `.tools/game-review/all-phone-2026-09-30.jsonl` and `.tools/game-review/all-phone-strategy-audit-2026-09-30.md` (not committed).

## Speed change

Suit-color validation called `Bitmap.getPixel` for every pixel of every alignment candidate. It now reads each crop once with `getPixels`, then runs the same red/dark checks and thresholds over the resulting array. Strategy, confidence thresholds and frame-stability checks are unchanged.

Physical-phone saved-board benchmark, five warm previews per run:

| Recognition stage | Before bulk read | After bulk read |
| --- | ---: | ---: |
| Range | 160–180 ms | 102–116 ms |
| Median | 163 ms | 104 ms |

Post-change total processing was 111–124 ms for those previews. This small sequential comparison is subject to runtime/device variation. It excludes live capture scheduling, animation and overlay rendering. Logs available before testing contained only the earlier instrumentation run; capture service was stopped. No new live-game delay or win-rate improvement is claimed.

Build and lint passed. Four physical-device tests passed: PipelineTimingTest's two tests, targetScreenshotFixtures, and livePhoneEmptyColumn. This includes the retry regression, all 14 reviewed cached/uncached comparisons, and expected screenshot card identities. Updated APK installed on the phone.

## Subsequent live sample

After the user played, six live advice publications were retrieved (September 30, 03:04:54–03:05:28 Bhutan time). All six decisions passed deterministic replay. The first two followed a multi-region recognition rejection and an unexpected-board resynchronization respectively; their observed-change delays were 9,196 and 6,322 ms. Both recovered without a recorded processing exception. The logs cannot distinguish whether the initial screen was a transition, a new deal, or an incorrectly recognized board.

The following four records each confirmed one recommended player action. Hidden cards decreased from 21 before these actions to 17 afterward. These moves therefore made reveal progress; this is not evidence that the whole deal will be won.

| Stage | Range across four confirmed actions |
| --- | ---: |
| Capture copy | 33–46 ms |
| Worker queue | 0–2 ms |
| Frame checks on accepted frame | 25–40 ms |
| Recognition | 451–551 ms |
| Tracking | 1–2 ms |
| Solver | 3–9 ms |
| Accepted-frame processing | 487–596 ms |
| First sampled change to advice | 3,043–3,671 ms |

About 2.5–3.0 seconds elapsed before the accepted frame's capture/processing path. Animation, frame delivery/sampling, stability checks, and any rejected earlier processing contribute to this interval; current logs cannot separate them. This identifies the pre-recognition path as the next profiling priority, rather than solver search on these positions. The live recognition times are higher than warm identical-image previews because live crops change. There is no before-update live baseline, so these figures do not establish a live percentage speedup. Observed-change latency excludes the time from the physical tap to the first sample and rendering after advice publication.

Evidence: `.tools/game-review/live-after-play-2026-09-30.txt` and `.tools/game-review/live-six-2026-09-30.jsonl`. No new policy changes or relaxed stability thresholds were made from this small sample.

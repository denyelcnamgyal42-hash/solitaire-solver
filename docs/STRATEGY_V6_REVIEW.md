# Version 6: foundation rescue, stock targets and speed

The reviewed real game remains a proven final-position dead end: 664 configurations. Its two later reveals already took the shortest conservative routes from their recorded starting positions. This work does not establish that an earlier policy could have won that deal.

The actionable strategy defect was found in separate simulated games. The normal foundation-safety test could exclude every continuation even when legal foundation placements could expose another hidden card. Previously the app could stop or keep checking stock instead of using those routes.

## Foundation rescue

The normal planner retains the version 4 information preference, 8,000-transition budget and conservative foundation policy. When it has no reveal/win plan or foundation-progress line, the fallback first exhausts the conservative reachable graph, independent of session history. This requires all 52 cards accounted for and fully known stock/waste; unknown tableau cards remain unknown. Limits are 4,000 conservative states and 30,000 transitions. Reaching a reveal/win or a limit prevents a risk exception.

Only after conservative exhaustion does a second search consider all legal foundation placements. It prefers fewer risky placements, then fewer actions; it respects session history and is bounded to 12,000 states and 150,000 transitions. A recommendation is returned only with a complete legal route to a hidden-card observation or win. The route is retained through confirmed moves and stops before an unknown identity. Foundation cards can never be brought back.

The overlay labels this as foundation risk. Exhaustion proves a conservative route is unavailable, not that the selected irreversible move preserves every winning future. Unknown cards and bounded alternative search still prevent a guarantee of optimal play.

## Evaluation

The fixed candidate was compared with version 4 on identical shuffled deals with perfect observations, no hidden-card leakage, unlimited draw-one stock and irreversible foundations. The simulator retains the same known-stock and rescue plans as the app. The separate all-legal dead-end detector is disabled for both sides to isolate action policy.

| Set | Seeds | Version 4 wins | Version 6 wins | Gained | Lost |
| --- | --- | ---: | ---: | ---: | ---: |
| First holdout | 8100-8159 | 23/60 | 44/60 | 21 | 0 |
| Separate confirmation | 9100-9159 | 23/60 | 36/60 | 13 | 0 |
| Combined description | 120 deals | 46/120 | 80/120 | 34 | 0 |

Raw results: [first holdout](benchmarks/strategy-v6-holdout.csv), [separate confirmation](benchmarks/strategy-v6-confirmation.csv). The same candidate was frozen for both sets. The aggregate simulated frequencies were 38.3% versus 66.7%; no near-universal win claim is supported. These are synthetic outcomes, not measured phone win probabilities.

Earlier experiments were rejected: a wider/deeper search tied at 11/40 each, a simple reveal-flexibility score tied at 18/40, and sampled next-card lookahead lost one win (24/60 versus 25/60). They are not the default policy. Version 5 preserves the previously installed expanded-search experiment for historical replay only.

## Stock targets and tracking

For an uninterrupted known draw-one sequence ending in a waste placement, the overlay says `Draw until 7♣ (5 taps)`. Stop at the named card and wait for the next move. The target persists during animation and decrements after a confirmed partial run. Intermediate missed frames can be reconciled only within that exact known sequence; stock order and all intermediate history keys are preserved. Unknown stock, draw-three, recycling, overshoot and unexpected tableau changes do not use this inference.

Confirmed rescue plans persist through intermediate placements. Every actual observation still passes recognition/state checks. Unexpected changes discard continuation and require rescan. The tracker clears stale resynchronization candidates when the known board returns or an invalid frame intervenes.

## Performance and replay

- Unchanged recognized boards reuse their recommendation with updated recognition confidence, only when search settings remain unchanged and the confidence gate passes.
- Known stock runs and checked rescue sequences avoid repeated full searches after each action.
- Beam membership uses identity sets instead of repeatedly comparing whole boards and long move lists. Candidate order and policy are unchanged.
- Frame-change detection exits after the same two qualifying changed pixels, preserving its existing threshold.
- New logs use advisorVersion 6 and count confirmed batched actions, retained plans and unchanged-board reuse. Versions 1-5 retain their decision policies; the earlier `continuedStockPlan` field is accepted as an alias.
- Replay validates physical column positions for retained plans, not just symmetry-normalized search keys. It compares every behavioral recommendation field and separately reports diagnostic search-work counter drift.

A single rotated replay fragment can begin in the middle of a retained plan; export the complete available replay set for predecessor validation.

## Reproduce

```powershell
.\tools\build.ps1 -Tasks @(':core:test','assembleDebug','assembleDebugAndroidTest','lintDebug')
.\tools\build.ps1 -Tasks @(':core:strategyBenchmark','-PbenchmarkStart=8100','-PbenchmarkCount=60','-PbenchmarkPolicy=extended','-PbenchmarkReport=.tools/game-review/recheck-v6.csv')
```

The benchmark's historical `extended` selector now means compare version 4 with the current candidate. Published CSVs preserve each experiment's results without retuning against a held-out set.

## Final validation, 27 September 2026

All 73 core tests passed; APK and Android-test builds passed; lint reported zero errors and 22 existing warnings. Five targeted tests passed on the connected Android 14 phone. The version 6 APK was installed in place and the assistant launched; stored settings and recordings were preserved.

All 43 recent version 5 observations replayed. The 80-observation reviewed version 4 game matched every behavioral recommendation; 26 diagnostic work counts differed and were explicitly reported. The current version 6 observation-local audit changed zero next recommendations on that deal, validated all plans and reproduced each recommendation; slowest first evaluation was 133 ms on this computer. This is not a controlled before/after speed benchmark. The final real-game dead end remains 664 configurations.

Measured on the physical phone: the 11-move ordinary strategy fixture took 3 ms, the two foundation-rescue fixtures took 34 ms and 1,890 ms, and the 5,088-state dead-end fixture took 1,051 ms. These are individual fixture timings, not a guarantee for every board or a controlled percentage speedup. Mean actions across the 120 simulated deals increased from 134.48 to 150.34, partly because more games continued to completion.

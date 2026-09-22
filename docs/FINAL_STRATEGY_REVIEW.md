# Strategy review — 22 September 2026

Version 4 addresses a demonstrated weakness: committing a waste card merely because it fits can block a more useful placement before the remaining stock is known. For draw-one with unlimited redeals, the advisor now prefers learning unknown stock when its best line has not demonstrated a hidden-card reveal, safe foundation progress or a win. Those productive lines still take priority. Once the stock is known, the information preference ends. Finite-redeal and draw-three games retain the prior policy.

This is an improvement supported by simulation, not a promise of near-universal wins or optimal decisions on every turn.

## Paired outcomes

The candidate policy was fixed before the first benchmark. Both advisors received the same shuffled deals, rules, depth and transition budget. Hidden identities were kept in the simulator and supplied only after draws or automatic flips. Neither advisor could access future cards. A separate seed range then confirmed the result without retuning the policy.

| Set | Seeds | Version 3 wins | Version 4 wins | Gained wins | Lost wins |
| --- | --- | ---: | ---: | ---: | ---: |
| Initial unseen set | 1000–1099 | 30/100 | 35/100 | 6 | 1 |
| Separate confirmation | 2000–2099 | 22/100 | 34/100 | 14 | 2 |
| Combined description | 200 deals | 52/200 | 69/200 | 20 | 3 |

Observed simulated win frequency increased from 26% to 34.5%, or 8.5 percentage points. The confirmation set's exact two-sided paired sign test gives p = 0.00418 (14 gains, 2 losses, 84 ties). This is evidence for these simulated rules and perfect observations; it is not a calibrated estimate of this phone game's winning probability. Some individual deals still perform worse. The fixed heuristic/search budgets still miss opportunities.

The cost was more actions: mean actions per deal increased from 99.055 to 130.52. Extra stock draws gather information; they are not permission to cycle a fully known, unchanged stock indefinitely. An integration test checks that the advisor learns a short stock sequence, returns to the deferred waste card, and plays it while preserving tracked history.

Raw outcomes: [initial set](benchmarks/strategy-v4-holdout.csv), [confirmation set](benchmarks/strategy-v4-confirmation.csv). `candidate` columns contain version 4 results. The separate exhaustive dead-end checker is disabled for both benchmark policies to isolate strategy; known-dead-end correctness is tested independently. The original 20-deal smoke sample remains a historical version-1 versus version-3 comparison.

## Performance and compatibility work

- Internal search comparisons use structural state keys instead of repeatedly formatting card names. Pure stock phases compare stock/waste state only; the tableau and foundations do not change during those turns.
- Persistent history keys retain the exact original text format. A frozen serialization oracle and 33,800 state-equivalence comparisons cover column permutations, unknown slots, foundations, finite/unlimited redeals and observation flags. The first 21 benchmark deals reproduced exactly, including action counts, after the structural-key optimization.
- The text-key formatter appends card labels directly to avoid temporary strings. Original recorded observations still replay exactly.
- When the planner already supplies a legal path to an observation or win, the advisor skips a redundant exhaustive dead-end search. That path is evidence of continuation. Positions without such a path still use the existing exhaustive checker; reaching a search budget is never treated as proof of loss.
- New logs use advisorVersion 4. Versions 1–3 retain their prior strategy choices, including version 3's speculative waste placement in a regression fixture.

During development the serial benchmark was interrupted to remove the profiling bottleneck and later resume independent deals in parallel. Completed rows were preserved, and the final CSVs contain each predetermined seed exactly once. No policy weights were tuned against either set.

## Remaining opportunities, in priority order

1. **Handle uncertainty beyond the first reveal.** Current planning stops at an unknown card. Choosing between hidden columns still depends on heuristics, not a proven best continuation. Research on [Monte-Carlo Klondike planning](https://ojs.aaai.org/index.php/ICAPS/article/view/13363) evaluates sampling-based policies. A future candidate could compare possible unseen deals while keeping hypothetical identities separate from recognized observations. It would need independent outcome tests and a phone-sized computation budget; published results do not transfer directly to this ruleset.
2. **Measure live recognition and tracking failures.** Simulations assume perfect observations. Missed actions, a wrong recognized card or discarded stock history can remove the measured benefit. Preserve the confidence gate, make one action per observation, and review complete live logs. The earlier screenshot corpus's 88/100 acceptance is not a held-out accuracy estimate.
3. **Improve how the search budget is shared.** Beam pruning, first-move ordering and a fixed 8,000-transition budget can overlook valuable longer branches. More depth alone is not evidence of better play. Compare budget-allocation alternatives on new fixed deals before changing defaults.
4. **Retain irreversible-foundation discipline.** The safety test is conservative and can miss playable continuations. Relaxing it just because a move is legal could also destroy a winning route. Any exception needs explicit supporting search and separate regression coverage.

## Reproduce

```powershell
.\tools\build.ps1 -Tasks @(':core:test', 'assembleDebug', 'lintDebug')
.\tools\build.ps1 -Tasks @(':core:strategyBenchmark', '-PbenchmarkStart=1000', '-PbenchmarkCount=100', '-PbenchmarkWorkers=4', '-PbenchmarkReport=.tools/game-review/recheck-initial.csv')
.\tools\build.ps1 -Tasks @(':core:strategyBenchmark', '-PbenchmarkStart=2000', '-PbenchmarkCount=100', '-PbenchmarkWorkers=4', '-PbenchmarkReport=.tools/game-review/recheck-confirmation.csv')
```

The benchmark runs independent games concurrently but writes results in seed order. It uses deterministic shuffles and the same search budget per game. The checked-in CSVs permit outcome comparisons without rerunning all games.

Final validation: all 58 core tests and six targeted Android emulator tests passed; the 87-record original replay and version 4 observation-local audit passed; lint reported 0 errors and 22 existing warnings. The version 4 APK was installed in place and launched successfully on the connected Android 14 phone. Live strategy performance still needs recorded game outcomes with recognition in the loop.

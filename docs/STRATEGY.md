# Advisor strategy

Version 6 is the current default; see [the rescue, stock-guidance and performance review](STRATEGY_V6_REVIEW.md). Version 4 introduced the information preference described below. For draw-one with unlimited redeals, it learns unknown stock before speculative placements when no line demonstrates a reveal, safe foundation progress or win. Two fixed unseen sets produced 69/200 simulated wins versus version 3's 52/200, with more stock draws required. See the [final strategy review](FINAL_STRATEGY_REVIEW.md) for raw results, limitations, performance work and remaining opportunities. This is not a measured live-phone win rate.

## Version 3 planning foundation

The advisor now compares sequences of placements instead of spending its entire lookahead on a few stock draws. At the default setting it searches up to ten placement decisions, with a 64-node beam and an 8,000-transition budget. Stock turns still count against the work budget. No plan crosses an unknown-card observation boundary.

The search compresses known stock turns into draw/recycle/play sequences, preserving the exact configured draw count and redeal limit. Every intermediate position respects session history. It retains alternatives for different first moves and revisits a configuration when reached with fewer placement decisions or actions. It uses only observed identities, including previously learned stock order.

The evaluation strongly favors uncovering hidden cards; equally short reveals favor deeper hidden piles. It values safe foundation progress and access to stock cards. King choices are compared through subsequent placements: a King that supports a useful Queen can beat an immediately playable King that fills the only empty column. Small access bonuses are heuristics, not proofs. Known wins outrank other outcomes. Neutral rearrangements need positive follow-up value. Foundation safety remains conservative because this game does not allow taking foundation cards back.

The overlay names the planned objective and action count. Debug shows the actual legal sequence and whether search was truncated. Plans are recalculated after observation; hidden-card flips can change the next recommendation. Search scores are not win probabilities. A bounded search can still miss the best move, and an unknown deal cannot be solved with certainty from its visible cards.

The exhaustive dead-end checker remains separate. It considers all legal foundation placements, including ones excluded by the conservative advisor, and reports a dead end only after exhausting its reachable configurations. An unfinished bounded search is never called a proof.

## Research basis

Bjarnason, Tadepalli and Fern describe stock-turn compression and multi-step search in [Searching Solitaire in Real Time](https://eecs.oregonstate.edu/~afern/papers/solitaire.pdf), particularly section 2.2. Version 3 adapts the stock compression idea with bounded beam search; it does not implement their full nested-rollout solver. Their experiments concern a different ruleset and known hidden cards, so their performance figures do not transfer to this app.

The game publisher's [Klondike strategy guide](https://www.solitairebliss.com/blog/klondike-strategies) supports purposeful reveals and choosing Kings by the cards they can support. Undo/foundation-return advice does not apply to this game.

Blake and Gent's [winnability study](https://doi.org/10.1613/jair.1.17167) distinguishes whether deals have solutions from whether a player can find them. Its thoughtful-game results assume all card identities are known. Neither those results nor our tactical tests establish a live-game win rate for this app.

## Reproducible checks

`StrategyTest` covers choosing a useful King nine draws away, recycling, finite redeal limits, draw-three reachability, deeper-pile preference, a known endgame win, hidden-information boundaries, session history and deterministic transition budgets. Existing foundation, recognition gating and no-loop tests remain in place.

`StrategySimulationTest` compares both advisors on 20 identical seeded deals. The simulator keeps hidden identities separate and supplies them only after draws or automatic flips. This checks legal complete-game behavior and termination with perfect observations; it is a small synthetic smoke sample, not a live win-rate estimate. CSV output is `core/build/reports/strategy-smoke.csv`.

Initial result (seeds 0–19): both planners won 8/20. Version 3 gained a win on seed 6 and lost the old planner's win on seed 11. These results establish neither an overall win-rate improvement nor universal dominance over the old planner. The tactical improvements are demonstrated individually; more game outcomes are needed to assess aggregate performance. The simulator disables the separate dead-end proof checker for both policies, isolating their strategy behavior.

The replay audit uses each observation's own knowledge and history, never future records:

```powershell
.\tools\build.ps1 -Tasks @(':core:replay', ':core:strategyAudit', '-PreplayFile=.tools/game-review/phone-session.jsonl', '-PauditReport=.tools/game-review/strategy-v3-review.md')
```

Advisor versions 1 and 2 retain the old planner for deterministic historical replay; version 3 retains its original stock-placement policy. New app recordings explicitly use version 4 and include the plan, work count and truncation flag. The old 87-record session reproduces unchanged; the current audit validates every planned action, history constraint and replay round trip. Changed recommendations alone do not prove a better outcome for that historical deal.

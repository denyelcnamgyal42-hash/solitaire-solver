# Deterministic solver

`RuleValidator` enforces legality; `MoveGenerator` enumerates legal moves in a fixed order. `StateTransition` returns a new state and stops at unknown flip/draw/new-waste-top boundaries. `FoundationSafety` rejects risky irreversible moves before search expansion.

Aces and twos are safe when legally next. For rank R ≥ 3, both opposite-color foundations must be at least R−1 and the other same-color foundation at least R−2. This is deliberately stricter than the requested baseline. The engine does not relax it merely to uncover a hidden card.

Versions 3 and 4 use `StrategicSearchEngine`: the depth setting allows twice that many placement decisions, width 64, and up to 8,000 simulated transitions. Known draw/recycle sequences consume work but not placement depth. Search stops at hidden-card observation boundaries and preserves alternatives for different first moves. Version 4 additionally prefers learning unknown stock over speculative placements under unlimited draw-one rules, while keeping demonstrated reveals and safe foundation progress first. It is deterministic by work budget and stable ordering, not timing. It does not prove solvability or optimality. The unchanged `SearchEngine` remains available only for replaying versions 1 and 2. See [strategy and evaluation](STRATEGY.md) for the algorithm, research basis, tests and measured limitations.

`StateHasher` uses canonical sorted tableau-column representations, foundations, exact known/unknown stock/waste order, observation status and stock-count knowledge. Equivalent whole King-column relocations are excluded. Session history holds up to 512 prior canonical states to avoid repeated undo/cycling advice. Foundation cards never reappear in search.

`RecommendedMove` contains the vision match score, reason, heuristic score, planned moves, objective, simulated-transition count and a search-truncation flag. The old solver-confidence field is retained for historical replay and is zero for version 3; no win probability is claimed. NO_SAFE_MOVE means this conservative bounded search found no acceptable progress, not that the deal is proven lost.

The user-facing name for NO_SAFE_MOVE is **NO MOVE FOUND**, with an explicit search-limit explanation. The overlay no longer displays the unvalidated solver percentage. A completed deal displays **GAME COMPLETE**.

## Known-stock dead-end check

`DeadEndChecker` runs when all 52 cards are accounted for, the stock count and every stock/waste identity are known, the observation is valid, and any finite redeal count is known. If strategic planning already found a legal route to an observation or win, the redundant dead-end check is skipped. Hidden tableau identities may remain unknown. A missing/partial/uncertain state cannot establish a dead end.

This breadth-first traversal uses all legal moves and canonical state hashing, without session-history exclusions, beam pruning, or foundation-safety pruning. Reaching any hidden-card flip or a win returns CONTINUATION_FOUND. It never invents a hidden card. Only exhaustion of the complete reachable graph returns DEAD_END. Budget limits (12,000 configurations or 150,000 transitions) return INCONCLUSIVE and retain ordinary heuristic advice. Node/transition bounds are deterministic, preserving replay results; processing stays off the UI thread.

The overlay displays **DEAD END DETECTED** only for an exhausted graph and explains that the result depends on the recognized board and rules, with a rescan prompt. Debug shows the number of exhausted configurations. `RecommendedMove.exhaustedStates` and EXHAUSTIVE_DEAD_END retain this evidence in logs. This establishes a dead end from the current position, not that the initial deal was unwinnable. The checker does not recommend foundation moves rejected by the normal safety policy; it merely includes them when checking whether a dead-end claim is justified.

Replay files serialize state, rules, search depth, threshold, visited-state exclusions and expected recommendation. `:core:replay` reproduces and checks recommendations exactly. Old records default to advisorVersion 1 (without the dead-end check); version 2 adds that check; version 3 adds strategic stock planning; new app records explicitly use version 4 with the information preference. Versions 1–3 retain their original strategy behavior. Unknown versions are rejected.

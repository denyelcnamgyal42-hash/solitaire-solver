# Deterministic solver

`RuleValidator` enforces legality; `MoveGenerator` enumerates legal moves in a fixed order. `StateTransition` returns a new state and stops at unknown flip/draw/new-waste-top boundaries. `FoundationSafety` rejects risky irreversible moves before search expansion.

Aces and twos are safe when legally next. For rank R ≥ 3, both opposite-color foundations must be at least R−1 and the other same-color foundation at least R−2. This is deliberately stricter than the requested baseline. The engine does not relax it merely to uncover a hidden card.

Depth 1 is the fast advisor. Greater depths perform beam search, limited to 2,500 visited states, width 64 and depth 12. It is deterministic by node budget and stable ordering, not by timing. It does not prove solvability. Heuristics prioritize revealing hidden cards, useful empty columns, waste plays, safe foundation progress and useful lookahead. No-progress rearrangements are suppressed. Draw/recycle may be proposed when they advance available information.

`StateHasher` uses canonical sorted tableau-column representations, foundations, exact known/unknown stock/waste order, observation status and stock-count knowledge. Equivalent whole King-column relocations are excluded. Session history holds up to 512 prior canonical states to avoid repeated undo/cycling advice. Foundation cards never reappear in search.

`RecommendedMove` contains the vision match score, a heuristic solver confidence, reason and score. Solver confidence is not a probability of winning. RESCAN_REQUIRED carries zero solver confidence. NO_SAFE_MOVE means this conservative bounded search found no acceptable progress, not that the deal is proven lost.

The user-facing name for NO_SAFE_MOVE is **NO MOVE FOUND**, with an explicit search-limit explanation. The overlay no longer displays the unvalidated solver percentage. A completed deal displays **GAME COMPLETE**.

## Known-stock dead-end check

Before heuristic advice, `DeadEndChecker` runs when all 52 cards are accounted for, the stock count and every stock/waste identity are known, the observation is valid, and any finite redeal count is known. Hidden tableau identities may remain unknown. A missing/partial/uncertain state cannot establish a dead end.

This breadth-first traversal uses all legal moves and canonical state hashing, without session-history exclusions, beam pruning, or foundation-safety pruning. Reaching any hidden-card flip or a win returns CONTINUATION_FOUND. It never invents a hidden card. Only exhaustion of the complete reachable graph returns DEAD_END. Budget limits (12,000 configurations or 150,000 transitions) return INCONCLUSIVE and retain ordinary heuristic advice. Node/transition bounds are deterministic, preserving replay results; processing stays off the UI thread.

The overlay displays **DEAD END DETECTED** only for an exhausted graph and explains that the result depends on the recognized board and rules, with a rescan prompt. Debug shows the number of exhausted configurations. `RecommendedMove.exhaustedStates` and EXHAUSTIVE_DEAD_END retain this evidence in logs. This establishes a dead end from the current position, not that the initial deal was unwinnable. The checker does not recommend foundation moves rejected by the normal safety policy; it merely includes them when checking whether a dead-end claim is justified.

Replay files serialize state, rules, search depth, threshold, visited-state exclusions and expected recommendation. `:core:replay` reproduces and checks recommendations exactly. Old records default to advisorVersion 1 (without the dead-end check); new app records explicitly use advisorVersion 2. Unknown versions are rejected. Changes to other heuristics may intentionally change old replay expectations; inspect differences before updating fixtures.

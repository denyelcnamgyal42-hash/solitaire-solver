# Deterministic solver

`RuleValidator` enforces legality; `MoveGenerator` enumerates legal moves in a fixed order. `StateTransition` returns a new state and stops at unknown flip/draw/new-waste-top boundaries. `FoundationSafety` rejects risky irreversible moves before search expansion.

Aces and twos are safe when legally next. For rank R ≥ 3, both opposite-color foundations must be at least R−1 and the other same-color foundation at least R−2. This is deliberately stricter than the requested baseline. The engine does not relax it merely to uncover a hidden card.

Depth 1 is the fast advisor. Greater depths perform beam search, limited to 2,500 visited states, width 64 and depth 12. It is deterministic by node budget and stable ordering, not by timing. It does not prove solvability. Heuristics prioritize revealing hidden cards, useful empty columns, waste plays, safe foundation progress and useful lookahead. No-progress rearrangements are suppressed. Draw/recycle may be proposed when they advance available information.

`StateHasher` uses canonical sorted tableau-column representations, foundations, exact known/unknown stock/waste order, observation status and stock-count knowledge. Equivalent whole King-column relocations are excluded. Session history holds up to 512 prior canonical states to avoid repeated undo/cycling advice. Foundation cards never reappear in search.

`RecommendedMove` contains the vision match score, a heuristic solver confidence, reason and score. Solver confidence is not a probability of winning. RESCAN_REQUIRED carries zero solver confidence. NO_SAFE_MOVE means this conservative bounded search found no acceptable progress, not that the deal is proven lost.

Replay files serialize state, rules, search depth, threshold, visited-state exclusions and expected recommendation. `:core:replay` reproduces and checks recommendations exactly. Changes to heuristics may intentionally change old replay expectations; inspect differences before updating fixtures.

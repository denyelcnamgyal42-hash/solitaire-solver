# Target-specific templates

Required PNG names: rank_A, rank_2 through rank_10, rank_J, rank_Q, rank_K; suit_spades, suit_clubs, suit_diamonds, suit_hearts; slot_empty and slot_back.

Optional variants use `__name` suffixes, e.g. `rank_A__red.png`, `slot_back__strip.png`. Capture each empty slot style as `slot_empty__foundation.png`, etc. Rank/suit images must use the exact normalized corner crops configured in calibration; slot images contain the whole slot. The back-strip variant contains just the exposed back strip.

No artwork is fabricated or bundled as a purported match for the target. Until you add real templates the assistant reports missing templates and does not recommend moves. See tools/template_builder and docs/VISION.md.

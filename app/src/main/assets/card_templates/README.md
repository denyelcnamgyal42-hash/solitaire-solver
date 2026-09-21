# Target-specific templates

Required PNG names: rank_A, rank_2 through rank_10, rank_J, rank_Q, rank_K; suit_spades, suit_clubs, suit_diamonds, suit_hearts; slot_empty and slot_back.

Optional variants use `__name` suffixes, e.g. `rank_A__red.png`, `slot_back__strip.png`. Capture each empty slot style as `slot_empty__foundation.png`, etc. Rank/suit images must use the exact normalized corner crops configured in calibration; slot images contain the whole slot. The back-strip variant contains just the exposed back strip.

The bundled PNGs are card-only crops from the user's supplied screenshots, including reviewed color, antialiasing and card-back variants. No account UI is included. `target_profile.json` contains the corresponding normalized layout. Use tools/template_builder/target_profile.py to reproduce these assets when the original local screenshot set is present. Missing required labels still block recommendations.

# Rules

Default `GameRules(drawCount=1, maxRedeals=null, kingsOnlyEmpty=true)`.

Target-game confirmation (2026-09-21): the user's in-game rules screenshots confirm a standard 52-card deck, seven tableau columns, suit foundations ascending Ace to King, descending alternating-color tableau sequences, movable single cards/groups, King-led empty-column fills, and unlimited passes through the stock. The user explicitly confirmed that foundation cards cannot return to the tableau. These match the implemented defaults/legality. The displayed stock rule does not specify the draw count; draw-one remains the observed/default setting. No directional right-to-left restriction is stated in the supplied rules.

Seven columns build down by exactly one rank with alternating colors. Only an ordered face-up suffix may move. An empty column accepts a King. A column containing hidden cards and no visible card must be flipped before accepting cards. Flip prediction marks an observation boundary; the hidden card remains unknown until seen.

Four suit foundations build Ace through King. Foundation-to-tableau moves are absent from the move enum, generator and transition engine. Session tracking also rejects decreasing foundation ranks until Reset Game.

Only the last waste card is playable. Stock list index 0 is the next draw; drawn cards append to the waste bottom-to-top list. Draw-3 leaves only the last drawn card playable. Recycle converts the bottom-to-top waste order to the next-to-last stock order without reversing that list. Each recycle consumes one redeal. `null` is unlimited; zero disables recycling. Finite redeals are not proposed if the previous count is unknown.

Draw count supports 1, 2 or 3. Unlimited redeal counts do not affect state hashing; finite counts do. A move into foundation is legal only if its suit foundation is exactly one rank lower. Strategic safety is stricter than legality; see SOLVER.md.

Core validation rejects duplicate physical cards, cards already represented in a foundation, unordered face-up sequences, invalid confidence and more than 52 cards. Partial test/search states may account for fewer than 52. Vision additionally checks deck totals where both stock and waste are empty. Unknown stock/waste quantities are represented conservatively until observed exhaustion establishes the remaining pile size.

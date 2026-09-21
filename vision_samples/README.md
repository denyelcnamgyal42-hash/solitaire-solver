# Local screenshots for target-game validation

The supplied 100 JPEGs have been used to build the bundled game profile and card templates. Fourteen hand-reviewed cases are described in `cases.json`. See [target validation](../docs/TARGET_VALIDATION.md) for measured results and remaining limitations. Original images stay local and are excluded from Git and the application APK (they are included only in the local test APK).

Place original-resolution portrait PNG screenshots here (no resizing):

1. `initial.png`: fresh deal, all seven columns, stock, waste and four foundations visible.
2. `midgame.png`: several overlapping face-up sequences, some hidden strips, and an empty column.
3. `stock_before.png`, `stock_after.png`, `stock_empty.png`, `stock_recycled.png`: consecutive draw/recycle observations.
4. `move_before.png`, `move_after.png`: a stack move exposing a hidden card, then `flipped.png` after turning it up.
5. Additional boards exposing every rank and suit, a card back, and each empty-slot appearance.

Keep the same artwork/theme and display scale. Crop out or cover account controls before sharing, but keep board pixels and dimensions unchanged. Samples stay local and are ignored by Git. Raw screen captures are never recorded by the application.

For another theme or layout, add matching samples and templates and repeat validation before using advice.

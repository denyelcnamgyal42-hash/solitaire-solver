# Vision and calibration

The parser uses OpenCV 4.11 template correlation, grayscale normalization, Otsu thresholding, Canny border detection, contour-based board proposal, and red/black pixel checks. No OCR, neural model, external AI, or network is used.

1. `BoardDetector` proposes the largest saturated board-like region. It is a proposal, not an automatic trust decision.
2. `BoardGeometry` stores a screen-relative board crop and board-relative stock/waste/foundation/tableau rectangles. Coordinates are fractions rounded to pixel boundaries.
3. `CardDetector` locates horizontal border candidates in each column. The calibrated column top is also a candidate. `TableauDetector` classifies exposed faces and back strips; unrecognized borders fail the parse.
4. Rank/suit crops are relative to the full card. Otsu foreground bounds trim glyph margins; contrast normalization, proportional padding, 32×48 grayscale resizing and light smoothing preserve antialiased strokes. Matching uses normalized correlation with a minimum winner margin of .04 across distinct labels. Variants of one label do not compete as separate identities.
5. Color verification rejects suit/color contradictions. Empty/back classification combines a structural correlation floor with normalized RGB histogram agreement. Appearance templates are required; ambiguous occupancy is not treated as empty.
6. Confidence gates, visible sequence checks, duplicate detection, foundation accounting and repeated frame stability precede the solver.

Template matching reference: https://docs.opencv.org/4.11.0/d4/dc6/tutorial_py_template_matching.html

## Templates

Required labels are all 13 `rank_*` labels, four `suit_*` labels, `slot_empty` and `slot_back`. Files are PNGs in `app/src/main/assets/card_templates`. Variants use `__suffix`, such as `rank_10__red.png`, `slot_empty__foundation.png` or `slot_back__strip.png`. The tool exports originals; Android performs the same normalization on templates and queries.

Use exact calibrated rank/suit crops, not tightly trimmed glyphs unless the calibration also uses that tight crop. A face-up stack must expose both crop regions. If the game places suit next to rank horizontally, change the suit rectangle accordingly. If symbols are hidden, the assistant must refuse the parse. Back-strip variants should match the actually exposed strip dimensions; full card-back templates serve the stock.

Foundation rectangles are mapped in ♠, ♣, ♦, ♥ order. Empty slot glyphs and background patterns can differ, so provide variants for each appearance. Test every rank/suit, theme and scale rather than lowering the threshold to hide a mismatch.

## Confidence

HIGH ≥ .92; MEDIUM ≥ .80; UNSAFE below .80. Default accepted minimum is .92; users may raise it or lower it to .80. Ambiguous matches are capped below .80. These scores are correlations, not statistical accuracy estimates. Hidden/empty slot detection remains conservative at .92.

## Target fixtures

See `vision_samples/README.md`. Add `vision_samples/cases.json`, an array of objects containing `image`, `settings` (the SettingsStore JSON including verified geometry), and `cards` (every visible detected card as a glyph string, including foundation tops and waste, e.g. `"A♠"`). The Android test APK loads these files as assets, uses the real application templates and compares recognized cards. Fixtures are only in the test APK, never the distributed app. This suite skips explicitly when cases.json is absent.

The supplied theme now includes a normalized profile and reviewed real-image cases. Its rank is at the top left and suit at the top right. Hidden-card spacing is approximately .2814 card widths; face-up spacing is .3729 widths. The calibrated spacing path avoids counting decorative back borders as separate cards. Very compressed back-strip layouts remain deliberately rejected when they cannot be resolved confidently. See TARGET_VALIDATION.md for the measured results. Corpus acceptance is not an independently labeled accuracy measurement; exact card checks use the separately reviewed cases.

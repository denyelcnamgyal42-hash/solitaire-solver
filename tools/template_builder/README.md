# Offline template builder

```powershell
python -m venv .venv
.\.venv\Scripts\python -m pip install -r tools/template_builder/requirements.txt
.\.venv\Scripts\python tools/template_builder/template_builder.py inspect vision_samples/initial.png --output inspected.png
.\.venv\Scripts\python tools/template_builder/template_builder.py crop vision_samples/initial.png --rect 24 320 48 354 --name rank_A
.\.venv\Scripts\python tools/template_builder/template_builder.py crop vision_samples/initial.png --rect .04 .20 .065 .225 --normalized --name suit_spades
```

The coordinates above are examples, not coordinates for your game. `inspect` saves a pixel-coordinate grid; it does not open a GUI. `crop` takes left/top/right/bottom, checks image boundaries, and writes a PNG to `app/src/main/assets/card_templates/` by default. Use `--output-dir` to select a different folder. Existing files with the same label are replaced.

For each rank, crop the exact corner ROI defined by calibration. Repeat for each suit. Export a whole empty slot and whole card back; add `slot_empty__waste`, `slot_empty__foundation`, and `slot_back__strip` variants when needed. Rank variants for colors can be named `rank_A__red` and `rank_A__black`. All variants must match the same normalized ROI convention.

Required rank filenames: `rank_A.png`, `rank_2.png` … `rank_10.png`, `rank_J.png`, `rank_Q.png`, `rank_K.png`.

Required suit filenames: `suit_spades.png`, `suit_clubs.png`, `suit_diamonds.png`, `suit_hearts.png`.

Rebuild/reinstall the Android app after adding assets, then analyze screenshots in Debug and run the screenshot fixture suite. Test tooling with `python -m unittest discover -s tools/template_builder`. No screenshot is uploaded anywhere.

## Supplied game profile

With the original 100 JPEGs present in `vision_samples`, run `python tools/template_builder/fixture_cases.py` to regenerate the reviewed card-corner templates, `target_profile.json`, and fourteen fixture descriptions. This uses manually reviewed coordinates and labels specific to this corpus. `index_samples.py` creates local contact sheets in `.tools/sample_review`; `check_target.py` is a desktop diagnostic, not a substitute for the native Android fixture tests. These scripts require the supplied filenames and layout. The generic `inspect` and `crop` commands above work with other screenshots.

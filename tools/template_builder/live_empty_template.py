"""Extract only the reviewed empty second column from the local phone fixture."""
from pathlib import Path
import cv2

root = Path(__file__).resolve().parents[2]
image = cv2.imread(str(root / "vision_samples/phone-empty-column.png"))
if image is None or image.shape[:2] != (2400, 1080):
    raise SystemExit("Expected the reviewed 1080x2400 phone-empty-column.png fixture")
# Full-resolution pixels preserve the live game's texture/color distribution.
slot = image[1050:1226, 212:330]
target = root / "app/src/main/assets/card_templates/slot_empty__live_column2.png"
assert cv2.imwrite(str(target), slot)
print(target)

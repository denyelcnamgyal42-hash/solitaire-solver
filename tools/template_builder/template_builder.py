"""Offline screenshot inspection and exact ROI template export."""
import argparse
from pathlib import Path
import cv2

ROOT = Path(__file__).resolve().parents[2]

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="command", required=True)
    inspect = commands.add_parser("inspect")
    inspect.add_argument("image", type=Path)
    inspect.add_argument("--output", type=Path, default=Path("inspected.png"))
    crop = commands.add_parser("crop")
    crop.add_argument("image", type=Path)
    crop.add_argument("--rect", type=float, nargs=4, required=True, metavar=("LEFT","TOP","RIGHT","BOTTOM"))
    crop.add_argument("--normalized", action="store_true")
    crop.add_argument("--name", required=True)
    crop.add_argument("--output-dir", type=Path, default=ROOT / "app/src/main/assets/card_templates")
    args = parser.parse_args()
    image = cv2.imread(str(args.image))
    if image is None:
        parser.error(f"Cannot read {args.image}")
    height, width = image.shape[:2]
    if args.command == "inspect":
        print(f"{width}x{height}; coordinates: left, top, right, bottom")
        for x in range(0,width,max(1,width//10)):
            cv2.line(image,(x,0),(x,height-1),(0,180,255),1)
            cv2.putText(image,str(x),(x+2,24),cv2.FONT_HERSHEY_SIMPLEX,.5,(0,0,255),1)
        for y in range(0,height,max(1,height//10)):
            cv2.line(image,(0,y),(width-1,y),(0,180,255),1)
            cv2.putText(image,str(y),(2,y+20),cv2.FONT_HERSHEY_SIMPLEX,.5,(0,0,255),1)
        args.output.parent.mkdir(parents=True,exist_ok=True)
        if not cv2.imwrite(str(args.output),image):
            parser.error("Could not write inspection image")
        print(args.output)
    else:
        rect=args.rect
        if args.normalized:
            rect=[rect[0]*width,rect[1]*height,rect[2]*width,rect[3]*height]
        left,top,right,bottom=map(int,rect)
        if not (0<=left<right<=width and 0<=top<bottom<=height):
            parser.error("Crop must be nonempty and inside screenshot")
        if Path(args.name).name!=args.name or not args.name.startswith(("rank_","suit_","slot_")):
            parser.error("Name must be a simple rank_, suit_, or slot_ label")
        args.output_dir.mkdir(parents=True,exist_ok=True)
        output=args.output_dir/(args.name.removesuffix(".png")+".png")
        if not cv2.imwrite(str(output),image[top:bottom,left:right]):
            parser.error("Could not write template")
        print(output)

if __name__ == "__main__":
    main()

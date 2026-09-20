"""Create local board-only contact sheets for screenshot review (no source changes)."""
from pathlib import Path
import re
import json
import cv2
import numpy as np

root=Path(__file__).resolve().parents[2]
def order(path):
    match=re.search(r'at (\d+)\.(\d+)\.(\d+) AM(?: \((\d+)\))?',path.name)
    return tuple(int(x or 0) for x in match.groups()) if match else (0,0,0,0)
files=sorted((root/'vision_samples').glob('*.jpeg'),key=order)
out=root/'.tools/sample_review'
out.mkdir(parents=True,exist_ok=True)
index=[]
for page in range((len(files)+19)//20):
    sheet=np.full((4*265,5*270,3),245,dtype=np.uint8)
    for pos,path in enumerate(files[page*20:page*20+20]):
        frame=cv2.imread(str(path))
        number=page*20+pos
        index.append({'id':number,'file':path.name,'width':frame.shape[1],'height':frame.shape[0]})
        crop=frame[410:900]
        thumb=cv2.resize(crop,(270,245))
        x=(pos%5)*270;y=(pos//5)*265
        sheet[y+20:y+265,x:x+270]=thumb
        cv2.putText(sheet,f'{number:03d}',(x+4,y+16),cv2.FONT_HERSHEY_SIMPLEX,.5,(0,0,0),1)
    cv2.imwrite(str(out/f'page_{page}.jpg'),sheet)
(out/'index.json').write_text(json.dumps(index,indent=2),encoding='utf-8')
print(f'{len(files)} screenshots; {out}')

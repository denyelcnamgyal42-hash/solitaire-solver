"""Diagnostic parity implementation for reviewing native matcher inputs offline."""
import json
import cv2
import numpy as np
from target_profile import root,files,settings

def norm(image,symbol=False):
    gray=cv2.cvtColor(image,cv2.COLOR_BGR2GRAY)
    if symbol:
        binary=cv2.threshold(gray,0,255,cv2.THRESH_BINARY|cv2.THRESH_OTSU)[1]
        ink=cv2.findNonZero(255-binary)
        if ink is not None:
            x,y,w,h=cv2.boundingRect(ink)
            gray=cv2.normalize(gray,None,0,255,cv2.NORM_MINMAX)
            pad=max(1,int(max(w,h)*.12+.5))
            gray=cv2.copyMakeBorder(gray[y:y+h,x:x+w],pad,pad,pad,pad,cv2.BORDER_CONSTANT,value=255)
        resized=cv2.resize(gray,(32,48),interpolation=cv2.INTER_LINEAR)
        return cv2.GaussianBlur(resized,(3,3),.7)
    resized=cv2.resize(gray,(32,48),interpolation=cv2.INTER_AREA)
    return cv2.threshold(resized,0,255,cv2.THRESH_BINARY|cv2.THRESH_OTSU)[1]
bank={p.stem:norm(cv2.imread(str(p)),p.stem.startswith(('rank_','suit_'))) for p in (root/'app/src/main/assets/card_templates').glob('*.png')}
def histogram(image):
    counts=cv2.calcHist([image],[0,1,2],None,[4,4,4],[0,256,0,256,0,256]).flatten()
    return counts/counts.sum()
histograms={p.stem:histogram(cv2.imread(str(p))) for p in (root/'app/src/main/assets/card_templates').glob('slot_*.png')}
def match(image,prefix):
    query=norm(image,prefix!='slot_')
    scored=sorted([(name,float(cv2.matchTemplate(query,t,cv2.TM_CCOEFF_NORMED)[0,0])) for name,t in bank.items() if name.startswith(prefix)],key=lambda x:-x[1])
    if prefix=='slot_':
        hist=histogram(image)
        scored=sorted([(name,float(np.sum(np.sqrt(hist*histograms[name]))) if score>.3 else 0) for name,score in scored],key=lambda x:-x[1])
    name,score=scored[0]
    second=next((s for n,s in scored if n.split('__')[0]!=name.split('__')[0]),0)
    return name.split('__')[0],max(0,min(score,.79 if score-second<.04 else 1))
def classify(image,x,y):
    r,rc=match(image[y+2:y+22,x+2:x+23],'rank_')
    s,sc=match(image[y+2:y+18,x+43:x+57],'suit_')
    return r[5:]+{'spades':'S','clubs':'C','diamonds':'D','hearts':'H'}[s[5:]],min(rc,sc)
def column(image,x):
    slot=match(image[525:613,x:x+59],'slot_')
    face=classify(image,x,525)
    if slot[0]=='slot_empty' and slot[1]>=.92 and slot[1]>face[1]:
        return [],[]
    edges=cv2.Canny(cv2.cvtColor(image[525:1035,x:x+59],cv2.COLOR_BGR2GRAY),60,150)
    rows=[]
    for y in range(edges.shape[0]):
        if np.count_nonzero(edges[y,59//8:59*7//8])>59*.5 and (not rows or y-rows[-1]>59*.09):
            rows.append(y)
    tops=[525]+[525+y for y in rows if y>59*.1]
    cards=[];errors=[];last=-88;visible=False
    for y in tops:
        if y+88>1035 or y-last<59*.1:
            continue
        if last>=0 and y-last>=88*.9:
            break
        candidates=sorted([(classify(image,x,y+d),y+d) for d in range(-2,3) if y+d>=525],key=lambda x:-x[0][1])
        (label,confidence),aligned=candidates[0]
        if confidence>=.8:
            cards.append((label,round(confidence,3),aligned));visible=True;last=y
            if confidence<.92:errors.append(f'low {label} {confidence:.2f}')
        else:
            following=next((v for v in tops if v>y+59*.08),y+88)
            back=match(image[y:y+max(1,min(following-y,88)),x:x+59],'slot_')
            if back[0]=='slot_back' and back[1]>=.92 and not visible:
                cards.append(('?',round(back[1],3),y));last=y
            else:errors.append(f'unknown@{y} best{label}:{confidence:.2f},slot{back}')
    return cards,errors

def spaced(image,x):
    slot=match(image[525:613,x:x+59],'slot_');face=classify(image,x,525)
    if slot[0]=='slot_empty' and slot[1]>=.92 and slot[1]>face[1]:return [],[]
    edges=cv2.Canny(cv2.cvtColor(image[525:1035,x:x+59],cv2.COLOR_BGR2GRAY),60,150)
    rows=[525+y for y in range(edges.shape[0]) if np.count_nonzero(edges[y,59//8:59*7//8])>59*.5]
    top=525;hidden=0;visible=False;cards=[];errors=[]
    while top+88<=1035:
        candidates=sorted([(classify(image,x,top+d),top+d) for d in range(-2,3) if top+d>=525],key=lambda v:-v[0][1])
        (label,confidence),aligned=candidates[0]
        if confidence>=.8:
            cards.append((label,round(confidence,3),aligned));visible=True
            if confidence<.92:errors.append(f'low {label}:{confidence:.3f}')
            following=aligned+22
            if not any(abs(v-following)<=3 for v in rows):break
            top=following
        elif not visible:
            following=525+int((hidden+1)*16.6+.5)
            backs=[match(image[top:following+d,x:x+59],'slot_') for d in [-1,0,1]]
            back=max((b for b in backs if b[0]=='slot_back'),key=lambda v:v[1],default=('',0))
            if back[1]<.92:
                errors.append(f'back@{top}:{back[1]:.3f}');break
            cards.append(('?',round(back[1],3),top));hidden+=1;top=following
        else:
            errors.append(f'face@{top}:{label}:{confidence:.3f}');break
    return cards,errors

if __name__=='__main__':
    reports=[]
    for i,path in enumerate(files):
        image=cv2.imread(str(path))
        result=[];errors=[]
        for col,x in enumerate([38,106,173,241,308,376,443]):
            cards,issues=spaced(image,x);result.append(cards);errors.extend([f'c{col+1} {e}' for e in issues])
        reports.append({'id':i,'columns':result,'errors':errors})
    (root/'.tools/sample_review/recognition.json').write_text(json.dumps(reports,indent=2),encoding='utf-8')
    for r in reports[:12]:
        print(r['id'],[[c[0] for c in col] for col in r['columns']],r['errors'])
    print('No tableau errors:',sum(not r['errors'] for r in reports),'/',len(reports))

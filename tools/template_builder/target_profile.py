"""Build reviewed card-corner assets and a calibrated profile from the supplied theme."""
from pathlib import Path
import json
import cv2
from index_samples import files,root

out=root/'app/src/main/assets/card_templates'
out.mkdir(parents=True,exist_ok=True)
def frame(i):
    return cv2.imread(str(files[i]))
def export(name,image):
    assert image is not None and image.size
    cv2.imwrite(str(out/(name+'.png')),image)

# Manually read anchors: id, card left, card top. Width=59, height=88.
anchors={'A':(0,376,420),'2':(9,106,420),'3':(6,106,420),'4':(11,106,420),
         '5':(8,106,420),'6':(10,106,420),'7':(7,106,420),'8':(14,106,420),
         '9':(71,106,420),'10':(26,106,420),'J':(5,106,420),'Q':(28,106,420),'K':(3,38,525)}
for rank,(i,x,y) in anchors.items():
    export('rank_'+rank,frame(i)[y+2:y+22,x+2:x+23])
for rank,(i,x,y) in {'A':(22,308,591),'2':(11,241,420)}.items():
    export(f'rank_{rank}__black',frame(i)[y+2:y+22,x+2:x+23])
# Independently reviewed tableau glyphs include the red/black antialiasing variants.
for x,sequence,start in [(38,['QC','JH','10S','9D','8S','7H','6C','5D','4C','3H'],525),
                         (106,['KC','QH','JS','10D','9S','8H','7C','6H','5S','4H'],542)]:
    for offset,card in enumerate(sequence):
        y=start+22*offset
        export(f'rank_{card[:-1]}__tableau{card[-1]}',frame(11)[y+2:y+22,x+2:x+23])
for suit,(i,x,y) in {'spades':(6,106,420),'clubs':(5,106,420),'diamonds':(8,106,420),'hearts':(0,106,542)}.items():
    export('suit_'+suit,frame(i)[y+2:y+18,x+43:x+57])
for suit,y in {'clubs':525,'hearts':547,'spades':569,'diamonds':591}.items():
    export(f'suit_{suit}__tableau',frame(11)[y+2:y+18,38+43:38+57])
export('slot_back',frame(0)[420:508,38:97])
for i in [6,20,40,70,97]:
    export(f'slot_back__stock{i}',frame(i)[420:508,38:97])
for col,x in enumerate([106,173,241,308,376,443]):
    for depth in range([1,2,3,4,5,5][col]):
        y=525+round(depth*16.6)
        for h in [16,17]:
            export(f'slot_back__strip{col}_{depth}_{h}',frame(0)[y:y+h,x:x+59])
for i in [0,21,54,90]:
    export(f'slot_empty__waste{i}',frame(i)[420:508,106:165])
for col,x in enumerate([241,308,376,443]):
    export(f'slot_empty__foundation{col}',frame(56)[420:508,x:x+59])
for i,col in [(24,5),(24,6),(26,1),(26,5),(53,0),(57,4),(61,1)]:
    x=[38,106,173,241,308,376,443][col]
    export(f'slot_empty__column{col}_{i}',frame(i)[525:613,x:x+59])
export('slot_empty__recycle',frame(24)[420:508,38:97])
def rect(x,y,w=59,h=88):
    return [x/540,(y-410)/625,(x+w)/540,(y+h-410)/625]
settings={'draw':1,'redeals':-1,'threshold':.92,'hz':2,'depth':5,
          'geometry':{'board':[0,410/1200,1,1035/1200],
                      'stock':rect(38,420),'waste':rect(106,420),
                      'foundations':[rect(x,420) for x in [241,308,376,443]],
                      'tableau':[rect(x,525,h=510) for x in [38,106,173,241,308,376,443]],
                      'rank':[2/59,2/88,23/59,22/88],'suit':[43/59,2/88,57/59,18/88],
                      'cardAspect':88/59,'calibrated':True,'frameAspect':540/1200,
                      'hiddenStep':16.6/59,'faceUpStep':22/59}}
(root/'app/src/main/assets/target_profile.json').write_text(json.dumps(settings,indent=2),encoding='utf-8')
(root/'.tools/sample_review/settings.json').write_text(json.dumps(settings,indent=2),encoding='utf-8')
print('Exported reviewed templates and target profile')

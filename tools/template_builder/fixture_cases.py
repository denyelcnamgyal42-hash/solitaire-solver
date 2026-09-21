"""Reviewed real-image expected visible cards, independent of matcher output."""
import json
from target_profile import root,files,settings

reviewed={
    0:'AD QD JH 7D 5C 5H 4S 3H',
    1:'AD QD JH 7D 5C 5H 4S 3H 8D 7C',
    2:'AD QD JH 7D 5C 5H 4S 3H 8D 7C KS',
    4:'4D AD KS QD JH 7D 5C 5H 4S 3H 8D 7C 4C',
    5:'JC AD KS QD JH 7D 5C 5H 4S 3H 8D 7C 4C',
    6:'3S AD KS QD JH 7D 5C 5H 4S 3H 8D 7C 4C',
    7:'7S AD KS QD JH 7D 5C 5H 4S 3H 8D 7C 4C',
    8:'5D AD KS QD JH 7D 5C 5H 4S 3H 8D 7C 4C',
    9:'2D AD KS QD JH 7D 5C 5H 4S 3H 8D 7C 4C',
    10:'6D AD KS QD JH 7D 5C 5H 4S 3H 8D 7C 4C',
    24:'9S 7C 8D 8H KS QH JC 10H 9C KH QC JH 10C 9D 8C KD QS JD 10S 9H KC QD JS 10D',
    22:'QC KC 8D 4C AS 8H 9S',
    56:'AD 4D AH 2H KS 2S 6H',
    97:'10D 8D QS KS 9S 7C 8C',
}
suits={'S':'♠','C':'♣','D':'♦','H':'♥'}
cases=[{'image':files[i].name,'settings':settings,'cards':[c[:-1]+suits[c[-1]] for c in cards.split()]} for i,cards in reviewed.items()]
(root/'vision_samples/cases.json').write_text(json.dumps(cases,indent=2,ensure_ascii=False),encoding='utf-8')
print(f'{len(cases)} reviewed target fixtures')

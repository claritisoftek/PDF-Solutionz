"""Verify the feature catalog, palette contrast and test corpus without runtime dependencies."""
import json
import pathlib
import zipfile
root = pathlib.Path(__file__).parent
catalog = json.loads((root / 'features.json').read_text(encoding='utf8'))
def luminance(rgb):
    channels = [int(rgb[i:i+2],16)/255 for i in (1,3,5)]
    return sum(w*(v/12.92 if v<=.04045 else ((v+.055)/1.055)**2.4)
               for w,v in zip((.2126,.7152,.0722),channels))
keys = [key for group in catalog['groups'].values() for key in group]
assert len(keys)==len(set(keys))==29 and catalog['name']=='PDF Solutionz'
for mode,colors in catalog['theme'].items():
    for ink,paper in [('ink','surface'),('ink','canvas'),('muted','canvas'),('muted','surface'),
                      ('onAccent','accent'),('accent','surface'),('accent','canvas'),('accent','tint')]:
        a,b=sorted([luminance(colors[x]) for x in (ink,paper)])
        ratio=(b+.05)/(a+.05)
        print(mode,ink,paper,round(ratio,2))
        assert ratio>=4.5
for ext in ['docx','xlsx','pptx']:
    with zipfile.ZipFile(root/'fixtures'/('sample.'+ext)) as source:
        assert source.testzip() is None
print('PASS feature IDs, contrast, fixture archives')

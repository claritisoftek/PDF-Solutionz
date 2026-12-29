"""Produce the same Office skeletons for both installers, from standard XML parts."""
import json
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED

def build(folder):
    target = Path(folder)
    target.mkdir(exist_ok=True, parents=True)
    root = Path(__file__).parent
    for name in ('features.json','office.json'):
        target.joinpath(name).write_bytes(root.joinpath(name).read_bytes())
    # master, theme and blank layout are independent of user documents
    with ZipFile(root/'fixtures/sample.pptx') as deck, ZipFile(target/'master.zip','w',ZIP_DEFLATED) as out:
        for part in deck.namelist():
            if part.startswith(('ppt/slideMasters/','ppt/slideLayouts/','ppt/theme/')):
                out.writestr(part,deck.read(part))

if __name__ == '__main__':
    import sys
    build(sys.argv[1])

"""Run under the packaged interpreter with the emulator's synthetic checks folder."""
from pathlib import Path
import sys
from tempfile import TemporaryDirectory

import pymupdf as pdf
import actions
import office

src = Path(sys.argv[1])
assert actions.check(src / 'signed.pdf')[0][1]
print('PASS Android certificate signature')
with pdf.open(src / 'protect.pdf') as doc:
    assert doc.needs_pass and doc.authenticate('Example 234!') and len(doc) == 3
    print('PASS Android password protection')
with pdf.open(src / 'redact.pdf') as doc:
    assert doc[0].get_pixmap().pixel(100, 100) == (0, 0, 0) and not doc[0].get_text()
    print('PASS Android redaction')
with TemporaryDirectory() as directory:
    for ext, kind in [('docx', 'word'), ('xlsx', 'excel'), ('pptx', 'slides')]:
        out = Path(directory) / (ext + '.pdf')
        office.convert([src / (ext + '.' + ext)], kind, out)
        with pdf.open(out) as doc:
            if ext == 'pptx':
                assert len(doc) == 3 and doc[0].get_images()
            else:
                assert 'coast' in doc[0].get_text().lower()
        print('PASS Android ' + ext)

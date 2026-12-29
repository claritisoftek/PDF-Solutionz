from pathlib import Path
import zipfile, shutil
from fetch import HASHES
out=Path("build/app")
py=out/'runtime'
pkg=py/"Lib/site-packages"
pkg.mkdir(exist_ok=True,parents=True)
with zipfile.ZipFile("downloads/pywin.zip") as f:
    f.extractall(py)
(py/"python313._pth").write_text("python313.zip\n.\nLib\\site-packages\n..\n")
libs = {"QtCore.pyd","QtGui.pyd","QtWidgets.pyd","QtSvg.pyd","pyside6.abi3.dll","Qt6Core.dll","Qt6Gui.dll","Qt6Widgets.dll","Qt6Svg.dll","plugins/platforms/qwindows.dll","plugins/imageformats/qico.dll","plugins/imageformats/qsvg.dll","plugins/imageformats/qjpeg.dll","plugins/iconengines/qsvgicon.dll"}
for p in (Path('downloads') / name for name in HASHES if name.endswith('.whl')):
    with zipfile.ZipFile(p) as z:
        for name in z.namelist():
            if name.endswith('/') or '/tests/' in name or '/test/' in name or '/__pycache__/' in name or name.endswith('.pyc'): continue
            if name.startswith(('PySide6/','shiboken6/')):
                leaf=name.split('/',1)[1]
                if '/' not in leaf and leaf.endswith('.dll') and leaf.startswith(('msvcp','concrt','vcomp','vcruntime')):
                    if not (py/leaf).exists(): (py/leaf).write_bytes(z.read(name))
                    continue
                if name.startswith('PySide6/') and not (leaf in libs or leaf.endswith('.py') and '/' not in leaf or leaf.startswith('support/')): continue
            # Image import accepts JPEG and PNG. The optional AVIF encoder is unused.
            if name.startswith("PIL/_avif."): continue
            if name.startswith(('numpy/_core/include/','numpy/f2py/tests/', 'pymupdf/mupdf-devel/', 'onnxruntime/quantization/','onnxruntime/transformers/')): continue
            if '.data/' in name:
                k,suffix=name.split('.data/',1)
                if not suffix.startswith(('purelib/','platlib/')): continue
                (pkg/suffix.split('/',1)[1]).parent.mkdir(parents=True,exist_ok=True)
                (pkg/suffix.split('/',1)[1]).write_bytes(z.read(name))
            else: z.extract(name,pkg)
    print(p.name,flush=True)
(out/'tessdata').mkdir(exist_ok=True)
shutil.copyfile('downloads/eng.traineddata', out/'tessdata/eng.traineddata')
shutil.copytree('licenses', out/'Licenses')

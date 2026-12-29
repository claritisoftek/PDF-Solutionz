# Windows dependencies and corresponding source

PDF Solutionz is an independent desktop application. PyMuPDF, MuPDF and the other dependencies belong to their respective authors. The open-source build uses PyMuPDF under the GNU Affero General Public License. See the [application license](LICENSE), [installer notices](src/Notes.txt), [build inputs](dependencies.json) and [SHA-256 manifest](licenses/Components.txt).

## PDF processing

| Component | License and source |
| --- | --- |
| PyMuPDF 2.2, including the layout and 4LLM modules | AGPLv3. [Source distribution](https://files.pythonhosted.org/packages/a9/c5/25a5e7d63224bece0196207ab3e8f300abcd079051a79447be370d387e02/pymupdf-2.2.tar.gz) and [versioned repository](https://github.com/pymupdf/PyMuPDF/tree/2.2) |
| MuPDF 1.28.6 | AGPLv3. [Source archive](https://mupdf.com/downloads/archive/mupdf-1.28.6-source.tar.gz) |
| PyMuPDF Fonts 1.0.5 | SIL Open Font License 1.1. [Distribution and notices](https://pypi.org/project/pymupdf-fonts/1.0.5/) |
| Tesseract English fast language data | Apache 2.0. [Upstream model](https://github.com/tesseract-ocr/tessdata_fast) and [copyright](licenses/English-OCR.txt) |
| ONNX Runtime 1.32.0 | MIT. [Source](https://github.com/microsoft/onnxruntime/tree/v1.32.0) |

PyMuPDF 2.2 ships the layout and 4LLM modules in its main wheel. Two matching compatibility packages are retained as required by that release.

## Runtime and UI

- Python 3.13.17 uses the PSF license and associated notices in `app/runtime/LICENSE.txt`. [Python source](https://www.python.org/ftp/python/3.13.17/Python-3.13.17.tar.xz).
- Qt 6.8.3, PySide6 Essentials 6.8.3 and Shiboken 6.8.3 use the [LGPLv3](licenses/LGPL-3.0.txt) with [GPLv3](licenses/GPL-3.0.txt). Source archives include [Qt Base](https://download.qt.io/archive/qt/6.8/6.8.3/submodules/qtbase-everywhere-src-6.8.3.tar.xz), [Qt SVG](https://download.qt.io/archive/qt/6.8/6.8.3/submodules/qtsvg-everywhere-src-6.8.3.tar.xz) and [Qt for Python](https://download.qt.io/official_releases/QtForPython/pyside6/PySide6-6.8.3-src/pyside-setup-everywhere-src-6.8.3.tar.xz). Other Qt sources are available from the [6.8.3 archive](https://download.qt.io/archive/qt/6.8/6.8.3/submodules/).
- The Qt and Python bindings are dynamically linked. You may replace the shared libraries in `app/runtime/Lib/site-packages` with compatible modified builds and reverse engineer the application for debugging those modifications.
- The private runtime also includes FlatBuffers, NetworkX, NumPy, packaging, Pillow, Protobuf, psutil, PyYAML and tabulate. Individual licenses and notices are supplied with the installed distributions. The build selects files from the pinned wheels, omitting Pillow’s optional AVIF codec. The included libraries remain unmodified.
- [NSIS 3.11](https://nsis.sourceforge.io/License) provides the installer and uninstaller. MinGW-w64 builds the launcher executables.

The app is supplied without warranty. For the full application and build scripts, download the source tree from the same [GitHub release](https://github.com/claritisoftek/PDF-Solutionz/releases) as the installer.

## Signing and verification

- [pyHanko](https://pypi.org/project/pyHanko/0.38.2/), [pyhanko-certvalidator](https://pypi.org/project/pyhanko-certvalidator/0.33.2/), [cryptography](https://pypi.org/project/cryptography/51.0.1/) and [asn1crypto](https://pypi.org/project/asn1crypto/1.5.1/) provide local PDF signatures and certificate handling.
- The frozen input list includes the packages used for parsing, time zones, and signature validation. No online trust service is configured. See the installed packages’ metadata and license files under `app/runtime/Lib/site-packages`.

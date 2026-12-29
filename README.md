# PDF Solutionz

**An offline PDF toolkit for Windows 10 and 11 (x64).** Combine reports, fix page orientation, extract a range of pages, or turn a scanned page into editable English text. Files stay on your computer.

**[Download the Windows installer](https://github.com/claritisoftek/PDF-Solutionz/raw/3247ee120ecf38aab71e66d2c42e44cef786ba76/PDF-Solutionz-Setup-x64.exe)** · [SHA-256](https://github.com/claritisoftek/PDF-Solutionz/raw/3247ee120ecf38aab71e66d2c42e44cef786ba76/PDF-Solutionz-Setup-x64.exe.sha256) · [Release notes](https://github.com/claritisoftek/PDF-Solutionz/releases/latest) · [Try the sample PDF](docs/coastal-survey.pdf)

![PDF Solutionz showing the four-page coastal survey, thumbnail navigation, page tools and export menu](docs/reader.png)

## Install

1. Run `PDF-Solutionz-Setup-x64.exe` and choose an empty folder you can write to.
2. Select **Install**, then **Finish** to open the app.
3. Choose a PDF or drag one onto the window. Use **Save as** to write a new copy.

One installer includes Python, Qt, PyMuPDF, local layout models and English OCR data. You can install and use the toolkit offline. Setup adds desktop and Start menu shortcuts for the current account and leaves the system PATH and PDF file associations unchanged.

The installer is unsigned. Windows may show an unknown-publisher warning. Compare its SHA-256 hash with the checksum on the release page before running it.

## Try it in a minute

Download the [four-page coastal survey](docs/coastal-survey.pdf) and open it in PDF Solutionz. The sample uses illustrative readings.

| Task | Steps |
| --- | --- |
| Copy a table into a spreadsheet | Open page 2, choose **Export → Tables on this page**, and save the CSV. |
| Read a scan | Open page 4 and choose **Export → English OCR on this page**. The note is an image, so this exercises the local recognition engine. |
| Make a shorter report | Choose **Extract** and enter `1-2, 4` to save a three-page PDF. |
| Combine documents | Select **Add PDF** to append another file, then use **Save as**. |
| Fix a sideways page | Select its thumbnail, choose **Rotate** and save a copy. |

You can also export all selectable text to TXT or the current page to PNG. Review OCR and table output before using it. Saving an unlocked copy removes password protection and rewriting a PDF can invalidate signatures.

<details>
<summary>Start screen and keyboard shortcuts</summary>

![Start screen with file picker and quick actions](docs/home.png)

| Shortcut | Action |
| --- | --- |
| Ctrl+O | Open a PDF |
| Ctrl+S | Save a copy |
| Ctrl+R | Rotate clockwise |
| Ctrl+0 | Fit the page |
| PgUp / PgDown | Change page |
| Ctrl+W | Close the document |

</details>

## Implementation

- **Desktop UI** — Python and PySide6 provide drag-and-drop, page thumbnails and a zoomable reader. Thumbnails render incrementally as you scroll.
- **Document processing** — PyMuPDF renders and edits pages. ONNX Runtime runs the local layout models. Tesseract recognizes English text in scans.
- **File handling** — Exports are written to a temporary file beside the destination and moved into place after success. The save dialog checks the paths of open source documents.
- **Packaging** — Two small C launchers use a private Python runtime. An NSIS installer packages the desktop app and the `pymupdf.exe` command-line tools. The uninstaller uses a file list so unrelated files in the installation folder are preserved.

[Build and test the Windows app](windows/README.md) · [Desktop source](windows/src/desktop.py) · [Installer](windows/src/Setup.nsi) · [Integration test](windows/tests/smoke.py)

## Licensing

The [Windows application](windows/) is distributed under [AGPL-3.0-or-later](windows/LICENSE). The original repository [GPLv3 license](LICENSE) is preserved. Third-party components retain their own licenses. See [dependencies and source downloads](windows/THIRD_PARTY.md) for details.

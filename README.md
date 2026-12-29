# PDF Solutionz

**An offline PDF toolkit for Windows and Android.** Read a report, reorganize its pages, mark it up and send a signed copy. Both applications process documents on your device and include English OCR.

| Version 2.0.0 | Download | Source and build instructions |
| --- | --- | --- |
| Windows 10 and 11, x64 | [**Standalone EXE installer · 103.6 MB**](https://github.com/claritisoftek/PDF-Solutionz/releases/download/v2.0.0/PDF-Solutionz-Setup-x64.exe) | [Python, PySide6 and PyMuPDF](windows/) |
| Android 8.0 or newer | [**Signed APK · 38.5 MB**](https://github.com/claritisoftek/PDF-Solutionz/releases/download/v2.0.0/PDF-Solutionz-2.0.0.apk) | [Java, Android SDK and MuPDF](android/) |

[Release notes](https://github.com/claritisoftek/PDF-Solutionz/releases/tag/v2.0.0) · [SHA-256 checksums](docs/SHA256SUMS.txt) · [Verification checklist](PROGRESS.md)

![Windows home screen with PDF Solutionz quick actions](docs/home.png)

## What you can do

Choose **All tools** on either home screen. Search by task or file format. On Android, tap **Tools** while reading. On Windows, use **All tools** in the header.

| Task | Tools and output |
| --- | --- |
| Organize | Merge PDFs, extract, reorder, rotate or delete pages, split to a ZIP of individual PDFs and compress without downsampling. Already optimized files may grow. |
| Annotate | Drag a rectangle to add a short note or highlight. Apply a text watermark to every page. |
| Sign | Type, draw or import a signature image. Choose **Sign with ID** to sign with a PKCS#12 certificate. **Verify signatures** checks whether the signed document is intact. |
| Protect | Require a password with AES-256, or permanently redact an area in a flattened copy. |
| Convert | Convert between PDF and Word DOCX, Excel XLSX or PowerPoint PPTX. Turn images into PDFs, or export a page as JPEG or PNG. |
| Extract content | Save selectable text, detect a table for CSV or recognize English text on a scan. |

### Before sharing a document

- **Redact area** rebuilds every page as an image. The selected pixels are blacked out before encoding. The exported PDF loses searchable text, form fields, digital signatures and attachments. Check the whole document for other occurrences of sensitive information.
- A drawn, typed or imported signature is a visual mark. A certificate signature is cryptographic. Offline integrity checks do not establish the signer's identity or check revocation. Use an unsigned, unencrypted PDF for signing. Editing a signed document can invalidate existing signatures.
- Office conversion works with modern OOXML files. Word and PowerPoint imports reflow content. PDF-to-Word attempts editable text, PDF-to-Excel exports detected cells or lines to one sheet per page, and PDF-to-PowerPoint creates one page image per slide. Spreadsheet imports use cell values and cached formula results where available. Complex layouts, formulas, charts, speaker notes, macros and animations may be lost. Review conversions before distribution.
- Save a new copy and keep the original. Exports from password-protected PDFs can be unencrypted.

## Android

<p align="center">
  <a href="android/docs/home.png"><img src="android/docs/home.png" width="30%" alt="Android home screen with quick actions"></a>
  <a href="android/docs/reader.png"><img src="android/docs/reader.png" width="30%" alt="Native Android reader displaying a sample report"></a>
  <a href="android/docs/dark.png"><img src="android/docs/dark.png" width="30%" alt="Android home screen in dark mode"></a>
</p>

Open the downloaded APK and tap **Install**. Android may ask you to approve installation from the chosen source. The package includes four CPU architectures. Android uses native views and requests no internet permission.

Tap **Try sample**. Use **Get text** on page 1, **Table CSV** on page 2 and **English OCR** on page 3. Swipe between pages or tap the page counter to jump.

[Android installation and verification](android/README.md) · [Source](android/src/) · [Emulator checks](android/tests/emulator-android-9.txt)

## Windows

[Windows release notes](https://github.com/claritisoftek/PDF-Solutionz/releases/tag/v2.0.0) · [Try the four-page sample PDF](docs/coastal-survey.pdf)

![PDF Solutionz showing the four-page coastal survey, thumbnail navigation, page tools and export menu](docs/reader.png)

### Install

1. Run `PDF-Solutionz-Setup-x64.exe` and choose an empty folder you can write to.
2. Select **Install**, then **Finish** to open the app.
3. Choose a PDF or drag one onto the window. Use **Save as** to write a new copy.

One installer includes Python, Qt, PyMuPDF, local layout models and English OCR data. You can install and use the toolkit offline. Setup adds desktop and Start menu shortcuts for the current account and leaves the system PATH and PDF file associations unchanged.

The installer is unsigned. Windows may show an unknown-publisher warning. Compare its SHA-256 hash with the checksum on the release page before running it.

### Try it in a minute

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
<summary>Dark mode, tool library and keyboard shortcuts</summary>

![The charcoal and emerald dark theme](docs/dark.png)

![Searchable tool library](docs/tools.png)

| Shortcut | Action |
| --- | --- |
| Ctrl+O | Open a PDF |
| Ctrl+S | Save a copy |
| Ctrl+R | Rotate clockwise |
| Ctrl+0 | Fit the page |
| PgUp / PgDown | Change page |
| Ctrl+W | Close the document |

</details>

### Architecture

The Windows interface uses Qt and the Android interface uses native views and Canvas. Both builds read a [common feature catalog, design tokens and Office templates](shared/). They share test cases and synthetic Office fixtures while retaining platform-specific rendering, file selection and signing.

### Desktop implementation

- **Desktop UI** — Python and PySide6 provide drag-and-drop, page thumbnails and a zoomable reader. Thumbnails render incrementally as you scroll.
- **Document processing** — PyMuPDF renders and edits pages. ONNX Runtime runs the local layout models. Tesseract recognizes English text in scans.
- **File handling** — Exports are written to a temporary file beside the destination and moved into place after success. The save dialog checks the paths of open source documents.
- **Packaging** — Two small C launchers use a private Python runtime. An NSIS installer packages the desktop app and the `pymupdf.exe` command-line tools. The uninstaller uses a file list so unrelated files in the installation folder are preserved.

[Build and test the Windows app](windows/README.md) · [Desktop source](windows/src/desktop.py) · [Installer](windows/src/Setup.nsi) · [Integration test](windows/tests/smoke.py)

## Licensing

The [Android application](android/LICENSE) and [Windows application](windows/LICENSE) are distributed under AGPL-3.0-or-later. The original repository [GPLv3 license](LICENSE) is preserved. Third-party components retain their own licenses. See the [Android notices](android/assets/Notices.txt) and [Windows dependency list](windows/THIRD_PARTY.md).

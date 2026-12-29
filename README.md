# PDF Solutionz

**An offline PDF toolkit for Android and Windows.** Combine reports, rotate or extract pages, export tables, and turn English scans into editable text. Both apps process documents on your device.

| Platform | Download | Source and build guides | Verify |
| --- | --- | --- | --- |
| Android 8.0 and newer | **[Android APK · 36.4 MB](https://github.com/claritisoftek/PDF-Solutionz/raw/242665713e856ca08b86f081fd43f3747fa96598/PDF-Solutionz-1.0.0.apk)** | [Java and Android SDK](android/) | [SHA-256](https://github.com/claritisoftek/PDF-Solutionz/raw/242665713e856ca08b86f081fd43f3747fa96598/PDF-Solutionz-1.0.0.apk.sha256) |
| Windows 10 and 11, x64 | **[Windows installer · 101.8 MB](https://github.com/claritisoftek/PDF-Solutionz/raw/3247ee120ecf38aab71e66d2c42e44cef786ba76/PDF-Solutionz-Setup-x64.exe)** | [Python and Qt](windows/) | [SHA-256](https://github.com/claritisoftek/PDF-Solutionz/raw/3247ee120ecf38aab71e66d2c42e44cef786ba76/PDF-Solutionz-Setup-x64.exe.sha256) |

## Android

<p align="center">
  <a href="android/docs/home.png"><img src="android/docs/home.png" width="30%" alt="Home screen with the PDF tools and file picker"></a>
  <a href="android/docs/reader.png"><img src="android/docs/reader.png" width="30%" alt="Native PDF reader with page navigation and zoom"></a>
  <a href="android/docs/text.png"><img src="android/docs/text.png" width="30%" alt="Text extracted from the sample PDF, ready to copy or save"></a>
</p>

Open the signed APK from **Downloads** and select **Install**. Tap **Try sample** to open the built-in three-page PDF. Try **Get text** on page 1, **Table CSV** on page 2, and **Scan text** on page 3.

The native Android app uses Java, MuPDF and Tesseract. It supports pinch-to-zoom, swiping, file reordering and saving through Android’s document picker. The APK includes English OCR data and runs without WebView or internet permission.

[Explore the Android source](android/src/) · [Build and install](android/README.md) · [View the 13 emulator checks](android/tests/emulator-android-9.txt)

## Windows

[Windows release notes](https://github.com/claritisoftek/PDF-Solutionz/releases/tag/v1.0.0) · [Try the four-page sample PDF](docs/coastal-survey.pdf)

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

### Desktop implementation

- **Desktop UI** — Python and PySide6 provide drag-and-drop, page thumbnails and a zoomable reader. Thumbnails render incrementally as you scroll.
- **Document processing** — PyMuPDF renders and edits pages. ONNX Runtime runs the local layout models. Tesseract recognizes English text in scans.
- **File handling** — Exports are written to a temporary file beside the destination and moved into place after success. The save dialog checks the paths of open source documents.
- **Packaging** — Two small C launchers use a private Python runtime. An NSIS installer packages the desktop app and the `pymupdf.exe` command-line tools. The uninstaller uses a file list so unrelated files in the installation folder are preserved.

[Build and test the Windows app](windows/README.md) · [Desktop source](windows/src/desktop.py) · [Installer](windows/src/Setup.nsi) · [Integration test](windows/tests/smoke.py)

## Licensing

The [Android application](android/LICENSE) and [Windows application](windows/LICENSE) are distributed under AGPL-3.0-or-later. The original repository [GPLv3 license](LICENSE) is preserved. Third-party components retain their own licenses. See the [Android notices](android/assets/Notices.txt) and [Windows dependency list](windows/THIRD_PARTY.md).

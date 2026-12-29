# PDF Solutionz for Android

[**Download the signed APK · 36.4 MB**](https://github.com/claritisoftek/PDF-Solutionz/raw/242665713e856ca08b86f081fd43f3747fa96598/PDF-Solutionz-1.0.0.apk) &nbsp; · &nbsp; [SHA-256](https://github.com/claritisoftek/PDF-Solutionz/raw/242665713e856ca08b86f081fd43f3747fa96598/PDF-Solutionz-1.0.0.apk.sha256) &nbsp; · &nbsp; [Java source](src/) &nbsp; · &nbsp; [Test results](tests/emulator-android-9.txt)

PDF Solutionz is a native Java app for Android 8.0 and newer. The APK includes MuPDF for rendering and editing PDFs, Tesseract for English OCR, and the trained language data. The app runs offline without a WebView, a user account or a separate runtime.

<p align="center">
  <a href="docs/home.png"><img src="docs/home.png" width="30%" alt="PDF Solutionz home screen with eight tools and a file picker"></a>
  <a href="docs/reader.png"><img src="docs/reader.png" width="30%" alt="PDF viewer showing the first page of the coastal survey and page navigation"></a>
  <a href="docs/text.png"><img src="docs/text.png" width="30%" alt="Extracted page text with Copy and Save TXT controls"></a>
</p>

## Install and try it

1. Download `PDF-Solutionz-1.0.0.apk` on your Android device and open it from **Downloads**. Android may ask whether you trust the app that opened the APK. The build is distributed outside Google Play.
2. Select **Install**, then **Open**. Choose **Try sample** to explore the built-in three-page PDF.
3. On page 1, tap **Get text** and copy a passage or save a TXT file. Swipe left to page 2 and choose **Tools → Table CSV**. On page 3, use **Tools → Scan text** to recognize English text inside the note image.

Pinch or double-tap to zoom. Tap the page count to jump to a page. Use **Merge PDFs** to order files, **Extract pages** to save a range such as `3, 1-2`, or **Rotate pages** to change selected pages in a new copy. **Export PNG** saves the current page as an image.

## Design and implementation

| Component | Responsibility |
| --- | --- |
| [MainActivity.java](src/MainActivity.java) | Handles Android file selection, password prompts, page actions and export destinations. A single worker thread runs document processing. |
| [Engine.java](src/Engine.java) | Renders PDF pages, combines and rearranges documents, runs OCR and detects columns of aligned text for CSV. |
| [Reader.java](src/Reader.java) | Handles gestures and draws the current page at the selected zoom level. |
| [Ui.java](src/Ui.java) and [Art.java](src/Art.java) | Build native views and draw icons and illustrations with Android Canvas. |
| [Sample.java](src/Sample.java) | Generates a local PDF with selectable text, tabular data and a scanned note for exploring the tools. |

The [manifest](AndroidManifest.xml) requests no permissions. Android's document picker grants access to the files you choose. Use local storage for offline work. Cloud-backed file providers may use their own network connections.

Text, CSV, PNG and OCR exports apply to one page at a time. The CSV tool looks for recurring columns of selectable text. Review the results for irregular tables or poor scans. Merging flattens forms and annotations. Exported copies can lose passwords or digital signatures.

## Build from source

The project uses Android SDK command-line tools. On Linux, install a JDK (tested with OpenJDK 21), Bash, Python 3, `zip`, `unzip`, GNU coreutils and binutils. Set `ANDROID_HOME` to an Android SDK with platform 35, Build Tools 35.0.0 and platform-tools. Put the JDK binaries on your PATH.

Run these commands from the repository root.

```bash
cd android
bash build.sh
source android-env.sh
python3 tests/audit.py
```

The first build downloads the two Android libraries and the English language model through [fetch.py](fetch.py). The build verifies all three against [dependencies.sha256](dependencies.sha256). Later builds can use the cached inputs offline.

The output is `artifacts/PDF-Solutionz-1.0.0.apk`. The script generates a local signing key on the first build. Keep `keys/` private and backed up. Android requires the original signing key to update an installed app, so test a locally signed build on a fresh emulator or separate device.

## Verification

| Release property | Value |
| --- | --- |
| Version | 1.0.0 |
| Package | `app.pdfsolutionz.offline` |
| Minimum Android version | Android 8.0 (API 26) |
| Architectures | ARM64, ARMv7, x86-64 and x86 |
| APK SHA-256 | `c699ff462fa17c54a90b25a4367003dc2f3847243092eab8db4efdd09904acce` |
| Signing certificate SHA-256 | `11cfbd94098760d15c4fa45ad32215a2eb15d75bf070f82a9b15f05cca147ed5` |

The [instrumentation suite](tests/Suite.java) passed [13 checks](tests/emulator-android-9.txt) on an Android 9 x86-64 emulator with no active network. Physical devices have not been tested. The [APK audit](tests/audit.py) checks included native libraries, 16 KB alignment on 64-bit builds, the English model, WebView references and requested permissions.

To run the tests after building, connect a single Android emulator or test device and run the following from this folder.

```bash
source android-env.sh
adb install -r artifacts/PDF-Solutionz-1.0.0.apk
bash tests/run.sh
```

## License and upstream source

PDF Solutionz for Android is distributed under [AGPL-3.0-or-later](LICENSE). Bundled components retain their own licenses. See [notices](assets/Notices.txt) and the [Apache license](assets/Apache.txt).

- MuPDF Fitz 1.28.5 — [MuPDF core and Java source archive](https://mupdf.com/downloads/archive/mupdf-1.28.5-source.tar.gz) and [Android build wrapper](https://github.com/ArtifexSoftware/mupdf-android-fitz/tree/1.28.5).
- Tesseract4Android 4.9.0 — [Android bindings and native build files](https://github.com/adaptech-cz/Tesseract4Android/tree/4.9.0).
- English recognition data — [Tesseract fast models](https://github.com/tesseract-ocr/tessdata_fast).

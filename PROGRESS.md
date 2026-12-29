# PDF Solutionz 2.0 • delivery checklist

Scope confirmed for the existing native Windows and Android apps. Each platform box requires implementation and a successful check. Test evidence and any limits belong below. Sources stay unchanged when a new document is exported.

## Shared contracts

- [x] Confirm product name, native frameworks, charcoal and emerald, feature scope and destinations
- [x] Feature catalog shared by Python and Java
- [x] Shared accessible light and dark color tokens
- [x] Shared positive and negative test cases, Office and signing fixtures

## Features and screens

| Acceptance check | Windows | Android |
| --- | --- | --- |
| App identity, icon and version | [x] | [x] |
| Home, file selection and tool navigation | [x] | [x] |
| Light and dark modes, persistence and contrast | [x] | [x] |
| Reader, page navigation and zoom | [x] | [x] |
| Tools browser and conversion choices | [x] | [x] |
| Page selection and validation | [x] | [x] |
| Merge PDFs | [x] | [x] |
| Extract pages | [x] | [x] |
| Rotate pages | [x] | [x] |
| Split into individual PDFs in a ZIP | [x] | [x] |
| Reorder all pages | [x] | [x] |
| Delete selected pages | [x] | [x] |
| Lossless compression | [x] | [x] |
| Annotation placement and free text | [x] | [x] |
| Highlight annotation | [x] | [x] |
| Typed signature | [x] | [x] |
| Drawn signature | [x] | [x] |
| Image signature | [x] | [x] |
| PKCS#12 certificate signing | [x] | [x] |
| Verify integrity and detect altered PDFs | [x] | [x] |
| Text watermark | [x] | [x] |
| Password protection, unlock and reject incorrect passwords | [x] | [x] |
| Permanent redaction, verify removal after reopen | [x] | [x] |
| English OCR on a scan | [x] | [x] |
| Text export | [x] | [x] |
| CSV table export | [x] | [x] |
| PNG export | [x] | [x] |
| JPEG export | [x] | [x] |
| Images to PDF | [x] | [x] |
| PDF to Word DOCX | [x] | [x] |
| Word DOCX to PDF | [x] | [x] |
| PDF to Excel XLSX | [x] | [x] |
| Excel XLSX to PDF | [x] | [x] |
| PDF to PowerPoint PPTX | [x] | [x] |
| PowerPoint PPTX to PDF | [x] | [x] |
| Save, cancellation, error states and source preservation | [x] | [x] |

## Build, verification and distribution

- [x] Windows bundled runtime, offline installer and version metadata
- [x] Windows test suite and installed GUI, install and uninstall checks
- [x] Native Windows verification
- [x] Android signed update APK, architecture, alignment and offline audit
- [x] Android instrumentation and installed UI checks
- [x] Independent checks of saved Office documents, rendered pages and PDF signatures
- [x] Screenshots, accessible setup guides, dependencies, licenses and limitations
- [x] GitHub source and versioned downloads, verify published hashes
- [x] Private Drive copies of builds and source, verify hashes and access

## Verification evidence

- The Android 9 x86-64 emulator passed [47 checks](android/tests/emulator-android-9.txt) offline. The update preserved the app ID and signing certificate. The APK audit verified four CPU architectures, 16 KB alignment for 64-bit libraries, bundled English OCR data, no WebView and no requested permissions. Physical Android devices were not tested.
- An early Office import test caught a Java overload error and a signing test exposed MuPDF’s zero-byte end-of-stream convention. The rerun passed DOCX, XLSX, PPTX, signature integrity and tamper checks. The final visual review also confirmed a contrasting annotation background and unchanged redaction page dimensions.
- [Native Windows tests](https://github.com/claritisoftek/PDF-Solutionz/actions/runs/52587946576) passed 40 checks with the pinned runtime, including theme persistence, search, placement, canceled export and the intentionally untrusted signing certificate. To keep the standalone EXE within the private storage upload limit, packaging omits Pillow’s optional AVIF module. PDF Solutionz offers JPEG and PNG import.
- [Cross-platform checks](shared/README.md#cross-platform-checks) passed in both directions. Six Windows tests read Android outputs. Seven Android tests read Windows outputs, including a tampered document.
- Poppler validated full-file signatures and confirmed removal of searchable content from redacted files. The self-signed test certificates have no trusted issuer. python-docx, openpyxl and python-pptx independently opened both platforms’ exports.
- A comparison of the packages found identical feature definitions, design tokens and Office templates. Local links in the portfolio and setup guides resolve.
- The [Windows installer job](https://github.com/claritisoftek/PDF-Solutionz/actions/runs/52589399077) verified the installer hash, installed into a custom path, ran both suites, opened the sample with the installed launcher and uninstalled the app. A separate Wine installation matched 2,881 staged files byte for byte. Both uninstall tests preserved unrelated files.
- SHA-256 checks on the downloaded private Windows and Android builds matched the [release manifest](docs/SHA256SUMS.txt). The application signing key is excluded from both source distributions.
- [Version 2.0.0](https://github.com/claritisoftek/PDF-Solutionz/releases/tag/v2.0.0) is published. The public EXE, APK and checksum file were downloaded without authentication. All three matched the local SHA-256 values, and all portfolio and release pages returned HTTP 200 with the expected links.
- The two applications, combined source ZIP and checksum file were saved privately. The downloaded copies matched the originals. The archive includes both native projects, shared resources, tests, sample files and build instructions.

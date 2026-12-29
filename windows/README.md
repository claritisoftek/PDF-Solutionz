# Building PDF Solutionz for Windows

This folder contains the Windows desktop app and the cross-build scripts used to create the x64 installer. End users only need the [offline installer](https://github.com/claritisoftek/PDF-Solutionz/releases/download/v2.0.0/PDF-Solutionz-Setup-x64.exe). Review the [2.0 features, privacy and conversion limits](../README.md).

## Build on Linux

Use a clean checkout of the entire repository, including the sibling shared directory. The build was tested on Debian 13 x86-64 with Python 3.11 or newer, Pillow, Inkscape, the MinGW-w64 POSIX compiler and resource tools, and NSIS 3.11 with its amd64 Unicode target.

```sh
sudo apt-get update
sudo apt-get install python3 python3-pil inkscape nsis nsis-common \
  gcc-mingw-w64-x86-64-posix binutils-mingw-w64-x86-64 mingw-w64-x86-64-dev
cd windows
bash build.sh
```

The first build downloads the pinned components in [dependencies.json](dependencies.json). Each input must match its entry in [Components.txt](licenses/Components.txt). A populated `downloads/` directory with matching hashes can be reused offline. If a URL changes, find a trustworthy mirror and compare the published checksum before changing the lock files.

The script writes `dist/PDF-Solutionz-Setup-x64.exe` and prints its SHA-256. Move an earlier `build/` directory aside before rebuilding. The output is unsigned and binary hashes can change between builds because the tools embed timestamps.

## What the build does

1. `fetch.py` verifies the embedded CPython distribution, Windows wheels and English language data.
2. `stage.py` assembles a private runtime. It selects the Qt GUI plugins used here, omitting unrelated development tools, tests and headers.
3. `make-launch.sh` generates the icon and compiles the GUI and console entry points. They start the included interpreter in isolated mode.
4. `prepare.py` copies source files and prepares installer artwork and the uninstall file list. NSIS packages the finished application.

## Test a local installation

Use a Windows x64 test account. Install into an empty folder with spaces in its name, check both shortcuts and run the integration test using the bundled interpreter. From this folder in PowerShell, run the following commands. Adjust `$app` if you chose a custom installation folder.

```powershell
$app = Join-Path $env:LOCALAPPDATA 'Programs\PDF Solutionz'
$results = Join-Path $env:TEMP ("solutionz-" + [guid]::NewGuid())
& "$app\app\runtime\python.exe" -I -B .\tests\smoke.py $results
& "$app\app\runtime\python.exe" -I -B .\tests\extended.py $results
& "$app\pymupdf.exe" show "$results\Coastal survey.pdf"
```

The test creates a new folder with synthetic documents, screenshots, and exported files. It checks the application identity and icon, range validation, PNG and text output, local layout inference, CSV, English OCR, merged and rotated PDFs, extraction order and preservation of the source document.

The second suite uses the same results folder. It validates the split archive, reordering, deletions, compression, annotations, visual signatures, certificate integrity and tamper detection, protection, redaction and Office and image round trips. Its generated certificate is self-signed, so trust warnings are expected.

For a manual check, open the generated PDF in the desktop app, use **Extract**, and type `4, 1-2`. The resulting document should begin with the scanned note and end with the table. Remove the app using **Settings → Apps** or the installed `Uninstall.exe`. Confirm both shortcuts disappear.

## Distribution

The desktop application is licensed under [AGPL-3.0-or-later](LICENSE). See [THIRD_PARTY.md](THIRD_PARTY.md) for the libraries and upstream source archives. The installer includes an editable copy of the desktop script and packaging sources in the installed `app` folder.

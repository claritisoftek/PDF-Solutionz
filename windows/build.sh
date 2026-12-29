#!/usr/bin/env bash
# Build a single self-contained x64 Windows installer from verified packages.
set -euo pipefail
cd "$(dirname "$0")"
python3 fetch.py
mkdir -p checks dist
if [[ -e build ]]; then
    echo 'Use a clean build folder. Move your previous build/ aside and rerun.' >&2
    exit 1
fi
python3 stage.py
bash make-launch.sh
python3 prepare.py
makensis -NOCD -V2 src/Setup.nsi
sha256sum dist/PDF-Solutionz-Setup-x64.exe

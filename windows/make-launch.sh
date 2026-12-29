#!/usr/bin/env bash
set -eu
export XDG_CONFIG_HOME="$PWD/checks/config"
inkscape src/mark.svg -w 256 -h 256 -o build/app/solutionz.png
python3 -c 'from PIL import Image; Image.open("build/app/solutionz.png").save("build/app/solutionz.ico",sizes=[(i,i) for i in [16,24,32,48,64,128,256]])'
x86_64-w64-mingw32-windres --preprocessor=x86_64-w64-mingw32-gcc-posix --preprocessor-arg=-E --preprocessor-arg=-xc -i src/app.rc -O coff -o checks/logo.o
x86_64-w64-mingw32-gcc-posix -municode -mwindows -Os -static -s src/launch.c checks/logo.o -o 'build/PDF Solutionz.exe'
x86_64-w64-mingw32-gcc-posix -municode -mconsole -DCONSOLE -Os -static -s src/launch.c checks/logo.o -o build/pymupdf.exe
file build/*.exe

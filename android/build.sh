#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
source android-env.sh
mkdir -p build
python3 fetch.py
sha256sum -c dependencies.sha256
for d in fitz tess; do
  unzip -oq "deps/$d.aar" -d "deps/$d"
done
DIR=$(mktemp -d "$PWD/build/apk-XXXXXX")
mkdir -p "$DIR/classes" "$DIR/dex" keys artifacts
python3 ../shared/materialize.py "$DIR/assets"
"$BT/aapt2" compile --dir res -o "$DIR/res.zip"
"$BT/aapt2" link -o "$DIR/base.apk" --manifest AndroidManifest.xml -A assets -A "$DIR/assets" -I "$SDK" --auto-add-overlay "$DIR/res.zip"
javac -encoding UTF-8 -source 8 -target 8 -Xlint:-options -bootclasspath "$SDK:$BT/core-lambda-stubs.jar" -cp "$CP" -d "$DIR/classes" src/*.java
jar cf "$DIR/app.jar" -C "$DIR/classes" .
"$BT/d8" --release --min-api 26 --lib "$SDK" --output "$DIR/dex" "$DIR/app.jar" deps/{fitz,tess}/classes.jar deps/bc*.jar
python3 - "$DIR" <<'PY'
from pathlib import Path
import zipfile,sys
folder=Path(sys.argv[1])
with zipfile.ZipFile(folder/'base.apk','a',zipfile.ZIP_DEFLATED,compresslevel=6) as z:
 for f in sorted((folder/'dex').glob('*.dex')):z.write(f,f.name)
 for f in sorted(f for d in ('fitz','tess') for f in Path('deps',d).glob('jni/*/*.so')):z.write(f,'lib/'+f.parent.name+'/'+f.name)
PY
"$BT/zipalign" -f -P 16 4 "$DIR/base.apk" "$DIR/aligned.apk"
if [ ! -f keys/solutionz.p12 ]; then
   umask 077
   python3 -c "import secrets; print(secrets.token_hex(24))" > keys/pass
   keytool -genkeypair -keystore keys/solutionz.p12 -storetype PKCS12 -storepass:file keys/pass -alias solutionz -keyalg RSA -keysize 3072 -validity 10000 -dname 'CN=PDF Solutionz'
fi
OUT=artifacts/PDF-Solutionz-2.0.0.apk
"$BT/apksigner" sign --v4-signing-enabled false --ks keys/solutionz.p12 --ks-pass file:keys/pass --out "$OUT" "$DIR/aligned.apk"
"$BT/apksigner" verify --verbose --print-certs "$OUT"
"$BT/zipalign" -c -P 16 4 "$OUT"
sha256sum "$OUT"

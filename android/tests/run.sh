set -eo pipefail
cd "$(dirname "$0")/.."
source android-env.sh
D=$(mktemp -d "$PWD/build/suite-XXXXXX")
mkdir -p "$D/classes" "$D/dex"
APP=$(ls -t build/apk-*/app.jar|head -1)
mkdir -p "$D/assets"
cp ../shared/cases.json "$D/assets/"
TEST=Suite
if [[ -n "${1:-}" ]]; then
  TEST=Interop
  for file in signed.pdf altered.pdf protect.pdf redact.pdf docx.docx xlsx.xlsx pptx.pptx; do
    cp "$1/$file" "$D/assets/"
  done
else
  cp ../shared/fixtures/sample.* "$D/assets/"
  keytool -genkeypair -keystore "$D/assets/test.p12" -storetype PKCS12 -storepass fixture-only -alias test -keyalg RSA -keysize 2048 -validity 2 -dname 'CN=Test signer'
fi
sed "s/offline.Suite/offline.$TEST/" tests/Manifest.xml > "$D/Manifest.xml"
aapt2 link -A "$D/assets" -I "$SDK" --manifest "$D/Manifest.xml" -o "$D/test.apk"
javac -source 8 -target 8 -Xlint:-options -bootclasspath "$SDK:$BT/core-lambda-stubs.jar" -cp "$CP:$APP" -d "$D/classes" "tests/$TEST.java"
jar cf "$D/suite.jar" -C "$D/classes" .
d8 --min-api 26 --lib "$SDK" --classpath "$APP" --output "$D/dex" "$D/suite.jar"
zip -qj "$D/test.apk" "$D/dex/classes.dex"
zipalign -f 4 "$D/test.apk" "$D/base.apk"
apksigner sign --ks keys/solutionz.p12 --ks-pass file:keys/pass --out tests/suite.apk "$D/base.apk"
adb install -r tests/suite.apk
adb shell am instrument -w app.pdfsolutionz.tests/app.pdfsolutionz.offline.$TEST | tee tests/result.txt
if [[ "$TEST" == Suite ]]; then
  grep -q "PASS Saved dark appearance" tests/result.txt
  grep -q "PASS Reject altered PDF" tests/result.txt
  grep -q "PASS OCR from image" tests/result.txt
else
  grep -q "PASS Windows pptx" tests/result.txt
fi
if grep -q "FAIL" tests/result.txt; then exit 1; fi

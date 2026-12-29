set -eo pipefail
cd "$(dirname "$0")/.."
source android-env.sh
D=$(mktemp -d "$PWD/build/suite-XXXXXX")
mkdir -p "$D/classes" "$D/dex"
APP=$(ls -t build/apk-*/app.jar|head -1)
aapt2 link -I "$SDK" --manifest tests/Manifest.xml -o "$D/test.apk"
javac -source 8 -target 8 -Xlint:-options -bootclasspath "$SDK:$BT/core-lambda-stubs.jar" -cp "$CP:$APP" -d "$D/classes" tests/Suite.java
jar cf "$D/suite.jar" -C "$D/classes" .
d8 --min-api 26 --lib "$SDK" --classpath "$APP" --output "$D/dex" "$D/suite.jar"
zip -qj "$D/test.apk" "$D/dex/classes.dex"
zipalign -f 4 "$D/test.apk" "$D/base.apk"
apksigner sign --ks keys/solutionz.p12 --ks-pass file:keys/pass --out tests/suite.apk "$D/base.apk"
adb install -r tests/suite.apk
adb shell am instrument -w app.pdfsolutionz.tests/app.pdfsolutionz.offline.Suite | tee tests/result.txt
grep -q "PASS OCR from image" tests/result.txt
if grep -q "FAIL" tests/result.txt; then exit 1; fi

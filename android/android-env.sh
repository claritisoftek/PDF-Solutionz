: "${ANDROID_HOME:?Set ANDROID_HOME to your SDK directory}"
BT=${BUILD_TOOLS:-$ANDROID_HOME/build-tools/35.0.0}
SDK="$ANDROID_HOME/platforms/android-35/android.jar"
export PATH="$BT:$ANDROID_HOME/platform-tools:$PATH"
CP="$SDK:$BT/core-lambda-stubs.jar:deps/fitz/classes.jar:deps/tess/classes.jar:deps/bcprov.jar:deps/bcpkix.jar:deps/bcutil.jar"

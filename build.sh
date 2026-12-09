#!/data/data/com.termux/files/usr/bin/bash
set -e
PREFIX=/data/data/com.termux/files/usr
ANDROID_JAR=$PREFIX/share/android.jar
APP_DIR=/storage/emulated/0/MusicAppSimple
OUT=$APP_DIR/build
mkdir -p $OUT/classes $OUT/dex $OUT/apk $OUT/keystore

echo "=== Generating keystore ==="
if [ ! -f $OUT/keystore/debug.keystore ]; then
  keytool -genkeypair -keystore $OUT/keystore/debug.keystore \
    -storepass android -keypass android -alias androiddebugkey \
    -dname "CN=MusicApp,O=MusicApp,C=US" -keyalg RSA -keysize 2048 -validity 10000
fi

echo "=== Compiling Java ==="
$PREFIX/bin/javac -cp $ANDROID_JAR -d $OUT/classes \
  $(find $APP_DIR/src -name "*.java")

echo "=== Converting to DEX ==="
$PREFIX/bin/d8 --lib $ANDROID_JAR --min-api 26 --output $OUT/dex \
  $(find $OUT/classes -name "*.class")

echo "=== Compiling Resources ==="
$PREFIX/bin/aapt2 compile --dir $APP_DIR/res -o $OUT/compiled_res.zip
$PREFIX/bin/aapt2 link -I $ANDROID_JAR \
  --manifest $APP_DIR/AndroidManifest.xml \
  -o $OUT/base.apk \
  --min-sdk-version 26 --target-sdk-version 34 \
  $OUT/compiled_res.zip

echo "=== Adding DEX to APK ==="
cd $OUT
python3 -c "import zipfile; z=zipfile.ZipFile('base.apk','a'); z.write('dex/classes.dex','classes.dex'); z.close()"

echo "=== Signing APK ==="
$PREFIX/bin/apksigner sign --ks $OUT/keystore/debug.keystore \
  --ks-pass pass:android --key-pass pass:android \
  --out $OUT/MusicAppSimple.apk $OUT/base.apk

echo "=== Verifying ==="
$PREFIX/bin/apksigner verify --verbose $OUT/MusicAppSimple.apk

echo "=== Installing ==="
termux-install-apk $OUT/MusicAppSimple.apk open

echo "=== DONE ==="
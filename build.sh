#!/bin/bash
set -eu
cd "$(dirname "$0")"
sdk=${ANDROID_HOME:-$HOME/Android/Sdk}
export PATH="$HOME/.blood/bin:$sdk/build-tools/36.0.0:$PATH"
jar="$sdk/platforms/android-35/android.jar"
linker=$(rustc --print sysroot)/lib/rustlib/x86_64-unknown-linux-gnu/bin/gcc-ld/ld.lld
mkdir -p build/{classes,dex}
(cd gain && blood test && blood build --emit ir -o ../build/ir)
sed -n '/^define .*@blood\$gain_gain.boost\$/,/^}/p; /^define .*@pulse_gain(/,/^}/p' build/ir/*.ll | sed 's/ #0 {/ {/' > build/gain.ll
echo 'extern int pulse_gain(int); int Java_audio_pulse_boost_Engine_gain(void *env,void *cls,int percent){return pulse_gain(percent);}' > build/jni.c
clang -shared -fPIC build/gain.ll -o build/check.so
python3 - <<'PY'
import ctypes,math
gain=ctypes.CDLL('./build/check.so').pulse_gain
for p in range(0,301):
 assert abs(gain(p)-2000*math.log10(max(100,min(200,p))/100))<1, p
PY
for target in aarch64 x86_64; do
 abi=$target
 if [ "$target" = aarch64 ]; then abi=arm64-v8a; fi
 mkdir -p build/lib/$abi
 clang --target=$target-linux-android26 -O2 -fPIC -c build/gain.ll -o build/gain.o
 clang --target=$target-linux-android26 -O2 -fPIC -c build/jni.c -o build/jni.o
 "$linker" -shared -z defs -z max-page-size=16384 -soname libpulse.so build/{gain,jni}.o -o build/lib/$abi/libpulse.so
done
aapt package -f -M AndroidManifest.xml -S res -I "$jar" -F build/app.apk -J build
javac --release 8 -classpath "$jar" -d build/classes build/R.java Main.java Engine.java
d8 --min-api 26 --lib "$jar" --output build/dex build/classes/audio/pulse/boost/*.class
(cd build && zip -q app.apk lib/*/*.so && cd dex && zip -q ../app.apk classes.dex)
zipalign -f 4 build/app.apk build/aligned.apk
mkdir -p "$HOME/.android"
key=$HOME/.android/pulse-boost.jks
if [ ! -f "$key" ]; then
 (umask 077; keytool -genkeypair -keystore "$key" -alias pulse -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=Pulse Local")
fi
apksigner sign --ks "$key" --out Pulse-Boost.apk build/aligned.apk
apksigner verify Pulse-Boost.apk

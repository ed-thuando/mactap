#!/bin/sh
# Builds the APK and packs everything another Mac needs into dist/mactap.zip.
set -e
ROOT="$(cd "$(dirname "$0")" && pwd)"
# Gradle 8.13 needs JDK 17-21 (not 25)
BREW21=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home
if [ -d "$BREW21" ]; then JAVA_HOME="$BREW21"
elif J="$(/usr/libexec/java_home -v 21 2>/dev/null)"; then JAVA_HOME="$J"; fi
export JAVA_HOME
(cd "$ROOT/android" && ./gradlew -q assembleDebug)
mkdir -p "$ROOT/dist"
cp "$ROOT/android/app/build/outputs/apk/debug/app-debug.apk" "$ROOT/dist/MacTap.apk"
cd "$ROOT" && rm -f dist/mactap.zip
zip -qr dist/mactap.zip README.md AGENTS.md server/install.sh server/pair.sh server/server.py server/mediakey.swift dist/MacTap.apk
echo "$ROOT/dist/mactap.zip"

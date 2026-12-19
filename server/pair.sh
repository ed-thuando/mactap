#!/bin/sh
# Connects phones to this Mac. Every phone on adb: installs MacTap if needed and fills in address + token.
# With no phone on adb: shows a QR code to scan with the phone camera.
set -e
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
PORT="${MAC_REMOTE_PORT:-8799}"
TS="$(command -v tailscale || echo /Applications/Tailscale.app/Contents/MacOS/Tailscale)"
HOST="$("$TS" status --json | python3 -c 'import json,sys;print(json.load(sys.stdin)["Self"]["DNSName"].rstrip("."))')"
URL="macremote://pair?h=$HOST:$PORT&t=$(cat "$HOME/.config/mac-remote/token")"
ADB="${ADB:-$(command -v adb || echo "$HOME/Library/Android/sdk/platform-tools/adb")}"
APK="$ROOT/dist/MacTap.apk"; [ -f "$APK" ] || APK="$ROOT/android/app/build/outputs/apk/debug/app-debug.apk"
RELEASE_APK=https://github.com/ed-thuando/mactap/releases/latest/download/MacTap.apk
get_apk() { # no local build: fetch the released APK once
  [ -f "$APK" ] && return 0
  APK="$ROOT/dist/MacTap.apk"; mkdir -p "$ROOT/dist"
  curl -fsSL -o "$APK" "$RELEASE_APK" && echo "downloaded MacTap.apk"
}

DEVICES="$([ -x "$ADB" ] && "$ADB" devices | awk 'NR>1 && $2=="device" {print $1}')"
if [ -n "$DEVICES" ]; then
  for S in $DEVICES; do
    pair() { "$ADB" -s "$S" shell am start -a android.intent.action.VIEW -d "'$URL'" local.macremote 2>&1 | grep -q Error && return 1 || return 0; }
    # not installed or too old to know the pair link: install the bundled APK, then retry
    if pair || { get_apk && "$ADB" -s "$S" install -r "$APK" >/dev/null && echo "$S: installed MacTap" && pair; }; then
      echo "$S: paired -> $HOST:$PORT"
    else
      echo "$S: pairing failed"
    fi
  done
else
  OUT=/tmp/mac-remote-pair.png
  printf '%s' "$URL" | swift -e '
import CoreImage; import AppKit
let d = FileHandle.standardInput.readDataToEndOfFile()
let f = CIFilter(name: "CIQRCodeGenerator")!; f.setValue(d, forKey: "inputMessage")
let img = f.outputImage!.transformed(by: CGAffineTransform(scaleX: 12, y: 12))
let rep = NSBitmapImageRep(ciImage: img)
try! rep.representation(using: .png, properties: [:])!.write(to: URL(fileURLWithPath: CommandLine.arguments[1]))' "$OUT"
  open "$OUT"
  echo "Scan the QR code with the phone camera (MacTap must be installed). It contains the token: delete it afterwards with rm $OUT"
  echo "Or type it in the app by hand: address $HOST:$PORT, token copied with: pbcopy < ~/.config/mac-remote/token"
fi

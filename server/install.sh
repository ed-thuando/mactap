#!/bin/sh
# Mac setup: builds the media-key helper, installs a LaunchAgent (starts at login), asks for Accessibility.
set -e
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
LABEL=com.local.mac-remote
PLIST="$HOME/Library/LaunchAgents/$LABEL.plist"

xcode-select -p >/dev/null 2>&1 || { echo "Missing Xcode Command Line Tools. Run: xcode-select --install, then run this script again."; exit 1; }
PY="$(command -v python3)"

mkdir -p "$ROOT/build"
swiftc -O "$ROOT/server/mediakey.swift" -o "$ROOT/build/mediakey"
# Sign with a stable identity if there is one, so the Accessibility grant survives rebuilds.
ID="$(security find-identity -p codesigning -v | sed -n 's/.*"\(Apple Development[^"]*\)".*/\1/p' | head -1)"
[ -n "$ID" ] && codesign -f -s "$ID" -i local.mac-remote.mediakey "$ROOT/build/mediakey" 2>/dev/null

mkdir -p "$HOME/Library/LaunchAgents"
cat > "$PLIST" <<P
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0"><dict>
  <key>Label</key><string>$LABEL</string>
  <key>ProgramArguments</key><array><string>$PY</string><string>$ROOT/server/server.py</string></array>
  <key>RunAtLoad</key><true/>
  <key>KeepAlive</key><true/>
  <key>StandardErrorPath</key><string>/tmp/mac-remote.log</string>
  <key>StandardOutPath</key><string>/tmp/mac-remote.log</string>
</dict></plist>
P
launchctl bootout "gui/$(id -u)/$LABEL" 2>/dev/null || true
launchctl bootstrap "gui/$(id -u)" "$PLIST"
echo "Server running (starts at login). Log: /tmp/mac-remote.log"

if ! "$ROOT/build/mediakey" check >/dev/null 2>&1; then
  echo
  echo "Play/Pause needs permission: System Settings > Privacy & Security > Accessibility"
  echo "  enable 'mediakey' (or + then pick $ROOT/build/mediakey). Remove an old 'mediakey' entry first if there is one."
  open "x-apple.systempreferences:com.apple.preference.security?Privacy_Accessibility"
fi
echo
echo "Next: $ROOT/server/pair.sh   (plug the phone into adb, or scan the QR code)"

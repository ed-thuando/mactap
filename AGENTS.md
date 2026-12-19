# AGENTS.md: MacTap

Lets an Android phone control a Mac's volume and media over Tailscale. Python stdlib server + Swift helper on the Mac; Kotlin/Compose app on the phone.
User-facing docs: README.md (Vietnamese).

## Set up a Mac (about 1 minute)
```sh
./server/install.sh   # builds build/mediakey, installs LaunchAgent com.local.mac-remote, opens Accessibility settings
./server/pair.sh      # every adb device: installs the APK (local build or latest GitHub release) + pushes address/token
```
Check that it works without printing the token:
```sh
T=$(cat ~/.config/mac-remote/token); IP=$(tailscale ip -4)   # App Store Tailscale: /Applications/Tailscale.app/Contents/MacOS/Tailscale
curl -s -H "X-Token: $T" http://$IP:8799/volume              # {"volume":N,"muted":false,"playing":false}
build/mediakey check                                          # "ok" = Accessibility granted
```
The only manual step: the user turns on `mediakey` under System Settings > Privacy & Security > Accessibility. You cannot click that for them.

## Build the app
```sh
./dist.sh   # JDK 21 (picks Homebrew openjdk@21), Android SDK; outputs dist/MacTap.apk + dist/mactap.zip
```
Publish a release so pair.sh on other machines can download the APK:
`gh release create vX.Y dist/MacTap.apk dist/mactap.zip`

## Layout
- `server/server.py`: HTTP on 0.0.0.0:8799. Answers only callers in 100.64.0.0/10 (localhost is refused) that send the `X-Token` header. The token lives in `~/.config/mac-remote/token` (0600).
  GET /volume; POST /volume/up|down, /volume/set?v=, /mute, /playpause, /next, /prev. Every call returns the state.
- `server/mediakey.swift`: posts system media keys (works with any player). `state` reports whether the default output is running, which stands in for "playing".
- `android/app/src/main/java/local/macremote/`: `Remote.kt` (shared state + calls), `Ui.kt` (screen + bubble composables), `BubbleService.kt` (overlay foreground service), `MainActivity.kt`.
- Pair link: `macremote://pair?h=<host:port>&t=<token>`.

## Gotchas (each one cost time)
- **Gradle 8.13 fails on JDK 25** (the Android Studio JBR may be JDK 25, and so may $JAVA_HOME). Use JDK 17-21. dist.sh already handles this.
- **Accessibility follows the code signature.** An ad-hoc signed `mediakey` loses the grant on every rebuild. install.sh signs it with the first "Apple Development" identity, which makes the grant stick. With no identity, the user has to remove and re-add the entry after each rebuild.
- `mediakey` re-spawns itself through `responsibility_spawnattrs_setdisclaim`, so TCC charges the permission to mediakey and not to Python/launchd. Don't remove that.
- A media-key event posted right before the process exits gets dropped. Keep the `usleep` after each post.
- `playing` falls about 1.5s behind a pause. The app keeps its optimistic toggle for 2.5s.
- Port 8765 was taken on the dev machine, which is why the default port is 8799 (`MAC_REMOTE_PORT` overrides it).
- Overlay ComposeView needs a LifecycleOwner and a SavedStateRegistryOwner. `ssrc.performRestore` must run before `super.onCreate()`.
- Never print the token: pass it by reference (`$(cat …)`), never `echo`/`cat` it into output. The QR PNG contains it, so delete it afterwards.
- Testing play/pause starts or stops the user's real music. Restore the state you found.

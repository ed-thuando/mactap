// Posts a system media key (works with any app: Spotify, Music, browsers).
// usage: mediakey playpause|next|prev|check|state
// Needs Accessibility. The binary re-spawns itself as its own "responsible process", so the grant goes to
// this binary only, not to the python/launchd that called it.
import Cocoa
import CoreAudio

if ProcessInfo.processInfo.environment["MEDIAKEY_CHILD"] == nil,
   let sym = dlsym(UnsafeMutableRawPointer(bitPattern: -2), "responsibility_spawnattrs_setdisclaim") { // RTLD_DEFAULT
    typealias Disclaim = @convention(c) (UnsafeMutablePointer<posix_spawnattr_t?>, Int32) -> Int32
    var attr: posix_spawnattr_t?
    posix_spawnattr_init(&attr)
    _ = unsafeBitCast(sym, to: Disclaim.self)(&attr, 1)
    setenv("MEDIAKEY_CHILD", "1", 1)
    let path = Bundle.main.executablePath!
    let argv = CommandLine.arguments.map { strdup($0) } + [nil]
    var pid: pid_t = 0
    guard posix_spawn(&pid, path, nil, &attr, argv, environ) == 0 else { exit(1) }
    var status: Int32 = 0
    waitpid(pid, &status, 0)
    exit((status >> 8) & 0xff)
}

/// "playing" when any app is sending audio to the default output (Spotify, Music, browsers alike).
/// ponytail: counts any sound (calls, notifications) as playing; drops ~1.5s after a pause.
func outputRunning() -> Bool {
    var dev = AudioDeviceID(0), size = UInt32(MemoryLayout<AudioDeviceID>.size)
    var addr = AudioObjectPropertyAddress(mSelector: kAudioHardwarePropertyDefaultOutputDevice,
                                          mScope: kAudioObjectPropertyScopeGlobal, mElement: kAudioObjectPropertyElementMain)
    AudioObjectGetPropertyData(AudioObjectID(kAudioObjectSystemObject), &addr, 0, nil, &size, &dev)
    var running: UInt32 = 0
    size = 4
    addr.mSelector = kAudioDevicePropertyDeviceIsRunningSomewhere
    AudioObjectGetPropertyData(dev, &addr, 0, nil, &size, &running)
    return running != 0
}

let keys: [String: Int] = ["playpause": 16, "next": 19, "prev": 20] // NX_KEYTYPE_PLAY / FAST / REWIND
let arg = CommandLine.arguments.dropFirst().first ?? ""
if arg == "state" { print(outputRunning() ? "playing" : "paused"); exit(0) } // needs no permission
if !CGPreflightPostEventAccess() {
    CGRequestPostEventAccess() // shows the macOS prompt / adds this binary to the Accessibility list
    FileHandle.standardError.write("no Accessibility permission: enable build/mediakey in System Settings > Privacy & Security > Accessibility\n".data(using: .utf8)!)
    exit(3)
}
if arg == "check" { print("ok"); exit(0) }
guard let key = keys[arg] else { FileHandle.standardError.write("bad key\n".data(using: .utf8)!); exit(2) }

for down in [true, false] {
    let state = down ? 0xa : 0xb
    let ev = NSEvent.otherEvent(with: .systemDefined, location: .zero,
                                modifierFlags: NSEvent.ModifierFlags(rawValue: UInt(state << 8)),
                                timestamp: 0, windowNumber: 0, context: nil, subtype: 8,
                                data1: (key << 16) | (state << 8), data2: -1)
    ev?.cgEvent?.post(tap: .cghidEventTap)
    usleep(20_000) // exiting right after posting drops the event
}

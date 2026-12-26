<img src="docs/logo.svg" width="96" alt="RecStatus logo">

# RecStatus

Shows on a Wear OS watch whether your phone's camera app is recording video. Made for filming
speedcubing solves with the phone's screen facing away and a Bluetooth shutter remote.

RecStatus only observes. It has no camera or microphone permission and never records.

## How it works

- **Phone:** a foreground service watches two public Android signals. A camera in use plus active
  `CAMCORDER` audio means **REC**. Contradictory signals mean **UNKNOWN**.
- **Watch:** shows **REC** with elapsed time, **NOT REC** or **UNKNOWN**. One long buzz for start,
  three short ones for stop.
- The phone sends a heartbeat every 5 seconds. After 12 seconds without a fresh one, the watch is
  designed to show **UNKNOWN** rather than an old status.

## Tested on

Galaxy S25 Ultra (Android 17, One UI 9, stock Samsung Camera) and Galaxy Watch 7 (Wear OS 6).
Other devices and camera apps may behave differently, so test yours first.

## Limitations

- Video recorded without audio shows as NOT REC.
- Any app recording video with sound can show as REC, not just the stock camera.
- Pausing a recording, phone calls while recording, and long recordings are untested.
- Losing the connection in the middle of a recording is covered by unit tests but has not been
  confirmed on real devices.

## Build and install

Needs Android 16 or newer on both devices, and both apps signed with the same key.

```
./gradlew assembleDebug
adb -s <phone> install app/build/outputs/apk/debug/app-debug.apk
adb -s <watch> install wear/build/outputs/apk/debug/wear-debug.apk
```

On the phone, set battery usage to Unrestricted and tap **Start monitoring**. Then open RecStatus on
the watch. Stop monitoring when you finish, because it keeps the phone's CPU awake.

## License

[MIT](LICENSE)

# Runbook — Install the watch app from a CI artifact

**Status:** procedure only. The first CI run failed on the original Compose/Wear pins; a verified `debug-apks` artifact and a watch install are still pending.
**Targets:** Samsung Galaxy Watch 4 Classic (Wear OS 4, API 30+) and, for fallback checks, a non-Classic Watch 4 or Wear emulator.
**Related:** [ARCHITECTURE](../architecture/ARCHITECTURE.md) §11, [ADR-0005](../adr/0005-rotary-first-watch.md), [TEST_PLAN](../sdlc/TEST_PLAN.md) §7–§8.

> The watch app is **debug-signed** and installed by side-load. It is not on the Play Store. Never install an APK from an untrusted source; use the artifact attached to a known commit's CI run.

---

## 1. What you need

| Item | Notes |
|---|---|
| Watch with developer options enabled | Galaxy Watch 4 Classic (bezel), Wear OS 4 / API 30+ (the wear module's minSdk is 30) |
| Watch and computer on the same Wi-Fi | Wireless debugging is LAN-only; turn it off afterwards |
| `adb` | Not on PATH in the recon environment (`docs/recon/toolchain.md` B2). Use `$ANDROID_HOME/platform-tools/adb` or `/opt/homebrew/share/android-commandlinetools/platform-tools/adb` |
| CI artifact | The `debug-apks` artifact from a successful run; extract the phone/wear APKs from `apps/wear/build/outputs/apk/{driver,rider}/debug/` |
| Phone (for later checks) | Not required for the standalone test; keep it nearby for comparison |

The workflow uploads `apps/*/build/outputs/apk/**/*.apk` as `debug-apks` ([PLAN](../sdlc/PLAN.md) §5.1). Download the artifact zip, extract the wear APK, and record the commit SHA and artifact name in the bench log. The APK filename is AGP-generated (`app-wear-driver-debug.apk` in the expected scaffold); use the actual extracted file.

---

## 2. Enable wireless debugging

1. On the watch: **Settings → About watch → Software info → tap Build number 7 times** (Wear OS wording varies by build).
2. **Settings → Developer options → Wireless debugging → enable**.
3. Note the **IP address and port** shown (e.g., `192.168.1.50:37000`).
4. Choose **Pair new device**; note the pairing port and six-digit code. The pairing port differs from the connect port.

If the watch cannot join the same network, use a phone hotspot that the computer also joins; do not use a public network.

---

## 3. Pair and connect

Use the full path to `adb` if it is not on PATH.

```sh
# First time only: pair (enter the six-digit code when prompted)
adb pair 192.168.1.50:37000

# Connect (use the wireless-debugging port, not the pairing port)
adb connect 192.168.1.50:5555

adb devices
# expect: 192.168.1.50:5555    device
```

Notes:

- The IP/port changes after a reboot or when wireless debugging is toggled; repeat `adb connect`.
- If `adb devices` shows `offline` or `unauthorized`, revoke debugging authorisations on the watch and re-pair.
- Do not leave wireless debugging enabled after the session.

---

## 4. Install the APK

```sh
# Auto watch (driver flavor)
adb install -r app-wear-driver-debug.apk

# Rider watch (rider flavor)
adb install -r app-wear-rider-debug.apk
```

Verify the package:

```sh
adb shell pm list packages | grep dev.headunits.obd
# dev.headunits.obd.driver   (Auto, phone + watch share this ID)
# dev.headunits.obd.rider    (Rider, phone + watch share this ID)
```

Launch (the launcher entry is the normal path; `monkey` is a fallback that does not assume an Activity class):

```sh
adb shell monkey -p dev.headunits.obd.driver 1
```

Uninstall:

```sh
adb uninstall dev.headunits.obd.driver
```

The watch and phone intentionally share the application ID per line; a debug build has **no application-ID suffix** (ARCHITECTURE §14). Do not install driver and rider builds expecting them to merge; they are separate packages. The watch UI is implemented with Wear Compose (Status/Live/Trip) and the rotary pager. The first install verifies packaging, permissions, demo data, and rotary behavior.

---

## 5. Standalone and demo checks (phone absent)

Run these with the phone's Bluetooth off or the phone left behind.

- [ ] App launches from the watch launcher without the phone.
- [ ] **Demo** starts and shows a Status page with link/verdict/last trip.
- [ ] BLE permission prompt appears in context; denying it shows an actionable state, not a crash.
- [ ] Watch reconnects to the last saved target (v0.1; first-run scanning/provisioning is phase 1.1, otherwise use Demo).
- [ ] Status → Live → Trip pages are reachable by bezel **and** by swipe/tap.
- [ ] Rotary detents fire at page boundaries; page indicator updates; no wrap at the ends.
- [ ] A simulated critical alert is visible on every page and is never bezel-only.
- [ ] Ambient mode is phase 1.1; screen-off behavior is not claimed in v0.1.
- [ ] Screen-off reconnect: after a link drop, the status recovers without a restart.
- [ ] Battery observation recorded for a 1-hour connected session (target ≤ 8% `[PROVISIONAL]`, PRD W-05).

For the non-Classic/emulator fallback, repeat the navigation checks with swipe/tap only; rotary events must be ignored gracefully.

---

## 6. Pairing and permissions on Wear OS

- Scanning uses the same permission split as the phone: API 26–30 needs location for BLE scan; API 31+ uses `BLUETOOTH_SCAN`/`BLUETOOTH_CONNECT`. Accept only what the chosen transport needs.
- Wear OS may restrict background BLE; the app uses a foreground session while active and stops on exit. If the session dies when the screen turns off, record it as a bug, not a workaround.
- Do not grant location "all the time"; it is not required.
- The watch is a **standalone** client in v1. There is no phone relay, tile or complication (phase 2).

---

## 7. Limitations

| Limitation | Consequence |
|---|---|
| Debug-signed, side-loaded | Not distributable; reinstall after a clean build |
| Standalone only | Watch needs its own adapter/kit link; phone relay is phase 2 |
| Single central (v1 bridge policy) | Phone and watch may not both hold the adapter; the second shows `Busy`/`Degraded` |
| No DTC catalog on watch | Codes page shows codes only when present; detail is on the phone |
| No text entry | Setup/calibration stays on the phone |
| No tile/complication | Ambient health lives in the app only |
| Local watch storage only | Uninstall loses the watch's last-trip cache; history is on the phone |
| No Android Go/low-RAM mode | The watch target is Wear OS 4; Rider lightness is UX/polling, not a hardware class |

---

## 8. Troubleshooting

| Symptom | Check |
|---|---|
| `adb devices` empty | Same network, wireless debugging enabled, correct IP/port, firewall |
| `unauthorized` | Accept the prompt on the watch; revoke and re-pair |
| `INSTALL_FAILED_INSUFFICIENT_STORAGE` | Free space; uninstall old debug builds |
| `INSTALL_FAILED_UPDATE_INCOMPATIBLE` | Signature/package mismatch; uninstall both line packages and reinstall |
| App not in launcher | Package installed? `pm list packages`; launch via `monkey`; check Wear manifest/launcher intent |
| No BLE scan | Permission denied, watch BLE off, adapter already connected to phone |
| Rotary does nothing | Device has no bezel, or pager/list focus not active; verify touch parity |
| Haptics missing | System haptics disabled or do-not-disturb; check app setting |
| Session dies in ambient | Expected pause; if it drops the connection entirely, log a bug |
| Battery drain | Screen-on time, polling rate, adapter connection; compare demo vs live |

---

## 9. Cleanup

```sh
adb disconnect 192.168.1.50:5555
```

Turn off wireless debugging on the watch. Record the commit, artifact, watch model, Wear OS version and results in the bench log (TEST_PLAN §10).

---

## 10. Safety

Do not interact with the watch while riding or driving. The watch is a glance/haptic surface, not a control panel. A missing alert is not proof that the vehicle is healthy.

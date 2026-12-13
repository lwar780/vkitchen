# VKitchen — Test Plan

**Status:** pre-alpha. This plan defines verification; **no test has been executed** and no CI run exists.
**Scope:** `:core`, `:app-phone` (driver/rider), `:app-wear` (driver/rider), `:app-headunit` (driver).
**Related:** [PRD](../product/PRD.md) §8, [ARCHITECTURE](../architecture/ARCHITECTURE.md) §4–§14, [PLAN](PLAN.md) §2, [RISKS](RISKS.md).

Test levels: **unit** (JVM, CI), **contract/state** (JVM, CI), **compile/lint** (CI), **manual device** (bench), **field diary** (release gate). No instrumentation, emulator, screenshot or hardware test runs in PR CI ([ADR-0004](../adr/0004-simulation-first-github-actions.md)).

Fixtures are synthesized from public standards and the formulas below. No AGPL golden data, prose or test code is used (`docs/recon/reuse.md` H15, §3.2).

---

## 1. Unit test targets

| Area | Target |
|---|---|
| PID decoding (Mode 01) | 100% of supported PIDs and edge values |
| DTC decoding (Mode 03/07/0A) | All letter prefixes, empty, multiple, malformed |
| ELM327 line codec | Echo/spaces/CRLF/header/multi-frame/error markers |
| VK1 parser | Valid, checksum, version, range, split packets, unknown keys |
| Scheduler | Cadence, priority, backoff, re-init, capability gating, Rider cap |
| Rules/health | Hysteresis, debounce, cooldown, dedupe, severity, stale data |
| Trips/receipt/timeline | Distance, idle, fuel, finalisation, recovery, retention |
| Contracts | Capability hiding, staleness, line metric sets, read-only |
| Rotary navigation | Page index, detents, list-vs-page, no-bezel fallback |

Coverage target for pure logic packages: **≥ 80% line**, with all listed vectors mandatory even if coverage is already met. No flaky tests: three consecutive green runs before a gate.

---

## 2. PID decoding vectors (Mode 01)

Decoders return `Double`; assertions use tolerance `±0.05` unless exact. Inputs are the bytes after the service/PID echo, as an ELM327 would return them.

| ID | PID | Raw response | Formula | Expected |
|---|---|---|---|---|
| RPM-01 | `0C` | `41 0C 1A F8` | `((A*256)+B)/4` | `1726.0` rpm |
| RPM-02 | `0C` | `41 0C 00 00` | same | `0.0` |
| RPM-03 | `0C` | `41 0C FF FF` | same | `16383.75` |
| SPD-01 | `0D` | `41 0D 37` | `A` | `55.0` km/h |
| SPD-02 | `0D` | `41 0D FF` | `A` | `255.0` |
| COOL-01 | `05` | `41 05 7B` | `A-40` | `83.0` °C |
| COOL-02 | `05` | `41 05 00` | `A-40` | `-40.0` °C |
| COOL-03 | `05` | `41 05 FF` | `A-40` | `215.0` °C |
| INT-01 | `0F` | `41 0F 5A` | `A-40` | `50.0` °C |
| THR-01 | `11` | `41 11 80` | `A*100/255` | `50.196…` (display `50.2`) % |
| THR-02 | `11` | `41 11 FF` | same | `100.0` % |
| LOAD-01 | `04` | `41 04 FF` | `A*100/255` | `100.0` % |
| VOLT-01 | `42` | `41 42 30 39` | `((A*256)+B)/1000` | `12.345` V (`±0.001`) |
| VOLT-02 | `42` | `41 42 00 00` | same | `0.0` V (invalid for health; quality suspect) |
| MAF-01 | `10` | `41 10 01 00` | `((A*256)+B)/100` | `2.56` g/s |
| FUEL-01 | `5E` | `41 5E 00 FA` | `((A*256)+B)/20` | `12.5` L/h |
| FLVL-01 | `2F` | `41 2F 80` | `A*100/255` | `50.196…` % |
| STFT-01 | `06` | `41 06 80` | `(A-128)*100/128` | `0.0` % |
| STFT-02 | `06` | `41 06 00` | same | `-100.0` % |
| STFT-03 | `06` | `41 06 FF` | same | `99.21875` % |
| LTFT-01 | `07` | `41 07 FF` | same | `99.21875` % |
| READY-01 | `01` | `41 01 00 07 65 00` | MIL bit + readiness bits | MIL off; readiness counts per J1979 bit map |

Additional assertions:

- Units are fixed per metric; no implicit conversion in the decoder (display conversion happens in UI).
- `NO DATA` for a supported PID demotes that metric to `Unsupported` for the session (LOG-01).
- Values outside physical range (e.g., coolant 215 °C) are still decoded but marked `Suspect` by the rule layer, not clamped in the decoder.
- PID `0100` bitmaps: `BE 3F A8 13` must map to the expected supported set; each of `0100/0120/0140` is tested with all-zero and all-`FF`.

---

## 3. DTC decoding vectors

Format: first byte after `43`/`47`/`4A`: top two bits select `P` (00), `C` (01), `B` (10), `U` (11); remaining 14 bits are the four hex digits.

| ID | Response | Expected |
|---|---|---|
| DTC-01 | `43 01 18 00 00 00 00` | `P0118` |
| DTC-02 | `43 03 00 00 00 00 00` | `P0300` |
| DTC-03 | `43 52 34 00 00 00 00` | `C1234` |
| DTC-04 | `43 81 00 00 00 00 00` | `B0100` |
| DTC-05 | `43 C1 00 00 00 00 00` | `U0100` |
| DTC-06 | `43 01 18 03 00 00 00 00` | `P0118`, `P0300` (order preserved) |
| DTC-07 | `43 00 00 00 00 00 00` | empty list, not null |
| DTC-08 | `47 01 18 …` | pending list; same decoder |
| DTC-09 | `4A 01 18 …` | permanent list; same decoder |
| DTC-10 | `43 01` (truncated) | malformed → typed parse error, no partial code |
| DTC-11 | `43 01 18` with trailing `0:` continuation lines | assembled before decode |

Cross-checks: the same code read by a known external scanner on the bench must match (read-only comparison), but external output is not copied into fixtures.

---

## 4. VK1 parser vectors

Checksum is XOR of all bytes before `*`, two uppercase hex digits.

| ID | Input | Expected |
|---|---|---|
| VK1-01 | `VK1,ver=1,seq=1,t=1000,spd=42.5,rpm=2100,tmp=88,bat=12.4,lean=-12.3,odo=12345.6*27\n` | All 8 values parsed; units fixed; seq 1 |
| VK1-02 | Same line with `\r\n` | Parsed (CR tolerated) |
| VK1-03 | Same line split across two BLE notifications after `spd=4` | Reassembled and parsed once |
| VK1-04 | Same line with `*28` | Rejected (`ChecksumMismatch`), no snapshot |
| VK1-05 | `VK1,ver=2,...` | Rejected (`UnsupportedVersion`), reconnect/HELLO |
| VK1-06 | Missing `ver` | Rejected |
| VK1-07 | Unknown key `foo=1` | Ignored; known keys parsed; debug log |
| VK1-08 | `bat=99` | Out of range → field rejected, snapshot flagged `Suspect` |
| VK1-09 | `spd=abc` | Field rejected, rest parsed, warning |
| VK1-10 | 257-byte line | Rejected (`FrameTooLong`), buffer reset |
| VK1-11 | Two complete lines in one notification | Two snapshots, ordered |
| VK1-12 | Partial line then silence | Discarded after timeout; no stale phantom |
| VK1-13 | `lean=-12.3` on a four-wheeler profile | Metric not exposed; parser retains but engine hides by capability |
| VK1-14 | Duplicate `seq` | Dropped as duplicate |
| VK1-15 | `tmp=88` on a bike with no temp sensor absent key | Metric `Unsupported`, not `0` |

---

## 5. ELM327 codec and session edge cases

### 5.1 Line codec

| ID | Input | Expected |
|---|---|---|
| ELM-01 | `010C\r41 0C 1A F8\r\r>` (echo on) | Echo stripped; one response |
| ELM-02 | `410C1AF8` (spaces off) | Same as `41 0C 1A F8` |
| ELM-03 | `SEARCHING...\r41 0D 37\r\r>` | `SEARCHING...` ignored; speed decoded |
| ELM-04 | `NO DATA\r\r>` | `NoData`, not a parse error |
| ELM-05 | `?\r\r>` | `UnsupportedCommand` |
| ELM-06 | `UNABLE TO CONNECT\r\r>` | `InitFailed`/`ProtocolMismatch` by phase |
| ELM-07 | `BUS INIT: ...ERROR\r\r>` | `BusInitError` |
| ELM-08 | `BUFFER FULL\r\r>` | `BufferFull`; drain and retry once |
| ELM-09 | `STOPPED\r\r>` | `TransportClosed`/cancelled |
| ELM-10 | `7E8 06 41 0C 1A F8 00 00` | 3-hex header and length stripped |
| ELM-11 | `18DAF110 06 41 0D 37 ...` | 29-bit header stripped |
| ELM-12 | `41 0C 1A F8\r41 0C 1A F9\r` (two ECUs) | First complete response used; second logged |
| ELM-13 | `0: 49 02 01 00 00 00 31` continuation lines | Assembled by sequence index |
| ELM-14 | Lowercase `41 0c 1a f8` | Uppercased and decoded |
| ELM-15 | Non-hex `HELLO` | `GarbageResponse`, no exception |
| ELM-16 | Response split at arbitrary byte boundaries | Line assembler buffers until `>`/newline |
| ELM-17 | CR-only line endings | Parsed |
| ELM-18 | Timeout with partial line | Pending query fails; buffer cleared |

### 5.2 Session and init

| ID | Scenario | Expected |
|---|---|---|
| SES-01 | Full init `ATZ→ATE0→ATL0→ATS0→ATSP0→ATST FF` | `Initializing` steps in order, ends `Connected` |
| SES-02 | `ATZ` returns a banner containing `ELM327 v1.5` | Adapter info recorded; continue |
| SES-03 | `ATZ` timeout twice | `InitFailed`; transport closed |
| SES-04 | `ATE0` returns `OK` on second try | Continue; one retry per step |
| SES-05 | Command during init | Rejected/queued; never interleaved |
| SES-06 | Query timeout | `QueryTimeout`, backoff incremented |
| SES-07 | Three consecutive timeouts | Re-init once; if still failing → `Degraded` then `Failed` |
| SES-08 | Transport closes mid-query | Pending query fails as `TransportClosed`; source reconnects |
| SES-09 | Unsupported PID probe | `UnsupportedPid`, cached for session |
| SES-10 | Clear/actuation command attempted by any caller | Rejected by allow-list; test asserts no `04` is ever written |
| SES-11 | Init commands contain only the allow-list | Static + runtime test |

---

## 6. Scheduler, rules, trips, contracts

### 6.1 Scheduler

| ID | Scenario | Expected |
|---|---|---|
| SCH-01 | Fake clock, Auto urgent tier | RPM/speed/throttle at 500 ms, one in flight |
| SCH-02 | Slow tier present | Fuel/trim at 5 s; no starvation over 60 s |
| SCH-03 | Failure then success | Backoff 1, 2, 4, 8, 16, 30 s; reset on success |
| SCH-04 | Capability says MAF unsupported | MAF never queried |
| SCH-05 | DTC sweep | On connect and every 5 min (Auto); once per connect (Rider) |
| SCH-06 | Rider profile | Publication ≤ 2 Hz even if the source emits faster |
| SCH-07 | Screen off with active trip | Urgent tier retained for guardian rules |
| SCH-08 | Two collectors | Snapshot flow conflates; no unbounded queue |
| SCH-09 | Cancel during query | One close, no orphaned coroutine/notification |
| SCH-10 | Re-init after protocol change | Capabilities re-discovered; stale cache cleared |

### 6.2 Rules and health

| ID | Scenario | Expected |
|---|---|---|
| ALR-01 | Coolant 97 → 99 → 99 → 99 | One WATCH after 3 samples |
| ALR-02 | Coolant 99 → 96 → 97 → 99 | No re-fire until below clear threshold (96) and above 98 again |
| ALR-03 | Coolant 106 for 2 samples | One CRITICAL |
| ALR-04 | Same alert within cooldown | Deduped, no notification |
| ALR-05 | Normal drive 20 min | Zero alerts |
| ALR-06 | New stored DTC appears | One WATCH; same code on next poll does not repeat |
| ALR-07 | MIL bit set | Health becomes SERVICE with reason |
| ALR-08 | Voltage 13.9 running → 12.8 | WATCH after debounce; cranking dips suppressed |
| ALR-09 | Stale coolant sample | No new alert from stale data; UI dims |
| ALR-10 | Rider engine temp 112 | WATCH; lean 40° never alerts |
| ALR-11 | Rule reason list | WATCH/SERVICE always has ≥ 1 reason |
| ALR-12 | Health GOOD | No reasons; confidence high |

### 6.3 Trips, receipts, timeline

| ID | Scenario | Expected |
|---|---|---|
| TRP-01 | 60 km/h for 60 s | Distance `1.0 km ± 0.01` |
| TRP-02 | Speed 0 for 90 s, then moving | Idle time `90 s ± 1` |
| TRP-03 | Fuel rate 12.5 L/h for 600 s | Fuel used `2.083 L ± 0.01` |
| TRP-04 | 50 km/h at 12.5 L/h | Economy `25.0 L/100 km` |
| TRP-05 | MAF 14.7 g/s, petrol AFR 14.7, density 745 g/L, 50 km/h | ≈ `9.66 L/100 km` (`± 0.1`), source `MAF` |
| TRP-06 | No fuel rate/MAF | `Unsupported`; receipt omits economy |
| TRP-07 | Ignition off (no RPM/speed 30 s) | Trip finalised once; no duplicates |
| TRP-08 | Process death mid-trip | Journal recovery; receipt `PARTIAL` if tail lost |
| TRP-09 | Clock change/timezone | Duration from monotonic clock; wall times consistent |
| TRP-10 | 31 trips stored | Timeline keeps 30; oldest evicted |
| TRP-11 | New DTC during trip | Listed in receipt; not repeated next trip |
| TRP-12 | Max coolant during trip | Receipt max equals observed peak |
| TRP-13 | Storage full | Finalise fails gracefully; alert `StorageFull`; existing trips intact |

### 6.4 Contracts and product lines

| ID | Scenario | Expected |
|---|---|---|
| CT-01 | Rider config metric set | Contains Speed, EngineTemp, Battery, LeanAngle, Odometer; not Coolant/Fuel/Trim |
| CT-02 | Auto config metric set | Contains Coolant/Fuel/Trim; not LeanAngle |
| CT-03 | Unsupported metric in `ObdUiState` | Hidden, never zero |
| CT-04 | Snapshot age > budget | `Stale` quality |
| CT-05 | `readOnly` | Always `true` in v1 |
| CT-06 | Both lines use the same engine classes | Architecture test; no duplicated parser/health/trip |
| CT-07 | App IDs | `dev.headunits.obd.driver`, `.rider`, `.driver.headunit`; no debug suffix |
| CT-08 | Demo source | No permissions, deterministic seed, same contracts |
| CT-09 | Connection status transitions | Idle→Scanning→Connecting→Initializing→Connected; failure paths typed |

---

## 7. UI compile, lint and watch interaction

### 7.1 Build/lint (CI only)

```sh
./gradlew --no-daemon :core:testDebugUnitTest
./gradlew --no-daemon :core:lintDebug
./gradlew --no-daemon \
  :app-phone:assembleDriverDebug :app-phone:assembleRiderDebug \
  :app-wear:assembleDriverDebug :app-wear:assembleRiderDebug \
  :app-headunit:assembleDriverDebug
./gradlew --no-daemon \
  :app-phone:lintDriverDebug :app-wear:lintDriverDebug :app-headunit:lintDriverDebug
```

Expected results: all tasks succeed; lint has no errors; five APKs exist at the paths in PLAN §5.1; no instrumentation tasks run. If a task name changes, PLAN/ARCHITECTURE/README and the workflow change together.

### 7.2 Rotary-first watch (Galaxy Watch 4 Classic)

Behavior under test is a pure navigation model (unit-testable), plus manual device checks.

| ID | Scenario | Expected |
|---|---|---|
| ROT-01 | Rotate +1 from Status | Page index → Live; one detent haptic at boundary |
| ROT-02 | Rotate -1 from Status | Stays at Status (no wrap), no page-change haptic |
| ROT-03 | Rotate through Status→Live→Trip→(Codes) | Pages in order; indicator updates; same pages via swipe/tap |
| ROT-04 | Vertical list focused (Codes) | Rotary scrolls the list, does not change page |
| ROT-05 | List at top/bottom, continue rotating | Consumed at edge; no page switch unless list focus released |
| ROT-06 | No-bezel device (Watch 4 non-Classic / emulator) | Swipe/tap reach all pages; rotary events ignored gracefully |
| ROT-07 | Tap/center on a page | Selects the page's single action; never required for a critical alert |
| ROT-08 | Critical alert | Visible on every page via banner; not bezel-only |
| ROT-09 | Ambient mode | Dimmed, polling paused; resume restores page and values |
| ROT-10 | Reconnect while on Trip | Status indicator recovers; page not reset unexpectedly |
| ROT-11 | Content descriptions | Rotary/swipe/tap destinations all have descriptions; severity not colour-only |
| ROT-12 | Round safe area | Content does not clip at 360×360/396×396; `ScalingLazyColumn`/`PositionIndicator`/`TimeText` used |

Implementation constraints: Wear Compose rotary APIs (`RotaryScrollEvent`/`RotaryScrollable`) or Horologist equivalent; consume only when the pager/list is active; haptic detents at page boundaries; visible page indicator; no critical action reachable only by bezel. Decision: [ADR-0005](../adr/0005-rotary-first-watch.md).

### 7.3 Manual UI matrix

| Surface | Checks |
|---|---|
| Phone (API 26 Honor Pad 5) | Large screen, font scaling 1.3×, rotation, permission dialogs |
| Phone (API 36) | BLE nearby-devices flow, local-network prompt for TCP, notification permission |
| Watch (Galaxy Watch 4 Classic) | Rotary, haptics, ambient, round clipping, standalone connect |
| Watch (non-bezel if available) | Fallback gestures only |
| Head unit (Honor Pad 5 + actual unit) | Night palette, legibility at distance, no GMS crash, drive lockout, banner |

---

## 8. Device matrix

| Device | API | Role | Required runs |
|---|---|---|---|
| Honor Pad 5 (3/4 GB, 1920×1200) | 26 | Oldest target, tablet/head-unit-like | Phone driver/rider install; legacy BLE location permission; head-unit build; font scaling |
| Companion phone | 36 | Newest target | BLE permissions; TCP + Android 16 local-network behavior; notifications; all phone flows |
| Samsung Galaxy Watch 4 Classic | Wear OS 4 (API 30+) | Watch target | Install, standalone connect, rotary, haptics, ambient, battery |
| Galaxy Watch 4 (non-Classic) or Wear emulator | 30+ | No-bezel fallback | Swipe/tap parity; rotary no-op |
| Aftermarket Android head unit | 26+ (assumed) | Auto ambient surface | Install without GMS, night legibility, lockout, banner |
| Bench ESP32-S3 | — | Bridge/kit | VK1 framing, reconnect, UUID scan, range |
| Bench ELM327 BLE + TCP (+ SPP if available) | — | Adapters | Init, PID sanity, DTC read, 20-min session |

Android-specific checks: API 26 requires `ACCESS_FINE_LOCATION` for scan; API 31+ uses `BLUETOOTH_SCAN`/`BLUETOOTH_CONNECT`; API 33+ notifications; API 34+ FGS type; API 36 local-network permission for TCP (RISK R-14).

---

## 9. Manual bench tests

### 9.1 VKitchen Auto

1. **Adapter discovery**: scan, select, connect, record adapter name/firmware/protocol; repeat after app restart (auto-connect once).
2. **PID sanity at idle**: RPM 700–900, speed 0, coolant 70–95 °C after warm-up, voltage 13.5–14.5 V running `[PROVISIONAL]`.
3. **DTC read**: compare with a known scanner; read-only, no clear; catalog entry and urgency render.
4. **20-minute drive**: zero false critical alerts; receipt distance within 2% of odometer; max coolant plausible.
5. **Reconnect**: power-cycle adapter and toggle Bluetooth; session recovers within 10 s or shows a typed error.
6. **Process death**: kill the app mid-trip; reopen; trip recovered/partial as specified.
7. **Watch**: install CI APK (install-watch runbook), standalone connect, rotary pages, haptic, ambient, battery delta.
8. **Head unit**: install on Honor Pad 5 and the actual unit; night palette; no text entry while moving; banner not covering speed.
9. **Permission denials**: deny BLE/notifications/local network; each shows an actionable state, demo still works.
10. **Read-only audit**: log every command sent; assert only the allow-list appears.

### 9.2 VKitchen Rider

1. **Wheel calibration**: 10 wheel rotations over a measured distance; error ≤ 2%.
2. **Engine temperature**: compare against a reference probe at idle/warm; record offset.
3. **Battery voltage**: compare against a multimeter at rest and running; divider calibration.
4. **Lean**: static angles against a phone/gauge at 0°, 15°, 30°; zero drift after calibration.
5. **Sensor loss**: disconnect the kit mid-ride; stale within 3 s; reconnect; receipt quality flag.
6. **VK1 integrity**: corrupt a frame (checksum) in a test build; parser rejects, no phantom values.
7. **Simulated ride**: 20 minutes demo; no fuel/trim/coolant/DTC UI; receipt fields complete.
8. **Resource gates**: APK size, cold start, 1-hour battery/poll-rate record.

**Safety preconditions for any vehicle test**: bench checklist complete, fused/protected power, read-only allow-list verified, no actuation hardware connected, second person present for the first drive, and the relevant risk row reviewed.

---

## 10. CI reporting and evidence

- PR evidence: links to the four CI jobs; artifact names/sizes; for UI changes, screenshots from demo.
- Bench evidence: a log entry with date, device, adapter/firmware, app version/commit, scenario, expected vs actual, pass/fail, and a photo/serial excerpt where relevant.
- Field diary: per drive/ride, alerts fired, false positives, disconnects, receipt plausibility, battery observations.
- A gate is not passed by "CI green" alone when its checklist includes bench or field evidence (PLAN §2).

## 11. Clean-room and fixture hygiene

- All fixtures are synthesized from SAE J1979/ISO 15765 formulas and public ELM327 behavior; no HUR/pad5 test files, golden scans or prose are copied.
- pad5's `tools/obd_sim.py` is AGPL and may be used only as an internal, unmodified bench aid; it is never shipped, never committed into `:core`, and never used as a fixture source for distributed tests (`docs/recon/reuse.md` P10).
- Any externally sourced DTC description table is checked for redistribution rights before bundling.

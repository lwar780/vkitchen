# VKitchen — Test Plan

**Status:** pre-alpha vertical slice. The pins were corrected after the first CI failure; the current `main` has a green GitHub Actions run with **96 unit tests passing (89 core + 7 data), lint clean, and five debug APKs assembled**. Hardware/bench items below remain pending.
**Scope:** `:core` (Kotlin/JVM), `:data` (Android library), `:ui` (Compose library), `:app-phone` (driver/rider), `:app-wear` (driver/rider), `:app-headunit` (driver).
**Authority:** [`CORE_API.md`](../architecture/CORE_API.md) is the frozen contract; vectors below use its names and signatures.
**Related:** [PRD](../product/PRD.md) §8, [ARCHITECTURE](../architecture/ARCHITECTURE.md), [PLAN](PLAN.md), [RISKS](RISKS.md).

Test levels: **unit** (JVM, CI), **contract/state** (JVM, CI), **compile/lint** (CI), **manual device** (bench), **field diary** (release gate). No instrumentation, emulator, screenshot or hardware test runs in PR CI ([ADR-0004](../adr/0004-simulation-first-github-actions.md)).

Fixtures are synthesized from public standards and the formulas below. No AGPL golden data, prose or test code is used (`docs/recon/reuse.md` H15, §3.2).

---

## 1. Test targets

| Area | Target |
|---|---|
| `PidDecoders` (Mode 01) | Every supported PID and boundary values |
| DTC decoding (`Elm327Client.readDtcs`) | P, C, B, U prefixes, multiple/empty/malformed |
| `Elm327Protocol.parse` | Data/NoData/Ok/Error, headers, multi-line, garbage |
| `Elm327Client` | Init order, retry/backoff, query, voltage, DTCs, allow-list |
| VK1 (`SensorFrameParser`/`SensorLineCodec`) | Version, checksum, units, unknown keys, malformed, round-trip |
| Polling profile/scheduler | Frozen cadences, single in-flight, capability gating, backoff |
| Rules/health | Hysteresis, cooldown, severity, stale data, demo scenarios |
| Trips/history | Distance, idle, fuel, finalisation, recovery, 30-trip limit |
| `:data` | SettingsRepository/TripStore behavior, atomicity, retention |
| `:ui` | `VehicleUiState` mapping, capability hiding, actions, staleness |
| Watch/rotary | Page index, detents, list-vs-page, no-bezel, ambient |

Coverage target for `:core` pure logic: **≥ 80% line**, with every listed vector mandatory. No flaky tests: three consecutive green runs before a gate.

---

## 2. PID decoding vectors (Mode 01)

`PidDecoders` takes the response payload bytes (after service/PID) and returns `Int?`/`Double?`. Assertions use exact integers and `±0.05` for doubles unless noted.

| ID | PID | Bytes | Formula | Expected |
|---|---|---|---|---|
| RPM-01 | `0C` | `1A F8` | `((A*256)+B)/4` | `1726` rpm |
| RPM-02 | `0C` | `00 00` | same | `0` |
| RPM-03 | `0C` | `FF FF` | same | `16383` (integer division) |
| SPD-01 | `0D` | `37` | `A` | `55` km/h |
| SPD-02 | `0D` | `FF` | `A` | `255` |
| COOL-01 | `05` | `7B` | `A-40` | `83` °C |
| COOL-02 | `05` | `00` | `A-40` | `-40` |
| COOL-03 | `05` | `FF` | `A-40` | `215` |
| INT-01 | `0F` | `5A` | `A-40` | `50` °C |
| THR-01 | `11` | `80` | `A*100/255` | `50.196…` % |
| THR-02 | `11` | `FF` | same | `100.0` |
| LOAD-01 | `04` | `FF` | `A*100/255` | `100.0` % |
| VOLT-01 | `42` | `30 39` | `((A*256)+B)/1000` | `12.345` V (`±0.001`) |
| VOLT-02 | `42` | `00 00` | same | `0.0` V (suspect; consumer decides) |
| MAF-01 | `10` | `01 00` | `((A*256)+B)/100` | `2.56` g/s |
| FUEL-01 | `5E` | `00 FA` | `((A*256)+B)/20` | `12.5` L/h |
| FLVL-01 | `2F` | `80` | `A*100/255` | `50.196…` % |
| STFT-01 | `06` | `80` | `(A-128)*100/128` | `0.0` % |
| STFT-02 | `06` | `00` | same | `-100.0` |
| STFT-03 | `06` | `FF` | same | `99.21875` |
| LTFT-01 | `07` | `FF` | same | `99.21875` |

Additional assertions:

- Null/truncated payload returns `null`, never 0.
- Units are fixed; display conversion happens in `:ui`/surface, not the decoder.
- Capability discovery (`0100/0120/0140`) maps bitmaps to `MetricCapabilities.supported`; test all-zero, all-`FF`, and one known bitmap.
- A `NoData` response for a supported PID removes that metric from the session's supported set.

---

## 3. DTC decoding vectors

`Elm327Client.readDtcs(): Result<List<String>>` returns formatted codes. The first payload byte after `43`/`47`/`4A`: top two bits select `P` (00), `C` (01), `B` (10), `U` (11); the remaining 14 bits are the four hex digits.

| ID | Fake response | Expected |
|---|---|---|
| DTC-01 | `43 01 18 00 00 00 00` | `[P0118]` |
| DTC-02 | `43 03 00 00 00 00 00` | `[P0300]` |
| DTC-03 | `43 52 34 00 00 00 00` | `[C1234]` |
| DTC-04 | `43 81 00 00 00 00 00` | `[B0100]` |
| DTC-05 | `43 C1 00 00 00 00 00` | `[U0100]` |
| DTC-06 | `43 01 18 03 00 00 00 00` | `[P0118, P0300]` (order preserved) |
| DTC-07 | `43 00 00 00 00 00 00` | empty list, not failure |
| DTC-08 | `47 01 18 …` | pending codes; same formatting |
| DTC-09 | `4A 01 18 …` | permanent codes; same formatting |
| DTC-10 | `43 01` (truncated) | failure, no partial code |
| DTC-11 | `43 01 18` with `0:` continuation lines | assembled before decode |

Cross-check on the bench: the same code read by a known external scanner must match (read-only comparison). External output is not copied into fixtures.

---

## 4. VK1 parser vectors

Frozen format ([CORE_API](../architecture/CORE_API.md#esp32-sensor-line-protocol-vk1), [ADR-0006](../adr/0006-vk1-wire-format.md)):

```text
VK1,ver=1,seq=1,t=1700000000000,spd=42.5,rpm=2100,tmp=88,bat=12.4,lean=-12.3,odo=12345.6*10
```

Checksum = XOR of all bytes before `*`, two uppercase hex digits.

| ID | Input | Expected |
|---|---|---|
| VK1-01 | The line above + `\n` | `SensorFrame` values: Speed 42.5, Rpm 2100, EngineTempC 88, BatteryVolts 12.4, LeanAngleDeg -12.3, OdometerKm 12345.6; sequence 1 |
| VK1-02 | Same with `\r\n` | Parsed; CR tolerated |
| VK1-03 | Same with `*11` | `Result.failure` (checksum) |
| VK1-04 | `ver=2` with valid checksum | `Result.failure` (unsupported version) |
| VK1-05 | Missing `ver` | Failure |
| VK1-06 | `foo=1` added, checksum recomputed | Parsed; unknown key ignored |
| VK1-07 | `spd=abc` | Failure (malformed numeric field) |
| VK1-08 | Missing `spd` | Parsed without Speed; missing means unsupported |
| VK1-09 | 257-byte line | Failure (frame too long) |
| VK1-10 | More than 20 fields | Failure |
| VK1-11 | Duplicate `seq` | Consumer drops as duplicate; parser still returns a frame |
| VK1-12 | `SensorLineCodec.encode(frame)` → parse | Round-trips values/sequence/timestamp (checksum valid) |
| VK1-13 | Field split across BLE notifications | Transport reassembles until `\n`; parser sees one line (test at transport/source layer) |
| VK1-14 | Partial line then disconnect | Discarded; no phantom snapshot |
| VK1-15 | `lean=-12.3` in an Auto profile | Parser returns it; engine hides by capability |

---

## 5. ELM327 parsing and client vectors

### 5.1 `Elm327Protocol.parse`

| ID | Raw | Expected |
|---|---|---|
| PAR-01 | `41 0C 1A F8` | `ElmResponse.Data` with payload bytes |
| PAR-02 | `410C1AF8` | `Data` (spaces optional) |
| PAR-03 | `7E8 06 41 0C 1A F8 00 00` | `Data`; header/length stripped |
| PAR-04 | `18DAF110 06 41 0D 37 …` | `Data`; 29-bit header stripped |
| PAR-05 | `41 0C 1A F8\r41 0C 1A F9` | `Data`; first complete response used; extras tolerated |
| PAR-06 | `0: 49 02 01 00 00 00 31` continuation | `Data` assembled |
| PAR-07 | `NO DATA` | `NoData` |
| PAR-08 | `OK` | `Ok` |
| PAR-09 | `?` | `Error` |
| PAR-10 | `UNABLE TO CONNECT` | `Error` |
| PAR-11 | `BUS INIT: ...ERROR` | `Error` |
| PAR-12 | `BUFFER FULL` | `Error` |
| PAR-13 | `SEARCHING...\r41 0D 37` | `Data`; noise ignored |
| PAR-14 | `HELLO` / non-hex garbage | `Error`, no exception |
| PAR-15 | Empty string / whitespace | `Error` |

### 5.2 `Elm327Client` with a fake transport

| ID | Scenario | Expected |
|---|---|---|
| CLI-01 | Scripted `OK` for AT steps, bitmap for `0100` | `initialize()` succeeds; commands in order `ATZ, ATE0, ATL0, ATS0, ATSP0, ATST FF` (plus identity/bitmaps) |
| CLI-02 | `ATZ` times out twice | `Result.failure`; transport closed |
| CLI-03 | `ATE0` returns error once, then `OK` | One retry; success |
| CLI-04 | `query(Pids.RPM)` with `41 0C 1A F8` | Bytes decode to 1726 via `PidDecoders.rpm` |
| CLI-05 | `query` timeout | `Result.failure`; backoff incremented |
| CLI-06 | Three consecutive timeouts | Re-init attempted; failure surfaced if still failing |
| CLI-07 | `batteryVoltage()` with `41 42 30 39` | `12.345` |
| CLI-08 | `readDtcs()` with DTC vector | Codes as §3 |
| CLI-09 | Any attempt to send `04`/clear/actuation | Rejected/absent; test asserts command log contains only the allow-list |
| CLI-10 | `disconnect()` mid-query | Pending query fails; `close()` called once; no orphan coroutine |
| CLI-11 | Capability probe bit set but `NoData` | Metric removed from supported set |

Transport framing (echo removal, notification assembly, CR/LF) is tested at the `ElmTransport` implementation with a fake BLE/TCP link; `Elm327Client` sees whole responses.

---

## 6. Scheduler, rules, trips, contracts

### 6.1 Polling profile

Frozen defaults in `CORE_API`:

| Field | Default | Test |
|---|---|---|
| `rpm` | 100 ms | exact value |
| `speed` | 200 ms | exact value |
| `temperature` | 1 s | exact value |
| `battery` | 2 s | exact value |
| `fuel` | 1 s | exact value |
| `trims` | 1 s | exact value |

| ID | Scenario | Expected |
|---|---|---|
| SCH-01 | `ProductLines.Rider.pollProfile` | Every interval ≥ the Auto default (never faster) |
| SCH-02 | Scheduler with fake clock | Respects `Pid.minInterval`; one query in flight |
| SCH-03 | Unsupported metric | Never queried |
| SCH-04 | Failure then success | Backoff 1, 2, 4, 8, 16, 30 s cap; reset on success |
| SCH-05 | Screen off with active trip | Guardian-critical cadence retained; others may slow |
| SCH-06 | Rider publication | ≤ 2 Hz even if source emits faster |
| SCH-07 | DTC refresh | Auto on connect + periodic; Rider on connect only (no sweep while moving) |
| SCH-08 | Cancellation | `close()` once; no post-cancel emissions |

### 6.2 Rules and health

| ID | Scenario | Expected |
|---|---|---|
| HLTH-01 | `DemoVehicleConnection` `Normal` | `HealthState.Good`; empty reasons |
| HLTH-02 | `Overheat` scenario | `Watch` then `Service` per thresholds; reasons non-empty |
| HLTH-03 | `LowBattery` scenario | `Watch` with a battery reason |
| HLTH-04 | `Dtc` scenario | `Watch`/`Service` plus a `DiagnosticTroubleCode` |
| HLTH-05 | Alert severity | `Info`/`Warning`/`Critical` map to the surface behavior; no colour-only meaning |
| HLTH-06 | Hysteresis (rule layer) | Coolant crossing 98 → one alert; clear threshold required before re-fire |
| HLTH-07 | Cooldown/dedup | Same alert id within cooldown not re-emitted |
| HLTH-08 | Stale snapshot | No new alert from data older than its budget; UI dims |
| HLTH-09 | Rider engine temp/lean | Temp rule applies; lean never raises a live alert (post-ride summary only) |

Threshold values are product defaults `[PROVISIONAL]` (PRD §7); tests assert the rule behavior, not a claim that 98 °C is universally correct.

### 6.3 Trips, receipts, history

| ID | Scenario | Expected |
|---|---|---|
| TRP-01 | 60 km/h for 60 s | `distanceKm = 1.0 ± 0.01` |
| TRP-02 | Speed 0 for 90 s then moving | `idleSeconds = 90 ± 1` |
| TRP-03 | Fuel rate 12.5 L/h for 600 s | `fuelUsedLiters = 2.083 ± 0.01` |
| TRP-04 | 50 km/h at 12.5 L/h | `fuelEconomyLp100km = 25.0` |
| TRP-05 | MAF 14.7 g/s, petrol AFR 14.7, density 745 g/L, 50 km/h | ≈ `9.66 L/100 km` (`±0.1`), source understood as MAF-derived |
| TRP-06 | No fuel rate/MAF | fuel fields `null`; UI shows "not supported" |
| TRP-07 | End of trip | One `TripReceipt`; no duplicate on repeated finalise |
| TRP-08 | Process death mid-trip | Either a valid receipt or no receipt; never a corrupt/partial record (v0.1 has no quality field) |
| TRP-09 | Clock change/timezone | Duration from a monotonic source; wall times consistent |
| TRP-10 | 31 receipts stored | `TripStore.recent()` returns 30; oldest evicted |
| TRP-11 | New DTC during trip | Listed in `newDtcs`; not repeated next trip |
| TRP-12 | Max coolant/engine temp/lean | Receipt maxima equal observed peaks |
| TRP-13 | `clear()` | Empties store; no partial rows |
| TRP-14 | JSONL append + finalise | Valid receipt after restart; truncated tail ignored; no corrupt record |
| TRP-15 | Fuel cost | With a local price set, cost = litres × price; unset → cost hidden, economy still shown |

`:data` tests use a fake/in-memory `TripStore` plus a DataStore test for settings; no instrumentation.

### 6.4 Contracts and UI state

| ID | Scenario | Expected |
|---|---|---|
| CT-01 | `ProductLines.Rider.metrics` | Contains Speed, Rpm, EngineTempC, BatteryVolts, LeanAngleDeg, OdometerKm; not CoolantC/Fuel/Trims |
| CT-02 | `ProductLines.Auto.metrics` | Contains CoolantC/Fuel/Trims; not LeanAngleDeg |
| CT-03 | `MetricCapabilities` missing a metric | `VehicleUiState` hides it; never renders 0 |
| CT-04 | Old `VehicleSnapshot.timestamp` | UI derives stale/dim; no fake fresh value |
| CT-05 | Read-only | No clear/actuation action exists in `VehicleAction`; command allow-list test |
| CT-06 | Both lines use the same engine | No duplicated parser/health/trip classes; module dependency check |
| CT-07 | App IDs | `dev.headunits.obd.driver`, `.rider`, `.driver.headunit`; no debug suffix |
| CT-08 | `DemoVehicleConnection` | Works offline; seeded trips in `history`; `lastTrip` present |
| CT-09 | `VehicleAction` | Connect/Disconnect/RunPreDrive/RefreshDtcs/StartDemo/SaveProfile/ClearTrips map to facade calls |
| CT-10 | `SettingsRepository` | Profile/lastTarget/demoMode round-trip; restart restores |
| CT-11 | `VehicleUiState` | One state object; no second connection/transport reference |

---

## 7. UI compile, lint and watch interaction

### 7.1 Build/lint (CI)

Exact workflow command:

```sh
./gradlew --no-daemon test lint assembleDebug
```

Focused:

```sh
./gradlew --no-daemon :core:test
./gradlew --no-daemon :app-phone:assembleDriverDebug :app-phone:assembleRiderDebug
```

Expected: all tasks succeed; lint has no errors; `apps/*/build/outputs/apk/**/*.apk` artifacts exist for both flavors of phone/wear and the head unit. No instrumentation tasks run.

### 7.2 Rotary-first watch (Galaxy Watch 4 Classic)

Behavior is a pure navigation model (unit-testable) plus manual device checks.

| ID | Scenario | Expected |
|---|---|---|
| ROT-01 | Rotate +1 from Status | Page → Live; one detent haptic at boundary |
| ROT-02 | Rotate -1 from Status | Stays at Status; no page-change haptic |
| ROT-03 | Rotate through Status→Live→Trip→(Codes) | Order preserved; indicator updates; same pages via swipe/tap |
| ROT-04 | Vertical list focused (Codes) | Rotary scrolls list; no page change |
| ROT-05 | List at edge, continue rotating | Consumed at edge; no page switch unless focus released |
| ROT-06 | No-bezel device (Watch 4 non-Classic / emulator) | Swipe/tap reach all pages; rotary ignored gracefully |
| ROT-07 | Tap/center | Selects the page's single action; never required for a critical alert |
| ROT-08 | Critical alert | Visible on every page; not bezel-only |
| ROT-09 | Ambient mode | Dimmed, polling paused; resume restores page/values |
| ROT-10 | Reconnect while on Trip | Status recovers; page not reset unexpectedly |
| ROT-11 | Accessibility | Rotary/swipe/tap destinations have descriptions; severity not colour-only |
| ROT-12 | Round safe area | No clipping at 360×360/396×396; `ScalingLazyColumn`/`PositionIndicator`/`TimeText` |

Constraints: Wear Compose rotary APIs (`RotaryScrollEvent`/`RotaryScrollable`) or Horologist; consume only when pager/list active; haptic detents; visible indicator. Decision: [ADR-0005](../adr/0005-rotary-first-watch.md).

### 7.3 Manual UI matrix

| Surface | Checks |
|---|---|
| Phone (Honor Pad 5, API 26) | Large screen, font scaling 1.3×, rotation, legacy BLE location permission |
| Phone (API 36) | Nearby-devices permissions, local-network prompt for TCP, notifications |
| Watch (Watch 4 Classic) | Rotary, haptics, ambient, round clipping, standalone connect |
| Watch (non-bezel/emulator) | Swipe/tap parity; rotary no-op |
| Head unit (Honor Pad 5 + actual unit) | Night palette, distance legibility, no GMS crash, drive lockout, banner |

---

## 8. Device matrix

| Device | API | Role | Required runs |
|---|---|---|---|
| Honor Pad 5 (3/4 GB, 1920×1200) | 26 | Oldest target; large screen/head-unit-like | Phone driver/rider; legacy BLE location flow; head-unit build; font scaling |
| Companion phone | 36 | Newest target | BLE permissions; TCP + Android 16 local-network behavior; notifications; all phone flows |
| Samsung Galaxy Watch 4 Classic | Wear OS 4 (API 30+) | Watch target | Install, standalone, rotary, haptics, ambient, battery |
| Galaxy Watch 4 non-Classic / Wear emulator | 30+ | No-bezel fallback | Swipe/tap parity; rotary no-op |
| Aftermarket Android head unit | 26+ (assumed) | Auto ambient | Install without GMS, night legibility, lockout, banner |
| Bench ESP32-S3 | — | Bridge/kit | VK1 framing, reconnect, UUID scan, range |
| Bench ELM327 BLE + TCP (+ SPP) | — | Adapters | Init, PID sanity, DTC read, 20-min session |

Android checks: API 26 location-for-scan; API 31+ nearby-devices; API 33+ notifications; API 34+ FGS type. At target 36, TCP works with `INTERNET`; target-37 `ACCESS_LOCAL_NETWORK` is a future migration test (RISK R-10).

---

## 9. Manual bench tests

### 9.1 VKitchen Auto

1. **Adapter discovery**: scan/select/connect; record adapter name/firmware/protocol; restart → auto-connect once.
2. **PID sanity at idle**: RPM 700–900, speed 0, coolant 70–95 °C warm, voltage 13.5–14.5 V running `[PROVISIONAL]`.
3. **DTC read**: compare with a known scanner; read-only, no clear; description/severity render.
4. **20-minute drive**: zero false critical alerts; receipt distance within 2% of odometer; max coolant plausible.
5. **Reconnect**: power-cycle adapter/toggle Bluetooth; recover within 10 s or show a typed error.
6. **Process death**: kill mid-trip; reopen; receipt recovered or absent, never corrupt.
7. **Watch**: install CI APK (install-watch runbook), standalone connect, rotary pages, haptic, ambient, battery delta.
8. **Head unit**: install on Honor Pad 5 and actual unit; night palette; no text entry while moving; banner not covering speed.
9. **Permission denials**: deny BLE/notifications/local network; actionable state; demo still works.
10. **Read-only audit**: log every command; only the allow-list appears.

### 9.2 VKitchen Rider

1. **Wheel calibration**: 10 rotations over a measured distance; error ≤ 2%.
2. **Engine temperature**: reference probe at idle/warm; record offset.
3. **Battery voltage**: multimeter at rest/running; divider calibration.
4. **Lean**: static 0/15/30° against a gauge; zero drift after calibration.
5. **Sensor loss**: disconnect mid-ride; stale within 3 s; reconnect; receipt reflects missing data honestly.
6. **VK1 integrity**: bad checksum/version frames rejected; no phantom values.
7. **Simulated ride**: 20 min demo; no fuel/trim/coolant/DTC UI; receipt fields complete.
8. **Resource gates**: APK size, cold start, 1-hour battery/poll-rate record.

**Safety preconditions for any vehicle test**: bench checklist complete, fused/protected power, read-only allow-list verified, no actuation hardware connected, second person present for the first drive, relevant risk row reviewed.

---

## 10. CI reporting and evidence

- PR evidence: CI run link; artifact name/size; screenshots from demo for UI changes.
- Bench evidence: date, device, adapter/firmware, app version/commit, scenario, expected vs actual, pass/fail, photo/serial excerpt where relevant.
- Field diary: per drive/ride, alerts fired, false positives, disconnects, receipt plausibility, battery observations.
- A gate is not passed by "CI green" alone when its checklist includes bench or field evidence (PLAN §2).

## 11. Clean-room and fixture hygiene

- All fixtures are synthesized from SAE J1979/ISO 15765 formulas and public ELM327 behavior; no HUR/pad5 test files, golden scans or prose are copied.
- pad5's `tools/obd_sim.py` is AGPL and may be used only as an internal, unmodified bench aid; never shipped, never committed into `:core`, never a fixture source for distributed tests (`docs/recon/reuse.md` P10).
- Any externally sourced DTC description table is checked for redistribution rights before bundling. OBDex (CC0 data/MIT code) may supply a compact subset later; v0.1 uses a curated catalog and synthetic golden vectors.

# VKitchen — Product Requirements Document

**Status:** pre-alpha scaffold. Gradle modules, the frozen core API and CI exist; screens are placeholders. No verified build or field test is recorded.
**Scope:** VKitchen Core (engine), VKitchen Auto (four-wheeler), VKitchen Rider (two-wheeler).
**Sources:** `docs/recon/idea.md`, `docs/recon/reuse.md`, `docs/recon/toolchain.md`, `kitchen/raw/esp32-1.md` (local-only). Product-line split is a post-recon decision recorded here and in ADR-0003.
**Related:** [ARCHITECTURE](../architecture/ARCHITECTURE.md), [CORE_API](../architecture/CORE_API.md) (frozen v0.1 contract), [BACKLOG](BACKLOG.md), [TEST_PLAN](../sdlc/TEST_PLAN.md), [RISKS](../sdlc/RISKS.md).

---

## 1. Problem

Older vehicles give their owners almost no information until something is already wrong. The source note describes a 2016 Honda Amaze S MT whose coolant gauge is effectively a blue/red light and whose check-engine light carries no explanation (`kitchen/raw/esp32-1.md:4-5`; `docs/recon/idea.md` §3.1). The owner wants modern-car awareness — exact temperature, battery health, a readable fault, a trip record — without replacing the cluster or cutting factory wiring (`kitchen/raw/esp32-1.md:1-2,10`).

The same owner also rides a 2016 Jupiter scooter with **no ECU at all** (`kitchen/raw/esp32-1.md:21`; `docs/recon/idea.md` §2). OBD assumptions do not transfer. Any product that treats the bike as "a car with fewer cylinders" will fail at the first connector.

Three frictions recur across both vehicles:

1. **Latency of truth.** By the time a light or a breakdown reveals a problem, the cheap intervention window has closed (coolant, battery, a stored code).
2. **Explanation gap.** A code number is not a decision. The owner needs severity, likely cause, and a clear next step in plain language (`kitchen/raw/esp32-1.md:5`).
3. **Attention cost.** Gauges and dashboards add distraction. The useful product is quiet until it has something actionable to say (`kitchen/raw/esp32-1.md:10-13`; `docs/recon/idea.md` §11, "false alerts cause distraction").

VKitchen's answer is a **read-only, local-first companion** organized around three moments — pre-drive check, in-drive guardian, post-drive receipt — with a watch for the moment, a phone for depth, and a head unit for ambience. The bike gets the same engine with a lighter surface and an ESP32 sensor kit instead of an OBD assumption.

### 1.1 What success looks like for the owner

> "I glance once before I start, I am not interrupted while driving unless something matters, and when I park I get a receipt I actually understand. Nothing leaves my phone."

---

## 2. Product principles

| # | Principle | Product rule |
|---|---|---|
| P1 | Silence is a feature | No alert without a rule, N-sample confirmation, hysteresis and cooldown. No "connected" celebration. |
| P2 | Read-only trust badge | No clear, no coding, no actuation in v1. The badge is visible on every connection-bearing screen. |
| P3 | Watch first, phone for depth, head unit for ambient | One job per surface. No surface is a smaller copy of another. |
| P4 | Local-first, no subscription | Vehicle profile, trips, health history and DTC history stay in app storage. No account, no upload. |
| P5 | Graceful degradation | Unsupported metrics are hidden, never shown as zero or error. Old adapters and missing sensors are normal. |
| P6 | Demo before hardware | Every flow works against a deterministic simulated source with fault injection. |
| P7 | One engine, two lines | Auto and Rider differ by configuration, capabilities and UI density — not by code forks. |
| P8 | Glanceable, not interactive | Driving/running surfaces are read-only and require no touch. Setup happens parked. |

---

## 3. Personas

### 3.1 Primary — "Owner-driver" (VKitchen Auto)

- **Context:** 2016 Honda Amaze S MT, Delhi; DIY-comfortable; phone always present; occasionally a passenger drives.
- **Today:** watches a blue/red coolant light; uses a generic scanner or a garage for codes; tracks mileage by fuel receipts.
- **Wants:** early warning before damage, a plain-English code explanation, a trip record, and no new dash clutter (`kitchen/raw/esp32-1.md:4-9,19`).
- **Constraints:** no cutting wires; stock cluster untouched; hidden install; a cheap ELM327 adapter is acceptable (`kitchen/raw/esp32-1.md:1-2,10`).
- **Trust threshold:** one false "critical" alert in a fortnight loses the product.

### 3.2 Primary — "Daily rider" (VKitchen Rider)

- **Context:** 2016 Jupiter, no ECU; commutes daily; phone in pocket; gloves on; sunlight readable only at a glance.
- **Today:** no instrumentation beyond an analog speedometer and a fuel gauge; no engine temperature; no trip data.
- **Wants:** engine temperature and battery confidence, a lean/odometer record, and a hazard cue that does not require looking down (`kitchen/raw/esp32-1.md:24-25,31-32`).
- **Constraints:** must not assume OBD; must not require a head unit; watch battery and phone battery matter; installation must be removable and fail-safe.
- **Trust threshold:** a sensor that drifts or needs re-pairing weekly is worse than no sensor.

### 3.3 Secondary — "Second driver / household member"

- Uses the car without configuring anything. Needs the pre-drive verdict and active alerts only. Never sees settings, DTC lists or timeline unless they choose to.

### 3.4 Anti-persona — "Fleet operator / tuner"

- Wants multi-vehicle fleets, remote dashboards, code clearing, or ECU modification. Out of scope for v1 (see §6.2 non-goals). Designing for them would force accounts, cloud, and write access.

---

## 4. Jobs to be done

| ID | When | I want to | So that | Line |
|---|---|---|---|---|
| J1 | Before I turn the key | see one verdict — all clear or one thing to watch — in under 10 seconds | I can decide whether to drive, check something, or book service | Auto |
| J2 | Before I ride | know the sensor link is alive, the battery is sane, and engine temp is cold-normal | I do not discover a dead sensor mid-ride | Rider |
| J3 | While driving | be told only when coolant, voltage, RPM or a new DTC crosses a line | I can act without watching a gauge | Auto |
| J4 | While riding | feel a haptic or see one glanceable number for temp/link loss | I keep my eyes on the road | Rider |
| J5 | When a light appears | read the code, its plain meaning, severity and likely causes, and know whether to stop, drive gently or book service | I can judge whether to stop, drive gently, or book service | Auto |
| J6 | When I park | get a receipt: distance, time, speeds, idle, fuel/economy, max coolant, voltage, new codes | I learn from the drive and notice slow drift | Auto |
| J7 | Over weeks | see battery voltage trend, warm-up time, coolant peaks and DTC history | I catch a dying battery or a developing cooling fault before failure | Auto |
| J8 | Over weeks (bike) | see lean/odometer/temperature patterns and ride time | I understand wear and riding exposure without a cloud account | Rider |
| J9 | Before buying hardware | try the whole product in demo mode | I can judge value without a car, adapter or soldering iron | Both |
| J10 | Every time | be certain nothing is being written to my vehicle | I can trust the install | Both |

---

## 5. Product model — one engine, two lines

Detailed architecture: [ARCHITECTURE §2](../architecture/ARCHITECTURE.md#2-platform-and-product-lines). Decision: [ADR-0003](../adr/0003-shared-core-surface-ui.md).

| Concern | Shared (VKitchen Core) | Auto (driver flavor) | Rider (rider flavor) |
|---|---|---|---|
| Contracts & state | `VehicleSnapshot`, `ConnectionStatus`, `VehicleConnection`, `VehicleUiState` | selects features | selects features |
| Telemetry sources | ELM327, ESP32 VK1, simulated | ELM327 primary, ESP32 bridge optional | ESP32 sensor kit primary, ELM327 optional |
| Metrics / capabilities | `Metric`, `MetricCapabilities` | RPM, coolant, intake, throttle, fuel, load, MAF, trims, DTC | speed, RPM-if-available, engine temp, battery, lean, odometer |
| Thresholds | rule engine | coolant/voltage/DTC/trim rules | engine-temp/voltage/link rules; lean is post-ride only |
| Poll profile | scheduler | fast class, DTC sweep | low-rate class, capability-gated |
| Screens | navigation + shared components | pre-drive, vitals, receipt, timeline, DTC catalog, head unit | pre-ride, glance, receipt, calibration |
| Feature flags | flag plumbing | fuel economy, trims, DTC catalog, watch, head unit | lean, engine temp, sensor kit, no head unit |
| Surfaces | watch/phone primitives | phone + watch + head unit | phone + watch |
| Resource budget | engine overhead counted | richer UI | APK size, startup, battery and poll rate are gates |

**Non-negotiable:** telemetry parsing, health rules, trip accounting, storage schema and alert semantics exist once in `:core`. A line contributes configuration, strings, thresholds and UI composition only.

---

## 6. MVP scope

### 6.1 In scope (Must)

**Engine (`:core`, with `:data`/`:ui` implementations)**

- Vehicle profiles: `VehicleKind { TwoWheeler, FourWheeler }`, make/model/year/fuel/tank/units, product line; adapter choice is a separate `ConnectionTarget`/last-target setting.
- Capability discovery (`MetricCapabilities`) and hiding of unsupported metrics.
- `VehicleSnapshot` with nullable fields and timestamp-derived staleness (v0.1 has no per-metric quality field).
- ELM327 source: thin clean-room parser, BLE primary, Wi-Fi/TCP alternative, SPP phone fallback `[PROVISIONAL]` (see §8.6), automatic reconnect to the last target. No third-party OBD library is used.
- ESP32 VK1 source: comma/equals, versioned and checksummed lines over BLE UART; reconnect and validation.
- Simulated source: `Normal`, `Overheat`, `LowBattery`, `Dtc`, `Riding` scenarios with a deterministic clock and seeded trips.
- Pre-drive/pre-ride check, guardian rules, trip recorder, receipt, 30-trip history, curated DTC descriptions, fuel economy (and cost when a local fuel price is set) when supported.
- Local storage (`SettingsRepository`/`TripStore`; implementation in `:data`): DataStore Preferences for settings, JSONL trip receipts in v0.1; Room is phase 2. Power-loss-safe writes; no cloud.
- `VehicleConnection` facade and per-surface `VehicleUiState` (the brief's `ObdUiState`).

**VKitchen Auto — phone**

- Onboarding: profile, adapter scan/select, permissions, demo entry.
- Pre-drive check: battery, coolant, DTC/readiness, one verdict, one line of context.
- Live vitals: a small, configurable set — speed, RPM, coolant, voltage, load/throttle, fuel economy; cost uses a user-set local fuel price.
- Guardian: coolant high, voltage low, new DTC, RPM redline; history of alerts.
- DTC detail: code, plain meaning, severity and likely causes from a small curated catalog (urgency is conveyed by severity in v0.1); read-only, no clear. OBDex (CC0 data/MIT code) is the preferred compact subset later.
- Post-drive receipt and 30-trip timeline.
- Demo mode indistinguishable from live except by an explicit badge.

**VKitchen Auto — watch**

- Status page: link state, health verdict, last trip summary, one active alert.
- Haptic for actionable alerts. Standalone BLE client in v1.

**VKitchen Auto — head unit**

- Ambient dashboard: speed + one health line, night palette, connection/read-only badge.
- Banner alert; no text entry, no settings, no scrolling lists while moving.

**VKitchen Rider — phone and watch**

- Profile (TwoWheeler), sensor-kit pairing, pre-ride check, glance screen, receipt.
- Engine temperature, battery, speed, lean angle, odometer; RPM only if source supports it. Lean is shown as a glance/post-ride value, never a live alert.
- Calibration: IMU zero, wheel circumference, voltage divider.
- Lower poll rate, smaller UI, no head-unit build; Rider size is enforced through flavor composition and shrinking (see ARCHITECTURE).
- Demo mode with a simulated ride.

**Both lines**

- Read-only badge; offline operation; no account; no analytics upload.
- "Not supported" states for absent PIDs/sensors.

### 6.2 Out of scope for MVP

| Excluded | Why | Where it went |
|---|---|---|
| DTC clear / readiness reset | Write operation; trust and emissions risk | Phase 2 backlog, gated |
| Direct CAN tap | Different harness, firmware, safety case; transport undecided in recon | Phase 2, ADR-0002 |
| ESP32 firmware (bridge/sensor kit production) | App ships with simulator; firmware is a separate phase | Phase 2 backlog |
| Logs/export (CSV/GPX) | Useful, not needed to prove the three moments | Phase 2 |
| Windshield HUD | Hardware, sunlight/optics, regulation | Phase 2 |
| Voice | Needs reliable text/UX first; distraction risk | Phase 2 |
| Relay/AC/seat/lighting actuation | High consequence, warranty, safety review; explicitly out of v1 | Backlog, rejected for MVP |
| Blind-spot radar | Sensor calibration and false-alarm risk | Backlog, phase 3+ |
| Turn-by-turn arrows | No public navigation API; recon gap | Backlog, concept only |
| Cloud/accounts/multi-vehicle fleet | Violates local-first; no auth surface planned | Backlog, not planned |
| iOS / KMP client | v1 is Android-first | ADR-0001 revisit trigger |

---

## 7. Metrics and thresholds

All thresholds below are **product defaults** and are `[PROVISIONAL]` unless a source line is cited. They must be validated in bench/field tests; they are not engineering facts.

### 7.1 Available metrics

| Metric | Auto | Rider | Notes |
|---|---|---|---|
| Speed | yes | yes (sensor) | Rider wheel-speed calibration required |
| RPM | yes | if supported | Bike RPM source undecided (ignition pickup vs none) |
| Coolant | yes | no | Rider uses engine temp instead |
| Engine temp | — | yes | Surface/head sensor, provisional placement |
| Intake | yes | no | |
| Throttle | yes | no | |
| Battery voltage | yes | yes | Divider on bike; OBD control-module voltage on car |
| Fuel rate / level | if PID 5E / 2F | no | "Not supported" is normal |
| Load / MAF / trims | if supported | no | Auto depth only |
| Lean angle | no | yes | IMU; calibrated, not safety-rated |
| Odometer | from speed integration | wheel pulses + GPS optional | |

### 7.2 Thresholds

| Rule | Auto | Rider | Behaviour |
|---|---|---|---|
| Coolant watch | > 98 °C (source: `kitchen/raw/esp32-1.md:4`) | — | Watch alert after N samples; clear with hysteresis |
| Coolant critical | > 105 °C `[PROVISIONAL]` | — | Critical; continuous tone/banner |
| Engine temp | — | > 110 °C watch / > 120 °C critical `[PROVISIONAL]` | Rider haptic + watch banner |
| Battery resting low | < 11.9 V `[PROVISIONAL]` | < 11.8 V `[PROVISIONAL]` | Watch after ignition-off settling |
| Charging low | < 13.0 V running `[PROVISIONAL]` | < 13.0 V running `[PROVISIONAL]` | Watch; likely alternator/regulator |
| Cranking dip | < 9.6 V `[PROVISIONAL]` | < 9.0 V `[PROVISIONAL]` | Recorded in pre-drive, not alerted while cranking |
| New DTC | any new stored/pending | — | Watch; MIL present → Service |
| Lean angle | — | > 35° sustained `[PROVISIONAL]` | Informational; never an alert while riding |
| Link loss | > 5 s | > 5 s | Degraded state, silent unless guardian active |
| RPM redline | profile-defined `[PROVISIONAL]` | if RPM available | Watch, once per crossing, cooldown |

`N` (sample confirmation) default: 3 consecutive samples for watch, 2 for critical, unless the metric is slow-cadence (coolant), where the rule evaluates on each fresh sample after a 2 s minimum.

---

## 8. Functional requirements and acceptance criteria

Acceptance criteria are written to be verifiable in a bench/demo build. "Demo" means the simulated source; no criterion may require a car unless marked **bench**.

### 8.1 Core engine (applies to every surface)

| ID | Requirement | Acceptance criteria |
|---|---|---|
| CORE-01 | One shared engine | Auto and Rider builds depend on the same `:core`; no duplicated parser/health/trip classes. Verified by module graph and code review. |
| CORE-02 | Capability honesty | Given a source that reports no fuel-rate support, when any UI asks for economy, then the UI shows "Not supported" and no numeric placeholder. |
| CORE-03 | Quality and staleness | Given no sample for a metric for > 3 s, when the UI renders it, then it is marked stale (dimmed) using `VehicleSnapshot.timestamp`, not frozen as live. Since v0.1 has no per-metric quality flag, the UI owns the age budget. |
| CORE-04 | Read-only | No code path sends a write/clear/actuation command in v1. Verified by transport call audit and a test asserting the command allow-list. |
| CORE-05 | Local-only | With networking disabled, all flows except adapter TCP still work; no telemetry/analytics upload exists. `INTERNET` is declared for local TCP adapters; at target 36 TCP works, and target-37 local-network permission is a future migration (RISK R-10). |
| CORE-06 | Demo parity | Every MVP screen renders from demo data with no adapter, bike or sensor present. |
| CORE-07 | Profile persistence | Given a saved profile, when the app restarts, then the same profile and last adapter are selected. |
| CORE-08 | Auto-connect | Given a previously connected adapter in range, when the app starts, then it attempts the last adapter once and falls back to idle without a modal error. |
| CORE-09 | Storage safety | Given a power loss during trip finalisation, when the app restarts, then the trip is either complete or absent — never corrupt. |

### 8.2 VKitchen Auto — phone

| ID | Requirement | Acceptance criteria |
|---|---|---|
| PH-01 | Onboarding | Given a fresh install, when the user completes onboarding, then a `FourWheeler` profile exists, units are chosen, and demo can be started in ≤ 3 taps. |
| PH-02 | Pre-drive verdict | Given a connected source and fresh battery/coolant/DTC data, when pre-drive completes, then exactly one verdict (`All clear` / `Watch` / `Service`) is shown within 10 s of connection, with reasons. |
| PH-03 | Pre-drive degradation | Given no coolant PID support, when pre-drive runs, then coolant is omitted and the verdict still resolves from available checks. |
| PH-04 | Live vitals | Given a live link, when the vitals screen is open, then values update without jank, stale values dim, and no unsupported metric is shown. |
| PH-05 | Guardian hysteresis | Given coolant crosses 98 °C then falls to 96 °C, when rules evaluate, then one watch alert fires and does not re-fire until it falls below the clear threshold and crosses again. |
| PH-06 | Guardian silence | Given a normal drive, when no rule trips, then zero notifications are posted. |
| PH-07 | DTC catalog | Given a stored DTC present in the curated catalog, when the user opens the code, then plain meaning, severity and likely causes are shown (v0.1 maps urgency to severity). Unknown codes show the raw code plus "no catalog entry". |
| PH-08 | No clear | Given any DTC screen, when the user looks for a clear action, then none exists; the read-only badge is visible. |
| PH-09 | Receipt | Given a completed trip, when the user opens the receipt, then distance, duration, moving/idle time, avg/max speed, max coolant, start/end voltage and new DTCs are shown; fuel/economy only when supported. |
| PH-10 | Timeline | Given ≥ 1 stored trip for a line, when the timeline opens, then up to 30 trips are plotted/summarised locally, with empty-state copy when none exist. |
| PH-11 | Fuel honesty | Given fuel rate is unsupported but MAF is supported, when economy is computed, then the source is labelled; given neither, "Not supported". Cost appears only when the user has set a local fuel price. |
| PH-12 | Demo badge | Given demo mode, when any screen is shown, then a persistent demo badge is visible. |
| PH-13 | Reconnect | Given the adapter drops mid-drive, when it returns, then the app reconnects and resumes without losing the trip in progress. |

### 8.3 VKitchen Auto — watch

| ID | Requirement | Acceptance criteria |
|---|---|---|
| W-01 | Status at a glance | Given a paired/connected adapter, when the watch app opens, then link state, health verdict and last trip summary are visible without scrolling. |
| W-02 | Standalone | Given the phone is absent, when the watch starts, then it can connect to the last adapter directly (or enter demo) and show the status page within 10 s. |
| W-03 | Alert haptic | Given an actionable alert, when it fires, then the watch produces one haptic pattern and one card; repeated identical alerts respect the cooldown. |
| W-04 | No interaction while moving | Given the watch is in ride/drive mode, then no control requires more than a single tap, and no text entry exists. |
| W-05 | Battery restraint | Given a 1-hour connected session with screen off, then the watch's battery use is within the phase gate in PLAN.md (target ≤ 8% `[PROVISIONAL]`). |
| W-06 | Degraded link | Given BLE is off, when the watch opens, then it explains the state and offers demo; no crash loop. |
| W-07 | Rotary-first pages | Given a Galaxy Watch 4 Classic, when the bezel rotates, then pages move Status → Live → Trip → (Codes when present) in order, with a haptic detent at each boundary and a visible page indicator. |
| W-08 | Touch parity and no bezel | Given a device without a rotating bezel (or a user who never rotates), when the user swipes/taps, then every destination and action is reachable; a critical alert is visible on every page and is never bezel-only. |
| W-09 | Ambient discipline | Given ambient mode, then the display dims and polling/animation pause; on resume the same page and fresh values return. |

### 8.4 VKitchen Auto — head unit

| ID | Requirement | Acceptance criteria |
|---|---|---|
| HU-01 | Ambient dashboard | Given a live link, when the head unit app is foreground, then speed and one health line are readable at a glance; no more than 3 primary fields. |
| HU-02 | Night palette | Given night mode (manual or ambient), then luminance and contrast meet the palette spec and no white flash occurs on alert. |
| HU-03 | No text entry | Given the vehicle is moving (speed > 5 km/h) or the app is in drive mode, then settings and any keyboard are inaccessible. |
| HU-04 | Banner alert | Given a critical alert, when it fires, then a non-modal banner appears and does not steal focus or cover speed. |
| HU-05 | Head-unit independence | Given no phone and no watch, when the head unit has the adapter, then it connects and displays. |
| HU-06 | Old-unit compatibility | Given minSdk 26 and no Google Play services, when installed on the Honor Pad 5 (API 26) or the aftermarket head unit, then the app starts and renders (bench matrix in TEST_PLAN). |
| HU-07 | No rider build | The `:app-headunit` module has no `rider` flavor and cannot be built for Rider. |

### 8.5 VKitchen Rider — phone and watch

| ID | Requirement | Acceptance criteria |
|---|---|---|
| R-01 | No OBD assumption | Given a `TwoWheeler` profile, when onboarding runs, then sensor-kit pairing is the primary path; ELM327 is an optional advanced path. |
| R-02 | Pre-ride | Given a connected kit and calibrated sensors, when pre-ride completes, then link, battery, engine temp and calibration state are shown with one verdict. |
| R-03 | Glance | Given a ride, then speed (if available), engine temp and battery are glanceable; lean is secondary; no fuel/trim/coolant appears. |
| R-04 | Lean calibration | Given the bike is stationary and upright, when calibration runs, then zero offset is stored and a ±2° drift check passes on the next start. |
| R-05 | Low-rate policy | Given Rider defaults, then snapshot/UI cadence is ≤ 2 Hz and the BLE notify rate is the lower of source rate and 2 Hz. |
| R-06 | Resource gate | Given a minified (R8 + resource shrinking) rider build, then size and cold start meet the gates in PLAN.md (targets ≤ 8 MB and ≤ 1.5 s `[PROVISIONAL]`); debug is tracked as a regression baseline. |
| R-07 | No head unit | Rider has no head-unit artifact; the phone/watch flows do not depend on one. |
| R-08 | Receipt | Given a completed ride, then duration, distance, max/avg speed, max engine temp, battery start/end and lean summary are shown. |
| R-09 | Sensor loss | Given the kit stops notifying, then the ride screen marks data stale within 3 s and the receipt shows missing values as unsupported/null rather than a fabricated quality flag. |

### 8.6 Transport requirements (both lines)

| ID | Requirement | Acceptance criteria |
|---|---|---|
| T-01 | BLE ELM327 | Given a BLE ELM327 adapter, when selected, then init completes and PIDs decode (bench). |
| T-02 | TCP ELM327 | Given a Wi-Fi adapter at host:port, when configured, then init completes and PIDs decode (bench/demo simulator). |
| T-03 | SPP fallback | Given a Classic SPP adapter on a phone that supports it, when selected, then the same session logic runs over SPP; failure is reported as a typed error, not a crash. `[PROVISIONAL]` |
| T-04 | ESP32 bridge | Given a VK1 bridge, when connected, then `HELLO`/version negotiation succeeds and snapshots appear at the configured rate. |
| T-05 | Mock always available | Demo source is selectable regardless of hardware/permissions. |
| T-06 | Error taxonomy | Every failure maps to a named `ConnectionStatus`/`ObdError` reason; no raw exception text in UI. |

---

## 9. Non-functional requirements

| Area | Requirement |
|---|---|
| Safety | Read-only; no actuation; no safety-critical claims; driver/rider responsible. |
| Privacy | No account, no upload, no advertising ID; storage local; export opt-in (phase 2). |
| Offline | Full functionality except TCP adapters, which need a local Wi-Fi link. |
| Performance | Phone UI 60 fps target on mid-range; pre-drive verdict ≤ 10 s; alert-to-surface ≤ 2 s `[PROVISIONAL]`. |
| Battery | Rider and watch polling budgets are quality gates; no wake locks beyond an active session. |
| Accessibility | Large-type support, colour-independent alert severity (icon + text), haptic equivalents on watch. |
| Localisation | English (India) first; strings externalised; units metric/imperial per profile. |
| Compatibility | minSdk 26 for phone/head unit/data/ui (Honor Pad 5, Android 8.0), minSdk 30 for wear; compile/target 36; no Play-services dependency; head unit tested without Google services. |
| Robustness | Adapter disconnect, BLE off, permission denied, storage full, and malformed frames are handled states. |

### 9.1 Target devices

| Target | Android / API | Role | Notes |
|---|---|---|---|
| Honor Pad 5 (3/4 GB RAM, 1920×1200) | Android 8.0 / API 26 | Oldest supported target; large-screen phone/tablet and head-unit-like test surface | Legacy BLE permission model: `ACCESS_FINE_LOCATION` is required for scanning on API 26; verify background limits. |
| Companion phone | Android 16 / API 36 | Newest target; primary Auto and Rider phone | New BLE permissions (`BLUETOOTH_SCAN`, `BLUETOOTH_CONNECT`); TCP works with `INTERNET` at target 36. `ACCESS_LOCAL_NETWORK` is a target-37 migration item. |
| Samsung Galaxy Watch 4 | Wear OS (API 30+) | Watch target for both lines | Wear Compose 1.6.2, wear minSdk 30; battery gate W-05. |
| Aftermarket Android head unit | Assumed API 26+ | Auto-only ambient surface | Version unknown, no Play-services guarantee; must not depend on GMS. |

The Rider line is **not** an Android Go or low-RAM variant. "Go-like" describes product strategy only: one shared engine with a deliberately smaller, focused surface. No `<uses-feature android.hardware.ram.low>` flag, no low-RAM feature gates and no separate hardware assumptions are planned.

---

## 10. Success metrics

No cloud analytics are planned. Metrics are collected from a local **diagnostics screen** and a manual field diary, and are reported per release without user data leaving the device.

| ID | Metric | Target | How measured |
|---|---|---|---|
| M1 | Pre-drive time to verdict | ≤ 10 s p50 after adapter connect | Local timing counter |
| M2 | False critical alerts | 0 per 2-week field diary; ≤ 1 watch false positive per 10 drives | Field diary + alert log |
| M3 | Guardian silence | 0 notifications on a normal commute | Alert log |
| M4 | Receipt completeness | ≥ 95% of trips have distance/time/voltage/max coolant populated | Trip store audit (local) |
| M5 | Reconnect success | ≥ 90% of drops recover within 10 s (bench) | Bench log |
| M6 | Watch battery cost | ≤ 8% per connected hour, screen off `[PROVISIONAL]` | Wear battery stats |
| M7 | Rider APK size | ≤ 8 MB minified release `[PROVISIONAL]`; debug tracked as regression | CI artifact size |
| M8 | Rider cold start | ≤ 1.5 s on target mid-range phone `[PROVISIONAL]` | Macrobenchmark (phase 2) |
| M9 | Demo-to-value | A new user can reach a pre-drive verdict and a receipt in demo in ≤ 2 minutes | Usability script |
| M10 | Read-only confidence | 100% of testers can find the read-only statement unprompted | Usability script |

These are product targets, not commitments. They are `[PROVISIONAL]` until phase 2 baselines exist.

---

## 11. Open product questions

| ID | Question | Why it matters | Current evidence | Decision owner / trigger |
|---|---|---|---|---|
| Q1 | Which OBD protocol/PID set does the Amaze actually expose? | Determines capability map and whether direct CAN is viable | Recon: only "CAN transceiver" is stated (`kitchen/raw/esp32-1.md:2`; idea §10.1/U5) | Bench scan before phase 2 sign-off |
| Q2 | Which Classic SPP adapters must be supported in the fallback? | SPP is in MVP as a provisional fallback; device variance and bonding are the open part | No SPP code in recon (`reuse.md` §7) | Bench with real SPP adapters; keep a typed-error path |
| Q3 | Should the watch stay standalone or relay through the phone? | Battery, pairing, duplicated connection | Recon U3; standalone chosen for v1 | Revisit after watch battery data |
| Q4 | Which bike RPM source is acceptable? | RPM may be unavailable without an ignition pickup | No source in recon; Jupiter has no ECU | Sensor-kit bench prototype |
| Q5 | DTC catalog source and license? | Plain-English codes are a core value; redistribution matters | Recon U10; no DB exists | Curate open table before beta |
| Q6 | What local fuel-price UX keeps cost simple and honest? | PID 5E/MAF support varies; cost needs a stored price and must not be fabricated | `kitchen/raw/esp32-1.md:6-9` | Alpha feedback; default to hiding cost if unset |
| Q7 | Which head units are in scope (API, RAM, no GMS)? | Constrains Compose usage and launcher behaviour | Recon toolchain has no head-unit device | Bench matrix in TEST_PLAN |
| Q8 | Is the health timeline 30 trips, 30 days, or both? | Storage and chart semantics | Product choice, not recon | Alpha feedback |
| Q9 | Do we need a passenger/second-driver mode? | Shared car, different trust | Persona 3.3 is a guess | Alpha interviews |
| Q10 | What is the legal position on HUD/camera alerts? | Could block phase-2 features | Recon §8.6 `[ASSUMPTION]` | Legal review before HUD work |
| Q11 | Is there demand for iOS that would trigger KMP? | Architecture decision | No evidence yet | ADR-0001 trigger |
| Q12 | Should trips be exportable before phase 2? | Data portability/trust | Local-first principle | Beta feedback |
| Q13 | What changes at target 37 for local-network access? | At target 36, TCP works with `INTERNET`; `ACCESS_LOCAL_NETWORK` matters when targeting 37 | Product decision + platform docs | Revisit before raising targetSdk to 37 |
| Q14 | What is the minimum reliable BLE permission flow across API 26 and API 31+? | Scanning behaviour differs (location vs nearby-devices) | `docs/recon/toolchain.md` has no device tests | Bench matrix on Honor Pad 5 and API 36 phone |

---

## 12. Release criteria (MVP)

The MVP is releasable to alpha when:

1. All Must acceptance criteria in §8 pass in demo, and the bench-marked ones pass with a real adapter/sensor kit.
2. CI is green on the existing workflow for all five variants; lint has no errors.
3. No critical/high risk in RISKS.md lacks an owner and mitigation.
4. Read-only and safety disclaimers are present on every connection surface and in the README.
5. The Rider resource gates (M7, M8) have measured baselines.
6. A 2-week field diary shows no false critical alert and no safety incident.

Definition of Done and gates: [PLAN.md](../sdlc/PLAN.md). Verification detail: [TEST_PLAN.md](../sdlc/TEST_PLAN.md).

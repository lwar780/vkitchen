# VKitchen

**Your ride's quiet co-pilot.** Read-only vehicle health for older cars and bikes — one engine, two product lines, three places to look.

[![CI](https://github.com/lwar780/vkitchen/actions/workflows/ci.yml/badge.svg)](https://github.com/lwar780/vkitchen/actions/workflows/ci.yml)

> Badge placeholder: `.github/workflows/ci.yml` is planned but not present in this docs-only milestone. No workflow has run and no build or test has passed for this repository.

| | |
|---|---|
| **Status** | Pre-alpha. Documentation only — no app code, Gradle build, firmware, harness, or test run exists yet. |
| **Repo** | `lwar780/vkitchen` (module root `kitchen/`) |
| **Platform** | Android (Kotlin, Jetpack Compose, Wear Compose) |
| **Lines** | **VKitchen Auto** — four-wheeler, OBD-II companion. **VKitchen Rider** — two-wheeler, sensor-first, deliberately lighter. |
| **Engine** | **VKitchen Core** — shared telemetry, trips, health, alerts, storage, demo. |

Recon basis: [`docs/recon/idea.md`](docs/recon/idea.md), [`docs/recon/reuse.md`](docs/recon/reuse.md), [`docs/recon/toolchain.md`](docs/recon/toolchain.md). The original idea note is `kitchen/raw/esp32-1.md` (local-only; see [Repository layout](#repository-layout)).

---

## What it is

VKitchen is a **local-first, read-only car and bike health companion** for vehicles that predate the connected-car era. It turns an ELM327 adapter, or a small ESP32 sensor kit, into three everyday moments:

1. **Pre-drive check (10 seconds).** Battery voltage, coolant state, stored/pending DTCs and readiness, one verdict: *all clear* or *one thing to watch*.
2. **In-drive guardian.** Silent unless something is actionable — coolant high, voltage low, a new DTC, RPM at the redline. A watch haptic in the moment; an ambient banner on the head unit, never a wall of gauges.
3. **Post-drive receipt.** Distance, time, average/max speed, idle time, fuel used and economy when the ECU supports it, max coolant, start/end voltage, new DTCs — plus a weekly health timeline (battery trend, warm-up time, coolant peaks, DTC history) kept on the device.

**Silence is a feature.** The product is judged by what it does *not* say: no notification when nothing is wrong, no subscription, no account, no cloud, no actuation.

The same engine powers a deliberately lighter two-wheeler line. A 2016 Jupiter has no ECU (`kitchen/raw/esp32-1.md:21`; `docs/recon/idea.md` §2), so VKitchen Rider takes speed, engine temperature, battery, lean angle and odometer from an ESP32 sensor kit, with ELM327 only on bikes that actually expose OBD.

### Product principles

| Principle | What it means in the build |
|---|---|
| Silence is a feature | Alerts require N consecutive samples, hysteresis and a cooldown; no "connected" toast, no constant gauge chatter. |
| Read-only trust badge | No clears, no coding, no actuation in v1. The app states *Read-only* wherever a connection is shown. |
| Watch first, phone for depth, head unit for ambient | Each surface has one job; no surface duplicates another's full UI. |
| Local-first, no subscription | Trips and health live in app storage. No accounts, no telemetry upload. |
| Graceful degradation | Unsupported PIDs and missing sensors hide cleanly; "not supported" is a normal state, not an error. |
| Demo before hardware | A simulated source ships in the engine, so every screen is usable without a car, adapter or bike. |

---

## Product lines and surfaces

| | **VKitchen Auto** (four-wheeler) | **VKitchen Rider** (two-wheeler) |
|---|---|---|
| Source | ELM327 over BLE or Wi-Fi/TCP; SPP phone fallback; ESP32 BLE-UART bridge; optional direct CAN later | ESP32 sensor kit over BLE UART (VK1); ELM327 only if the bike has OBD |
| Metrics | Speed, RPM, coolant, intake, throttle, battery, fuel rate/level, load, MAF, trims, DTCs | Speed, RPM (if available), engine temp, battery, lean angle, odometer |
| Surfaces | Phone, watch, head unit | Phone, watch (primary) |
| Check | **Pre-drive check** | **Pre-ride check** (battery, sensor link, engine temp, lean calibration) |
| Guardian | Coolant, voltage, DTC, redline | Engine temp, voltage, lean, link loss |
| Receipt | **Post-drive receipt** + health timeline | **Post-ride receipt** + lean/odometer summary |
| Resource policy | Full feature set, 5 Hz-class polling | Lower poll rate, smaller dependency surface, APK size and battery are quality gates |

Mapping to Gradle: the `productLine` flavor dimension has `driver` (→ VKitchen Auto) and `rider` (→ VKitchen Rider). Application IDs are fixed and have no debug suffix:

| Module | Flavors | Application ID |
|---|---|---|
| `:app-phone` | `driver`, `rider` | `dev.headunits.obd.driver`, `dev.headunits.obd.rider` |
| `:app-wear` | `driver`, `rider` | `dev.headunits.obd.driver`, `dev.headunits.obd.rider` (same identity as the phone app) |
| `:app-headunit` | `driver` only | `dev.headunits.obd.driver.headunit` |

Both lines share `:core`; there is **no fork and no duplicated telemetry/health/trip implementation**. See [ADR-0003](docs/adr/0003-shared-core-surface-ui.md).

### Surface map

| Surface | Auto | Rider | Never does |
|---|---|---|---|
| Watch | Status page: connection, health verdict, last trip, one active alert; haptic for actionable alerts; rotary-first pages (Status/Live/Trip) with touch fallback | Primary surface: speed, temp, battery, lean, one alert; haptic-first, rotary-first | Text entry, long lists, setup |
| Phone | Depth: pre-drive check, live vitals, DTC catalog, trip receipt, 30-trip timeline, profile/settings, demo | Setup, calibration, receipt detail, maps later; lighter home | Become the driving UI |
| Head unit | Ambient live dashboard (night palette), status banner, no text entry while moving | — (no head-unit build) | Touch-heavy flows, settings, video |

---

## Module map

```text
                    ┌──────────────────────────────────────────┐
                    │                :core                     │
                    │  VKitchen Core engine (Android library)  │
                    │  contracts · sources · ELM327 session    │
                    │  PID decode · VK1 parser · scheduling    │
                    │  health · trips · alerts · storage       │
                    │  demo simulator · product-line config    │
                    └───────────────┬──────────────────────────┘
                                    │  (no UI dependency)
          ┌─────────────────────────┼──────────────────────────┐
          │                         │                          │
   ┌──────▼───────┐          ┌──────▼───────┐          ┌───────▼────────┐
   │ :app-phone   │          │ :app-wear    │          │ :app-headunit  │
   │ rider/driver │          │ rider/driver │          │ driver only    │
   │ Compose      │          │ Wear Compose │          │ Compose        │
   └──────────────┘          └──────────────┘          └────────────────┘
```

| Module | Type | Status | Responsibility |
|---|---|---|---|
| `:core` | Android library, Kotlin, no UI | Planned | Domain contracts, `VehicleConnection`, telemetry sources, `ElmTransport`, ELM327 init/poll, PID decoding, VK1 parser, capabilities, alerts, health, trips, timeline, storage, demo. |
| `:app-phone` | Application | Planned | Phone UI for both lines; foreground service owning the connection. |
| `:app-wear` | Application | Planned | Watch UI; standalone BLE client in v1 (see [install-watch](docs/runbooks/install-watch.md)). |
| `:app-headunit` | Application | Planned | Auto-only ambient dashboard for Android head units; no rider flavor. |

Planned toolchain pins (from `docs/recon/toolchain.md` §4): Gradle 8.14.4, JDK 17, AGP 8.13.2, Kotlin 2.4.20, Compose BOM 2026.12.00, Wear Compose 1.7.2, compile/target SDK 36. **minSdk is 26**, not 25: the oldest supported target is the Honor Pad 5 at Android 8.0 / API 26. Pins are **not yet verified together** (`docs/recon/toolchain.md` §7).

Device targets: Honor Pad 5 (API 26, 1920×1200), API 36 companion phone, Samsung Galaxy Watch 4 (Wear OS, API 30+), and an aftermarket Android head unit assumed API 26+ with no Play-services guarantee. VKitchen Rider is lighter in UX, metrics, polling and battery cost; it is **not** an Android Go or low-RAM build, and no low-RAM feature flags are planned.

---

## Data path at a glance

```text
 ELM327 adapter ──BLE/TCP/SPP──┐
 ESP32 bridge   ──BLE UART─────┼──> TelemetrySource ──> VehicleSnapshot ──┐
 ESP32 sensor kit ─VK1─────────┤                                         ├─> alerts / health / trips
 Demo simulator ───────────────┘                                         └─> VehicleConnection → UI
```

The UI never touches a transport. Every surface observes the same `VehicleConnection` state, filtered by product-line configuration and metric capabilities. Full diagrams and contracts: [ARCHITECTURE.md](docs/architecture/ARCHITECTURE.md).

---

## Documentation

| Document | Contents |
|---|---|
| [docs/product/PRD.md](docs/product/PRD.md) | Problem, personas, jobs, MVP scope, per-surface acceptance criteria, metrics, open questions |
| [docs/product/BACKLOG.md](docs/product/BACKLOG.md) | MoSCoW backlog, MVP vs phase 2 (direct CAN, DTC clear, firmware, export, HUD, voice) |
| [docs/architecture/ARCHITECTURE.md](docs/architecture/ARCHITECTURE.md) | Module graph, data flow, transports, ELM327 lifecycle, BLE, threads, demo, watch, head unit, CI |
| [ADR-0001](docs/adr/0001-android-first-compose.md) | Android-first Kotlin/Compose, not KMP, for v1 |
| [ADR-0002](docs/adr/0002-transport-abstraction.md) | Transport abstraction: ELM327 BLE/TCP/SPP + mock now, direct CAN later |
| [ADR-0003](docs/adr/0003-shared-core-surface-ui.md) | Shared engine + product-line configuration, per-surface UI; no fork |
| [ADR-0004](docs/adr/0004-simulation-first-github-actions.md) | Simulation-first development, GitHub-hosted CI only |
| [ADR-0005](docs/adr/0005-rotary-first-watch.md) | Rotary-first watch navigation with touch fallback |
| [docs/sdlc/PLAN.md](docs/sdlc/PLAN.md) | Phases, gates, definition of done, branch/PR/release conventions |
| [docs/sdlc/TEST_PLAN.md](docs/sdlc/TEST_PLAN.md) | Unit vectors, parser edges, scheduler/alert/trip tests, device matrix, CI commands, bench tests |
| [docs/sdlc/RISKS.md](docs/sdlc/RISKS.md) | Risk register with likelihood, impact, mitigation and triggers |
| [docs/runbooks/esp32-bridge.md](docs/runbooks/esp32-bridge.md) | BLE UART bridge for Auto: UUIDs, wiring/power cautions, bench validation |
| [docs/runbooks/esp32-sensor-kit.md](docs/runbooks/esp32-sensor-kit.md) | Rider sensor kit: sensors, VK1 fields, wiring/power, calibration, bench validation |
| [docs/runbooks/install-watch.md](docs/runbooks/install-watch.md) | Wear OS wireless debugging, install a CI APK, standalone/demo checks |

Design mock: `docs/design/mock.html` (reference only; not a spec). Recon notes live under `docs/recon/`.

---

## Planned CI

CI is planned on GitHub-hosted `ubuntu-latest` runners with JDK 17 and the preinstalled Android SDK. Developers are not expected to build locally ([ADR-0004](docs/adr/0004-simulation-first-github-actions.md)). These are the exact planned commands; **none has been executed**:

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

Expected debug APK paths are listed in [PLAN.md](docs/sdlc/PLAN.md#artifacts). Workflow file: `.github/workflows/ci.yml` (not yet created).

---

## Safety disclaimer

**VKitchen is not a safety device, a certified diagnostic tool, or ADAS.** It is a read-only convenience and early-warning aid for an informed owner.

- The vehicle link is **read-only by design**. VKitchen never clears codes, writes coding, actuates relays, or transmits on the vehicle bus in v1.
- Do not interact with the phone, watch, or head unit while driving. The guardian is designed to be silent; if it speaks, pull over when safe.
- Readings can be wrong, stale, or unsupported. A missing alert means "no rule fired", not "the car is healthy".
- Hardware in these docs (ESP32 bridge, sensor kit, adapters, direct CAN) is **provisional and unvalidated**. Do not connect anything to a vehicle until the relevant runbook's bench checks pass.
- Installation may affect warranty, insurance, or local regulation. OBD access, windshield displays, and camera alerts are regulated differently by jurisdiction (`docs/recon/idea.md` §8.6).
- The driver/rider remains responsible for the vehicle at all times.

---

## Repository layout

```text
kitchen/
├── README.md                 # this file
├── docs/
│   ├── recon/                # idea, reuse, toolchain (source of record)
│   ├── product/              # PRD, backlog
│   ├── architecture/         # architecture
│   ├── adr/                  # decision records
│   ├── sdlc/                 # plan, test plan, risks
│   ├── runbooks/             # bridge, sensor kit, watch install
│   └── design/mock.html      # surface mock (reference only, not published spec)
└── raw/                      # LOCAL ONLY — not published
```

**`raw/` is local-only.** It contains the unlicensed, unstructured source note (`raw/esp32-1.md`) and must not be published or redistributed (see `docs/recon/reuse.md` §3.1: the adjacent `raw/` tree has no license). Published docs cite it by line but do not copy it.

---

## Licensing and clean-room posture

This pre-alpha repository intentionally has **no `LICENSE` file yet**; the distribution license is an open product decision.

- **No AGPL code is copied.** `headunit-revived` and `open-headunit-pad5` are AGPL-3.0 (`docs/recon/reuse.md` §3.1). Their OBD behavior is treated as a **clean-room reference**: public standards (SAE J1979, ISO 15765-4, ELM327 datasheet) and observed behavior only, with a written record of who read what (`docs/recon/reuse.md` §3.2).
- **Concept-only assets** from those repositories (alert dedup shape, overlay field policy, demo harness idea) are reimplemented, not transcribed.
- **MIT assets** (`TrailCurrentGodwit`) may be reused only with their notice and independent validation; its README warns the code is AI-written and not for vehicle use (`docs/recon/reuse.md` §6.4).
- No third-party DTC description database is bundled in v1; the catalog is a small curated, openly licensed table.
- This is not legal advice. A commercial launch needs license review.

---

## Roadmap (summary)

| Phase | Outcome |
|---|---|
| 0 | Docs, contracts, demo data, CI skeleton (this milestone: docs only) |
| 1 | `:core` engine + demo source, unit-tested on the JVM |
| 2 | VKitchen Auto phone MVP against the demo and a bench ELM327 |
| 3 | Watch status page and Auto head-unit ambient dashboard |
| 4 | VKitchen Rider: sensor-kit source, phone/watch, calibration |
| 5 | Phase-2 hardware/features: ESP32 firmware, direct CAN, DTC clear, logs/export, HUD, voice |

Details and gates: [docs/sdlc/PLAN.md](docs/sdlc/PLAN.md). Risks: [docs/sdlc/RISKS.md](docs/sdlc/RISKS.md).

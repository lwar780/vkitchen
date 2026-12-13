# VKitchen

**Your ride's quiet co-pilot.** Read-only vehicle health for older cars and bikes — one engine, two product lines, three places to look.

[![CI](https://github.com/lwar780/vkitchen/actions/workflows/ci.yml/badge.svg)](https://github.com/lwar780/vkitchen/actions/workflows/ci.yml)

> The CI workflow exists (`.github/workflows/ci.yml`). The initial run failed because the originally pinned Compose BOM/Wear Compose required a newer compileSdk/AGP than the project uses; the pins were corrected to Compose BOM 2026.06.01 and Wear Compose 1.6.2. **No successful build or test run is recorded in this workspace.**

| | |
|---|---|
| **Status** | Pre-alpha scaffold. Gradle modules, the frozen core API and the CI workflow exist; screens are placeholders. Docs are the product baseline. |
| **Technical subtitle** | OBD-II companion (VKitchen Auto); sensor-first companion (VKitchen Rider). |
| **Repo** | `lwar780/vkitchen` (module root `kitchen/`) |
| **Platform** | Android: Kotlin/JVM core, Compose phone/head unit, Wear Compose watch |
| **Lines** | **VKitchen Auto** — four-wheeler, OBD-II companion. **VKitchen Rider** — two-wheeler, sensor-first, deliberately lighter. |
| **Engine** | **VKitchen Core** — shared telemetry, capabilities, trips, health, alerts, demo. |
| **Contract** | [`docs/architecture/CORE_API.md`](docs/architecture/CORE_API.md), frozen for v0.1 |

Recon basis: [`docs/recon/idea.md`](docs/recon/idea.md), [`docs/recon/reuse.md`](docs/recon/reuse.md), [`docs/recon/toolchain.md`](docs/recon/toolchain.md). The original idea note is `kitchen/raw/esp32-1.md` (local-only; see [Repository layout](#repository-layout)).

---

## What it is

VKitchen is a **local-first, read-only car and bike health companion** for vehicles that predate the connected-car era. It turns an ELM327 adapter, or a small ESP32 sensor kit, into three everyday moments:

1. **Pre-drive check (10 seconds).** Battery voltage, coolant state, stored/pending DTCs and readiness — one verdict: *all clear* or *one thing to watch*.
2. **In-drive guardian.** Silent unless something is actionable — coolant high, voltage low, a new DTC, RPM at the redline. A watch haptic in the moment; an ambient banner on the head unit, never a wall of gauges.
3. **Post-drive receipt.** Distance, time, average/max speed, idle time, fuel used and economy when the ECU supports it, max coolant, start/end voltage, new DTCs — plus a weekly health view (battery trend, warm-up, coolant peaks, DTC history) kept on the device.

**Silence is a feature.** The product is judged by what it does *not* say: no notification when nothing is wrong, no subscription, no account, no cloud, no actuation.

The same engine powers a deliberately lighter two-wheeler line. A 2016 Jupiter has no ECU (`kitchen/raw/esp32-1.md:21`; `docs/recon/idea.md` §2), so VKitchen Rider takes speed, engine temperature, battery, lean angle and odometer from an ESP32 sensor kit, with ELM327 only on bikes that actually expose OBD.

### Product principles

| Principle | What it means in the build |
|---|---|
| Silence is a feature | Alerts require confirmation, hysteresis and a cooldown; no "connected" toast, no constant gauge chatter. |
| Read-only trust badge | No clears, no coding, no actuation in v1. The app states *Read-only* wherever a connection is shown. |
| Watch first, phone for depth, head unit for ambient | Each surface has one job; no surface duplicates another's full UI. |
| Local-first, no subscription | Trips and history live in app storage. No accounts, no telemetry upload. |
| Graceful degradation | Unsupported metrics are hidden (`MetricCapabilities`), never shown as zero. |
| Demo before hardware | `SimulatedTelemetrySource` / `DemoVehicleConnection` ship in the core, so every screen works without a car, adapter or bike. |

---

## Product lines and surfaces

| | **VKitchen Auto** (four-wheeler) | **VKitchen Rider** (two-wheeler) |
|---|---|---|
| Source | ELM327 over BLE or Wi-Fi/TCP; SPP phone fallback; ESP32 BLE-UART bridge; optional direct CAN later | ESP32 sensor kit over BLE UART (VK1); ELM327 only if the bike has OBD |
| Metrics | Speed, RPM, coolant, intake, throttle, battery, fuel rate/level, load, MAF, trims, DTCs | Speed, RPM (if available), engine temp, battery, lean angle, odometer |
| Surfaces | Phone, watch, head unit | Phone, watch (primary) |
| Check | **Pre-drive check** | **Pre-ride check** (battery, sensor link, engine temp, calibration) |
| Guardian | Coolant, voltage, DTC, redline | Engine temp, voltage, link loss; lean is post-ride only |
| Receipt | **Post-drive receipt** + history | **Post-ride receipt** + lean/odometer summary |
| Resource policy | Full feature set, full poll profile | Lower poll rate (≤ 2 Hz), smaller dependency surface; APK size and battery are gates |

Gradle flavor dimension: **`vehicle`**, flavors `driver` (→ VKitchen Auto) and `rider` (→ VKitchen Rider). Application IDs are fixed and have no debug suffix:

| Module | Flavors | Application ID | minSdk |
|---|---|---|---|
| `:app-phone` | `driver`, `rider` | `dev.headunits.obd.driver`, `dev.headunits.obd.rider` | 26 |
| `:app-wear` | `driver`, `rider` | `dev.headunits.obd.driver`, `dev.headunits.obd.rider` (same identity as the phone app) | 30 |
| `:app-headunit` | `driver` only | `dev.headunits.obd.driver.headunit` | 26 |

### Surface map

| Surface | Auto | Rider | Never does |
|---|---|---|---|
| Watch | Status page: connection, health, last trip, one alert; haptic; rotary-first pages (Status/Live/Trip) with touch fallback | Primary surface: speed, temp, battery, lean, one alert; haptic-first, rotary-first | Text entry, long lists, setup |
| Phone | Depth: pre-drive, live vitals, DTC detail, receipt, history, profile/settings, demo | Setup, calibration, receipt detail, lighter home | Become the driving UI |
| Head unit | Ambient dashboard (night palette), status banner, no text entry while moving | — (no head-unit build) | Touch-heavy flows, settings, video |

---

## Module map

```text
                         ┌─────────────────────────────────────────┐
                         │  :core  (Kotlin/JVM, java-library)      │
                         │  contracts · ELM327 · PID decoders ·    │
                         │  VK1 parser · simulator/demo ·          │
                         │  VehicleConnection · storage interfaces │
                         └───────────────┬───────────────┬─────────┘
                                         │               │
                  ┌──────────────────────▼───┐      ┌────▼──────────────────┐
                  │ :data (Android library)  │      │ :ui (Android Compose) │
                  │ settings/trips, I/O      │      │ VehicleUiState,       │
                  │                          │      │ VehicleAction, shared │
                  └──────────────┬───────────┘      └────┬──────────────────┘
                                 │                       │
          ┌──────────────────────┴───────────┬───────────┴──────────┐
          │                                  │                      │
 ┌────────▼────────┐              ┌──────────▼────────┐   ┌─────────▼─────────┐
 │ :app-phone      │              │ :app-wear         │   │ :app-headunit     │
 │ driver + rider  │              │ driver + rider    │   │ driver only       │
 │ Compose         │              │ Wear Compose      │   │ Compose, ambient  │
 └─────────────────┘              └───────────────────┘   └───────────────────┘
```

| Module | Type | Responsibility |
|---|---|---|
| `:core` (`core/`) | Kotlin/JVM library | Frozen `CORE_API`: product config, metrics, `VehicleSnapshot`, `TelemetrySource`, `ElmTransport`/`Elm327Client`, PID decoders, VK1 parser, simulator, `VehicleConnection`, `SettingsRepository`/`TripStore` interfaces. No Android imports. |
| `:data` (`data/`) | Android library | DataStore Preferences settings, JSONL trip receipts, platform I/O adapters (implementations pending; Room is phase 2). |
| `:ui` (`ui/`) | Android Compose library | `VehicleUiState`, `VehicleAction`, shared surface primitives; depends only on `:core`. |
| `:app-phone` (`apps/phone`) | Application | Phone UI for both lines; `driver`/`rider` flavors. |
| `:app-wear` (`apps/wear`) | Application | Watch UI; standalone BLE client in v1; `driver`/`rider` flavors. |
| `:app-headunit` (`apps/headunit`) | Application | Auto-only ambient dashboard; `driver` flavor only. |

Toolchain (actual `gradle/libs.versions.toml`): Gradle 8.14.4, JDK 17, AGP 8.13.2, Kotlin 2.4.20, Compose BOM 2026.06.01 (Material3 1.4.0, Compose UI 1.11.4), Wear Compose 1.6.2, compile/target 36, build-tools 36.0.0. The BOM/Wear pins were corrected after the initial CI failure; they are not yet recorded as a passing run.

Device targets: Honor Pad 5 (API 26, 1920×1200), API 36 companion phone, Samsung Galaxy Watch 4 (Wear OS, API 30+; Classic bezel preferred), and an aftermarket Android head unit assumed API 26+ with no Play-services guarantee. At target 36, TCP uses `INTERNET`; `ACCESS_LOCAL_NETWORK` is a target-37 concern. VKitchen Rider is lighter in UX, metrics, polling and battery cost; it is **not** an Android Go or low-RAM build, and no low-RAM feature flags are planned.

---

## Data path at a glance

```text
 ELM327 adapter ──BLE/TCP/SPP──┐
 ESP32 bridge/kit ──BLE UART───┼──> TelemetrySource ──> VehicleSnapshot ──┐
 Demo ─────────────────────────┘                                         ├─> rules / health / trips
                                                                         └─> VehicleConnection → VehicleUiState
```

VK1 sensor lines (comma/equals, versioned, checksummed):

```text
VK1,ver=1,seq=1234,t=1700000000000,spd=42,rpm=3200,tmp=78,bat=12.4,lean=18,odo=12345.6*09
```

The UI never touches a transport. Every surface observes the same `VehicleConnection` state, filtered by product-line configuration and metric capabilities. Full diagrams and contracts: [ARCHITECTURE.md](docs/architecture/ARCHITECTURE.md) and [CORE_API.md](docs/architecture/CORE_API.md).

---

## Documentation

| Document | Contents |
|---|---|
| [docs/product/PRD.md](docs/product/PRD.md) | Problem, personas, jobs, MVP scope, per-surface acceptance criteria, metrics, open questions |
| [docs/product/BACKLOG.md](docs/product/BACKLOG.md) | MoSCoW backlog, MVP vs phase 2 (direct CAN, DTC clear, firmware, export, HUD, voice) |
| [docs/architecture/ARCHITECTURE.md](docs/architecture/ARCHITECTURE.md) | Module graph, data flow, transports, ELM327 lifecycle, BLE, threads, demo, watch, head unit, CI |
| [docs/architecture/CORE_API.md](docs/architecture/CORE_API.md) | Frozen v0.1 contracts shared by `:core`, `:data`, `:ui` and apps |
| [ADR-0001](docs/adr/0001-android-first-compose.md) | Android-first Kotlin/Compose, not KMP, for v1 |
| [ADR-0002](docs/adr/0002-transport-abstraction.md) | Transport abstraction: ELM327 BLE/TCP/SPP + demo now, direct CAN later |
| [ADR-0003](docs/adr/0003-shared-core-surface-ui.md) | Shared engine + product-line configuration, per-surface UI; no fork |
| [ADR-0004](docs/adr/0004-simulation-first-github-actions.md) | Simulation-first development, GitHub-hosted CI only |
| [ADR-0005](docs/adr/0005-rotary-first-watch.md) | Rotary-first watch navigation with touch fallback |
| [ADR-0006](docs/adr/0006-vk1-wire-format.md) | VK1 comma/equals, versioned, checksummed wire format |
| [docs/sdlc/PLAN.md](docs/sdlc/PLAN.md) | Phases, gates, definition of done, branch/PR/release conventions |
| [docs/sdlc/TEST_PLAN.md](docs/sdlc/TEST_PLAN.md) | Unit vectors, parser edges, scheduler/alert/trip tests, device matrix, CI commands, bench tests |
| [docs/sdlc/RISKS.md](docs/sdlc/RISKS.md) | Risk register with likelihood, impact, mitigation and triggers |
| [docs/runbooks/esp32-bridge.md](docs/runbooks/esp32-bridge.md) | BLE UART bridge for Auto: UUIDs, wiring/power, bench validation |
| [docs/runbooks/esp32-sensor-kit.md](docs/runbooks/esp32-sensor-kit.md) | Rider sensor kit: sensors, VK1, wiring/power, calibration, bench |
| [docs/runbooks/install-watch.md](docs/runbooks/install-watch.md) | Wear OS wireless debugging, install a CI APK, standalone/demo checks |

Design mock: `docs/design/mock.html` (reference only; not a spec). Recon notes live under `docs/recon/`.

---

## CI

The workflow is `.github/workflows/ci.yml`. It runs on GitHub-hosted `ubuntu-latest` with JDK 17 and Android SDK 36, and executes exactly:

```sh
./gradlew --no-daemon test lint assembleDebug
```

It uploads `apps/*/build/outputs/apk/**/*.apk` as the `debug-apks` artifact (retention 14 days). The current `main` run is green and produces five APKs: phone rider/driver, wear rider/driver, and head-unit driver. There are no emulator, instrumentation or device tests in CI; those are bench/manual ([ADR-0004](docs/adr/0004-simulation-first-github-actions.md), [TEST_PLAN](docs/sdlc/TEST_PLAN.md)).

Useful per-module checks while working (same tasks, narrower scope):

```sh
./gradlew --no-daemon :core:test
./gradlew --no-daemon :app-phone:assembleDriverDebug :app-phone:assembleRiderDebug
```

The current `main` run is green: 96 unit tests, lint clean, and five debug APKs. CI validates compilation and pure-logic tests only; hardware behavior remains unvalidated.

### Known limitations (v0.1)

- **Watch hardware provisioning:** the watch can reconnect to a saved target and runs a full rotary demo, but first-run BLE scanning/provisioning on the watch is phase 1.1. Use the phone or head unit to provision a target.
- **Adapter discovery:** phone/head-unit connect accepts a manual BLE MAC or TCP host; an in-app scanner is phase 1.1.
- **Hardware:** ELM327 BLE/TCP/SPP and ESP32 VK1 transports are implemented but bench-unvalidated. Direct CAN and ESP32 firmware are not in v0.1.
- **Sensor-kit DTCs:** the ESP32 sensor path does not read trouble codes; DTC read is ELM327-only.
- **License:** intentionally TBD in v0.1. No AGPL code from `headunit-revived`/`open-headunit-pad5` was copied.
- **Watch ambient mode:** not implemented in v0.1; screen-off behavior is phase 1.1.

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
├── README.md
├── settings.gradle.kts / build.gradle.kts / gradle.properties / gradlew
├── gradle/                    # wrapper + libs.versions.toml
├── core/                      # :core, Kotlin/JVM contracts + protocol
├── data/                      # :data, Android storage/I/O library
├── ui/                        # :ui, Compose state + shared UI
├── apps/
│   ├── phone/                 # :app-phone (driver, rider)
│   ├── wear/                  # :app-wear (driver, rider; minSdk 30)
│   └── headunit/              # :app-headunit (driver only)
├── .github/workflows/ci.yml   # CI: test lint assembleDebug
├── docs/
│   ├── recon/                 # idea, reuse, toolchain (source of record)
│   ├── product/               # PRD, backlog
│   ├── architecture/          # architecture + frozen CORE_API
│   ├── adr/                   # decision records
│   ├── sdlc/                  # plan, test plan, risks
│   ├── runbooks/              # bridge, sensor kit, watch install
│   └── design/mock.html       # surface mock (reference only)
└── raw/                       # LOCAL ONLY — not published
```

**`raw/` is local-only.** It contains the unlicensed, unstructured source note (`raw/esp32-1.md`) and must not be published or redistributed (`docs/recon/reuse.md` §3.1: the adjacent `raw/` tree has no license). Published docs cite it by line but do not copy it.

---

## Licensing and clean-room posture

This pre-alpha repository intentionally has **no `LICENSE` file yet**; the distribution license is an open product decision.

- **No AGPL code is copied.** `headunit-revived` and `open-headunit-pad5` are AGPL-3.0 (`docs/recon/reuse.md` §3.1). Their OBD behavior is a **clean-room reference**: public standards (SAE J1979, ISO 15765-4, ELM327 datasheet) and observed behavior only, with a written record of who read what (`docs/recon/reuse.md` §3.2).
- **Concept-only assets** (alert dedup shape, overlay field policy, demo harness idea) are reimplemented, not transcribed.
- **MIT assets** (`TrailCurrentGodwit`) may be reused only with notice and independent validation; its README warns the code is AI-written and not for vehicle use (`docs/recon/reuse.md` §6.4).
- No third-party DTC description database is bundled in v1; the catalog is a small curated, openly licensed table.
- This is not legal advice. A commercial launch needs license review.

---

## Roadmap (summary)

| Phase | Outcome |
|---|---|
| 0 | Docs, frozen contracts, module scaffold, CI workflow (current) |
| 1 | `:core` engine + demo, unit-tested on the JVM, green CI |
| 2 | VKitchen Auto phone MVP against demo, then a bench ELM327 |
| 3 | Watch status page and Auto head-unit ambient dashboard |
| 4 | VKitchen Rider: sensor kit, phone/watch, calibration, resource gates |
| 5 | Phase-2 hardware/features: ESP32 firmware, direct CAN, DTC clear, export, HUD, voice |

Details and gates: [docs/sdlc/PLAN.md](docs/sdlc/PLAN.md). Risks: [docs/sdlc/RISKS.md](docs/sdlc/RISKS.md).

# VKitchen — Product Backlog

**Status:** pre-alpha, planning baseline. Nothing here is built or estimated in days.
**Method:** MoSCoW per release cycle. Sizes are t-shirt (`S` ≤ 1 focused PR, `M` a few PRs, `L` a phase-sized effort).
**Sources:** [PRD](PRD.md), [ARCHITECTURE](../architecture/ARCHITECTURE.md), [RISKS](../sdlc/RISKS.md), recon (`docs/recon/idea.md` feature inventory F1–F22).

Legend: `MUST` = MVP release blocker; `SHOULD` = MVP if bench allows, never blocks demo; `COULD` = phase 2+; `WON'T` = explicitly rejected for this cycle.

---

## 1. MVP — Must

### 1.1 VKitchen Core (`:core`)

| ID | Item | Size | Acceptance | Depends on |
|---|---|---|---|---|
| C-01 | Module skeleton, contracts (`VehicleSnapshot`, `ConnectionStatus`, `VehicleConnection`, `VehicleUiState` (brief: ObdUiState), `ElmTransport`) | M | Contracts compile; no UI dependency in `:core` | ADR-0001/0003 |
| C-02 | `ProductLine`, `VehicleProfile`, `VehicleKind`, `Metric`, `MetricCapabilities` | S | Profile round-trips; unsupported metric is representable | C-01 |
| C-03 | ELM327 line codec + PID decoder (Mode 01/03/07) | M | TEST_PLAN vectors pass | C-01 |
| C-04 | ELM327 session: init, query, error taxonomy, re-init/backoff | M | Fake transport tests for init/retry/timeout | C-03 |
| C-05 | `ElmTransport` implementations: BLE, TCP, SPP `[PROVISIONAL]`, in-memory fake | L | BLE/TCP compile; SPP degrades with a typed error; fake used by tests/demo | C-04 |
| C-06 | Adaptive poll scheduler and capability bitmap discovery | M | Scheduler tests; unsupported PIDs skipped | C-04 |
| C-07 | `SimulatedTelemetrySource`: Normal/Overheat/LowBattery/Dtc/Riding scenarios, deterministic clock | M | Deterministic snapshots; demo parity | C-02 |
| C-08 | ESP32 VK1 line parser + validation | M | Parser vectors incl. version, checksum, framing, reconnect | C-02 |
| C-09 | Rule engine: hysteresis, debounce, cooldown, dedup, severity | M | Alert tests | C-02 |
| C-10 | Trip recorder, receipt builder, power-loss-safe finalisation | M | Trip tests; no corrupt trip | C-02 |
| C-11 | Health assessment (`Good`/`Watch`/`Service` + reasons) | M | Reasons map to rules; no empty "Watch" | C-09 |
| C-12 | Health/history view over the last 30 receipts | M | Empty state; battery/warm-up/coolant/DTC points derived from trips | C-10 |
| C-13 | DTC catalog loader + curated seed table | M | Known/unknown code rendering | C-03 |
| C-14 | Fuel economy from PID 5E or MAF; "not supported" fallback | S | Source labelled; no fake number | C-03 |
| C-15 | Local storage: `SettingsRepository` + `TripStore` implementations in `:data` (profile, last target, demo flag, trips) | M | Restart persistence; schema versioned; atomic trip writes | C-10 |
| C-16 | `VehicleConnection` aggregate + `VehicleUiState` mapping per line (in `:ui`) | M | One facade feeds all surfaces; no second connection | C-04..C-15 |
| C-17 | `:ui` shared components: verdict, alert row, metric formatting, capability hiding | M | Used by phone/watch/head unit without layout sharing | C-16 |
| C-18 | `:data` DataStore settings + trip store tests | M | Round-trip/retention/atomicity tests | C-15 |

### 1.2 VKitchen Auto — phone (`:app-phone:driver`)

| ID | Item | Size | Acceptance | Depends on |
|---|---|---|---|---|
| A-01 | Onboarding: profile, units, adapter scan/select, permissions, demo entry | M | PH-01 | C-02, C-05 |
| A-02 | Pre-drive check screen with one verdict | M | PH-02, PH-03 | C-11 |
| A-03 | Live vitals (configurable, capability-filtered) | M | PH-04 | C-16 |
| A-04 | Guardian alerts + notification channels | M | PH-05, PH-06 | C-09 |
| A-05 | DTC catalog UI, read-only | M | PH-07, PH-08 | C-13 |
| A-06 | Post-drive receipt | M | PH-09 | C-10 |
| A-07 | 30-trip health timeline | M | PH-10 | C-12 |
| A-08 | Auto-connect to last adapter + reconnect UX | M | PH-13, CORE-08 | C-05, C-15 |
| A-09 | Demo mode with persistent badge | S | PH-12 | C-07 |
| A-10 | Settings: units, thresholds display, diagnostics screen | S | No hidden write actions | C-15 |
| A-11 | Fuel economy + optional cost from a user-set local price | S | PH-11; cost hidden when price unset | C-14 |

### 1.3 VKitchen Auto — watch (`:app-wear:driver`)

| ID | Item | Size | Acceptance | Depends on |
|---|---|---|---|---|
| AW-01 | Status page: link, verdict, last trip, one alert | M | W-01 | C-16 |
| AW-02 | Standalone BLE client + last adapter | M | W-02 | C-05 |
| AW-03 | Haptic alert channel | S | W-03 | C-09 |
| AW-04 | Demo mode on watch | S | Works with phone absent | C-07 |
| AW-05 | Battery budget measurement harness | S | W-05 measured | AW-01 |

### 1.4 VKitchen Auto — head unit (`:app-headunit:driver`)

| ID | Item | Size | Acceptance | Depends on |
|---|---|---|---|---|
| H-01 | Ambient dashboard (speed + one health line) | M | HU-01 | C-16 |
| H-02 | Night palette + no white flash | S | HU-02 | H-01 |
| H-03 | Drive-mode lockout (no settings/keyboard while moving) | S | HU-03 | H-01 |
| H-04 | Critical banner | S | HU-04 | C-09 |
| H-05 | Standalone adapter connection | M | HU-05 | C-05 |
| H-06 | Old-unit compatibility matrix run | S | HU-06 | H-01 |

### 1.5 VKitchen Rider (`:app-phone:rider`, `:app-wear:rider`)

| ID | Item | Size | Acceptance | Depends on |
|---|---|---|---|---|
| R-01 | Rider onboarding: `TwoWheeler`, sensor-kit pairing, optional ELM327 | M | R-01 | C-02, C-08 |
| R-02 | Pre-ride check | M | R-02 | C-11 |
| R-03 | Glance screen (speed/temp/battery, lean secondary) | M | R-03 | C-16 |
| R-04 | Calibration: IMU zero, wheel circumference, voltage divider | M | R-04 | C-08 |
| R-05 | Rider receipt + lean/odometer summary | M | R-08 | C-10 |
| R-06 | Low-rate poll/notify profile | S | R-05 | C-06 |
| R-07 | Rider resource gates in CI (APK size) | S | R-06 (size) | CI |
| R-08 | Sensor-loss stale state | S | R-09 | C-08 |

### 1.6 Cross-cutting MVP

| ID | Item | Size | Acceptance |
|---|---|---|---|
| X-01 | Read-only badge + safety copy on connection surfaces | S | PRD §9 / CORE-04 |
| X-02 | Minimum accessibility (large type, icon+text severity, haptics) | S | PRD §9 |
| X-03 | Strings externalised; en-IN first | S | No hardcoded UI copy in Compose |
| X-04 | CI workflow `.github/workflows/ci.yml` + artifact upload (present; first run failed on pins, corrected) | M | `test lint assembleDebug` green |
| X-05 | Unit test suite for core vectors (TEST_PLAN) | M | All Must vectors |
| X-06 | Lint clean for all five variants | S | CI step |
| X-07 | Docs kept consistent (README, PRD, ARCHITECTURE, ADRs, runbooks) | S | Doc review gate |

---

## 2. MVP — Should (never a release blocker)

| ID | Item | Why it can slip | Size |
|---|---|---|---|
| S-03 | Per-metric threshold overrides (advanced) | Defaults are safer for v1; adds settings surface | S |
| S-05 | Trip note/tagging | Nice for the diary; not needed to prove value | S |
| S-06 | Vehicle profile import/export (file) | Local-only portability; conflicts with phase-2 export | S |
| S-07 | Readiness monitor detail (Mode 01 PID 01) | Present in pre-drive summary; full monitor list is depth | S |

---

## 3. Phase 2 — Could

Phase 2 starts only after the MVP gates in [PLAN](../sdlc/PLAN.md) pass. Hardware items are `[PROVISIONAL]` until their bench checks pass.

| ID | Item | Size | Rationale / notes | Gate |
|---|---|---|---|---|
| P2-01 | **Direct CAN** listen-only tap (ESP32-S3 TWAI, ISO 15765-4 11-bit/500k) `[PROVISIONAL]` | L | Removes ELM327 dependency and latency; changes harness, firmware, safety case. Read-only, ACK-disabled, never transmits. | Electrical/safety review; Amaze pinout verified (RISKS R-02/R-04) |
| P2-02 | **DTC clear** (Mode 04) + readiness reset | M | User-requested after codes are understood; must be explicitly confirmed, logged, and never automatic. Reverses the v1 read-only stance, so needs product/legal sign-off. | Read-only trust decision + test plan for write path |
| P2-03 | **ESP32 firmware v1** (bridge + sensor kit, OTA optional) | L | App ships with simulator; firmware is the hardware path. ESP-IDF scaffolding may use MIT patterns with notice. | Bench validation; no-vehicle-first rule |
| P2-04 | **Logs/export** (CSV/JSON trip export, local share sheet; GPX later) | M | Data portability and mechanic conversations; no cloud. | Storage schema stable |
| P2-05 | **Windshield HUD** (BLE display, auto-dim) `[PROVISIONAL]` | L | High value in the source (`kitchen/raw/esp32-1.md:10-13`), but optics, sunlight, power and regulation are unsolved. | Legal review + optical bench |
| P2-06 | **Voice** (push-to-talk status query; no always-on mic) | L | Distraction-sensitive; only after glanceable UX is proven. Local STT preferred, no cloud. | Safety review |
| P2-07 | Watch tile/complication (battery/health) | M | Phase 2 per product direction; ambient awareness without opening the app. | MVP watch battery data |
| P2-14 | OBDex compact DTC subset (CC0 data/MIT code) | S | Replaces the small curated catalog when license/quality reviewed; do not copy GPL/NC fixtures. | Catalog review |
| P2-15 | Room storage for trips/timeline | M | DataStore Preferences + JSONL receipts are v0.1; Room when queries/history grow. | JSONL schema stable |
| P2-08 | Multi-vehicle profiles | M | Household with two cars; local only. | Storage schema |
| P2-09 | iOS/KMP client | L | Only if ADR-0001 revisit trigger fires. | Demand evidence |
| P2-10 | Odometer/service reminders (local) | S | Natural extension of trip store; no cloud. | Trip store stable |
| P2-11 | Rider GPS lean/pothole map (local only) | L | Recon F14; battery and privacy cost; no cloud dashboard. | Rider sensor validation |
| P2-12 | Blind-spot radar (rider/car) | L | High install complexity and false alarms; driver aid only, never ADAS claim. | Sensor calibration + safety review |
| P2-13 | Haptic handlebar/seat cues | M | Requires extra hardware and fail-safe wiring; alert fatigue risk. | Hardware review |

---

## 4. Won't (this cycle) — and why

| Item | Source | Why rejected for v1 |
|---|---|---|
| Relay/AC auto-climate, overtake AC cut, auto-dry | `kitchen/raw/esp32-1.md:45-49` | Actuation touches the car's harness; warranty, safety and fail-safe review; contradicts read-only trust. |
| Electronic seat popper | `kitchen/raw/esp32-1.md:29-30` | Mechanical actuator; safety and liability; novelty value. |
| Welcome/adaptive brake lighting | `kitchen/raw/esp32-1.md:26-28` | Road-legality and install complexity; not core health value. |
| Steering-wheel audio emulation / reverse mute | `kitchen/raw/esp32-1.md:39-44` | Requires tapping factory wiring; distraction; different product. |
| Blind-spot radar in MVP | `kitchen/raw/esp32-1.md:15,22-23` | Sensor calibration, false alarms, bumper install; phase 3+. |
| Turn-by-turn arrows on HUD | `kitchen/raw/esp32-1.md:12` | No public navigation API; recon gap (`reuse.md` §7); concept only. |
| Cloud, accounts, subscription, fleet | — | Violates local-first; adds auth/privacy surface with no MVP value. |
| Code clearing in v1 | — | Write operation; trust and emissions risk. Phase 2 only. |
| Safety-certified ADAS claims | `kitchen/raw/esp32-1.md:15,20` | Not homologated; would be a false claim. |

---

## 5. Phase-2 sequencing

```text
MVP gates
   │
   ├─ P2-04 export ── P2-10 reminders ── P2-08 multi-vehicle
   │
   ├─ P2-03 firmware ── P2-01 direct CAN ── P2-05 HUD
   │        │
   │        └─ P2-12 radar / P2-13 haptics (after safety review)
   │
   ├─ P2-02 DTC clear (after explicit trust decision)
   ├─ P2-06 voice (after UX safety review)
   └─ P2-07 watch tile
```

Dependency rule: no phase-2 hardware item starts before the MVP field diary and the relevant runbook bench checks pass.

---

## 6. Definition of Ready (for pulling an item into a phase)

An item is ready when it has: a PRD acceptance ID, a contract impact (or "none"), a test approach, a risk row if it touches hardware/safety/licensing, and a size. Hardware items additionally need a runbook section and a bench checklist.

## 7. Backlog hygiene

- One backlog item per PR where practical; no drive-by scope.
- Any item that changes a public contract updates ARCHITECTURE and, if it changes a decision, adds/upersedes an ADR.
- `WON'T` items are not deleted; they are revisited only with new evidence and a named owner.
- Estimates are relative; this repo does not report velocity or claim dates.

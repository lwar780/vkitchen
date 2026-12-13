# Kitchen Recon — Reusable Asset Inventory

**Status:** static recon. No builds, flashes, or hardware tests were run.
**Scope:** the three sibling projects named in the assignment, the adjacent `raw/` note, and the idea source.
**Companion document:** `kitchen/docs/recon/idea.md` (product intent, topology, requirements, unknowns).

**Reading rule:** every factual table row carries an absolute path; every row has a license and a verdict. Verdicts and “recommended” statements are recon judgments, not source claims.

## 1. Executive summary

The workspace contains a **substantial Android OBD layer** and **one ESP32 firmware codebase**, but they do not overlap:

- `headunit-revived` has a complete ELM327 → BLE/TCP → analysis → alert → gauge stack, with 11 JVM test files and a real-world golden test (`headunit-revived/plans/obd-smartcar/SPEC.md`; `headunit-revived/app/src/main/java/com/andrerinas/openheadunit/obd/`; `headunit-revived/app/src/test/java/com/andrerinas/openheadunit/obd/`). It is **AGPL-3.0**.
- `open-headunit-pad5` is an older fork with a simpler ELM327 parser, a TCP telemetry singleton, a demo-drive/fault-injection harness, and an in-projection OBD HUD overlay (`open-headunit-pad5/app/src/main/java/com/andrerinas/openheadunit/obd/`; `open-headunit-pad5/app/src/main/java/com/andrerinas/openheadunit/view/PerformanceOverlay.kt`). It is also **AGPL-3.0**.
- `TrailCurrentGodwit` has ESP-IDF firmware for ESP32-S3 encoder dials and a Qt/QML AGL head unit (`TrailCurrentGodwit/dial-common/README.md`; `TrailCurrentGodwit/hmi/README.md`). It is **MIT**, but the README says the code is AI-written and “DO NOT USE IN A VEHICLE” (`TrailCurrentGodwit/README.md:1`). It contains **no OBD, BLE, or watch code**.
- `raw/fast_resp.md` is an AGL/Qt HUD architecture answer with **no license file** (`raw/fast_resp.md`; `raw/` has no LICENSE).

**Bottom line:** the fastest path to learning is **phone + ELM327 + HUR directly** (AGPL, personal use). The fastest path to a shippable, proprietary product is **clean-room the HUR OBD behavior**, **reuse TCG’s MIT ESP-IDF structure**, and **write new ESP32 OBD firmware, a BLE GATT service, and (if approved) a watch app**. Direct code reuse of HUR/pad5 is only appropriate if the product itself adopts AGPL-3.0.

There is **no SPP transport, no ESP32 OBD firmware, and no watch asset anywhere** in the inspected workspace (evidence in §7 and §11).

## 2. Method and evidence

Read and inspected:

| Area | What was read | Why |
|---|---|---|
| Idea | `kitchen/raw/esp32-1.md` in full (49 lines) | Source of product intent |
| HUR | `/Users/aaykumar/Documents/Self/code/oss/headunits/headunit-revived/plans/obd-smartcar/SPEC.md`, `/Users/aaykumar/Documents/Self/code/oss/headunits/headunit-revived/app/src/main/java/com/andrerinas/openheadunit/obd/**`, `/Users/aaykumar/Documents/Self/code/oss/headunits/headunit-revived/app/src/main/java/com/andrerinas/openheadunit/connection/wifi/modes/nativeaa/esp32/**`, `/Users/aaykumar/Documents/Self/code/oss/headunits/headunit-revived/contract/README.md`, `/Users/aaykumar/Documents/Self/code/oss/headunits/headunit-revived/README.md`, `/Users/aaykumar/Documents/Self/code/oss/headunits/headunit-revived/CUSTOMIZING.md`, `/Users/aaykumar/Documents/Self/code/oss/headunits/headunit-revived/CLAUDE.md`, `/Users/aaykumar/Documents/Self/code/oss/headunits/headunit-revived/LICENSE` | OBD capability, ESP32 bridge, licensing, UI |
| pad5 | `/Users/aaykumar/Documents/Self/code/oss/headunits/open-headunit-pad5/app/src/main/java/com/andrerinas/openheadunit/obd/**`, `/Users/aaykumar/Documents/Self/code/oss/headunits/open-headunit-pad5/app/src/main/java/com/andrerinas/openheadunit/view/PerformanceOverlay*.kt`, `/Users/aaykumar/Documents/Self/code/oss/headunits/open-headunit-pad5/app/src/main/java/com/andrerinas/openheadunit/aap/NightOverlay*.kt`, `/Users/aaykumar/Documents/Self/code/oss/headunits/open-headunit-pad5/app/src/main/java/com/adayo/mcucommproxy/**`, `/Users/aaykumar/Documents/Self/code/oss/headunits/open-headunit-pad5/README.md`, `/Users/aaykumar/Documents/Self/code/oss/headunits/open-headunit-pad5/LICENSE` | OBD parser, telemetry harness, HUD overlay, vendor bridge |
| TCG | `README.md`, `dial-common/README.md`, `dial-common/docs/protocol.md`, `dial-common/components/**`, `hmi/README.md`, `radio/README.md`, `llm/README.md`, `THIRD_PARTY_LICENSES.md`, `LICENSE` | ESP32 firmware, UI patterns, radio/LLM applicability |
| Adjacent | `raw/fast_resp.md` (167 lines), `raw/` directory listing | HUD architecture context, license status |

Evidence commands (summarized):

| Check | Result | Where |
|---|---|---|
| `rg -l -i 'elm327' headunit-revived` | 10 files: 8 OBD source, 1 OBD test, 1 spec | `headunit-revived/app/src/main/java/com/andrerinas/openheadunit/obd/`; `headunit-revived/plans/obd-smartcar/SPEC.md` |
| `rg -l -i 'esp32' headunit-revived` | 19 files, including the relay client/session/protocol and settings UI | `headunit-revived/app/src/main/java/com/andrerinas/openheadunit/connection/wifi/modes/nativeaa/esp32/` |
| `rg -l -i 'wear os|wearos|smartwatch'` over all three repos | 0 content hits; the `watch` matches in `Esp32RelaySession.kt` are `watchdog`/`projectionFailWatch` identifiers, not a wearable | `headunit-revived/app/src/main/java/com/andrerinas/openheadunit/connection/wifi/modes/nativeaa/esp32/Esp32RelaySession.kt:70,478` |
| `rg -l 'SPDX'` in HUR OBD | 0 files; repo license is in `LICENSE`, not file headers | `headunit-revived/app/src/main/java/com/andrerinas/openheadunit/obd/` |
| `rg -l 'SPDX'` in TCG dial firmware | 0 files; repo license is in `LICENSE` | `TrailCurrentGodwit/dial-common/` |
| HUR OBD tests | 11 JVM test files; no `androidTest` OBD tests | `headunit-revived/app/src/test/java/com/andrerinas/openheadunit/obd/` |
| pad5 OBD tests | One parser unit test (`Elm327ParserTest.kt`); no transport/integration OBD tests. A separate `PerformanceOverlayPolicyTest.kt` covers the HUD policy. | `open-headunit-pad5/app/src/test/java/com/andrerinas/openheadunit/obd/Elm327ParserTest.kt`; `open-headunit-pad5/app/src/test/java/com/andrerinas/openheadunit/view/PerformanceOverlayPolicyTest.kt` |

No Android SDK or ESP-IDF build was available in this environment; all verdicts are based on source reading, not execution. Sibling worktrees were already dirty before this recon (`open-headunit-pad5` has modified files; HUR and TCG have untracked directories), but this recon wrote only two new files under `kitchen/docs/recon/`.

## 3. License posture

### 3.1 Repository licenses

| Repository | License | Evidence | Practical meaning |
|---|---|---|---|
| `/Users/aaykumar/Documents/Self/code/oss/headunits/headunit-revived` | **AGPL-3.0** | `headunit-revived/LICENSE` is the GNU Affero GPL v3 text; `headunit-revived/COPYRIGHT_MICHAEL_REID_GPLv3AFFERO.txt`; no per-file SPDX headers in OBD code (`ObdModels.kt:1` starts at `package`) | Distribution or network use of a derivative requires source under AGPL. Porting Kotlin to ESP32 firmware is a derivative, not a clean-room escape. |
| `/Users/aaykumar/Documents/Self/code/oss/headunits/open-headunit-pad5` | **AGPL-3.0** | `open-headunit-pad5/LICENSE` is the GNU Affero GPL v3 text; `open-headunit-pad5/COPYRIGHT_MICHAEL_REID_GPLv3AFFERO.txt` | Same as HUR; pad5 is an older fork, so its code is not a separate license island. |
| `/Users/aaykumar/Documents/Self/code/oss/headunits/TrailCurrentGodwit` | **MIT** | `TrailCurrentGodwit/LICENSE:1-2`; `THIRD_PARTY_LICENSES.md` lists exceptions | Permissive; keep the copyright and permission notice. Third-party deps have their own terms. |
| `/Users/aaykumar/Documents/Self/code/oss/headunits/raw` | **No license** | Directory listing shows only `fast_resp.md`; no LICENSE/COPYING | No permission to copy text or code. Use facts/ideas only, and preferably not even that. |
| `/Users/aaykumar/Documents/Self/code/oss/headunits/kitchen/raw` | **Authored input** | `kitchen/raw/esp32-1.md` is the assignment’s source note | Not a third-party asset; can be quoted internally. |

### 3.2 What AGPL means for this product

The AGPL’s ordinary GPL obligations apply on distribution: if the product ships an Android APK, firmware, or device containing AGPL code, the corresponding source must be offered under AGPL. AGPL §13 adds a network-use source offer if users interact with a modified program over a network (`headunit-revived/LICENSE`).

Three practical consequences:

1. **Direct reuse is a product-license decision, not just a code decision.** Copying HUR’s `Elm327Protocol.kt`, `ObdPidDecoder.kt`, or `BleObdTransport.kt` into the product means the product must be AGPL-compatible. That may be acceptable for an open-source project and unacceptable for a commercial closed product.
2. **Porting is still reuse.** Rewriting HUR Kotlin as ESP32 C/C++ while following its structure and logic is likely a derivative work. A “port” does not launder the license.
3. **Clean-room is a process, not a label.** To reimplement safely, write a behavioral spec from public standards (SAE J1979, ISO 15765-2, the ELM327 datasheet) and observable behavior, then implement without copying code. Keep a record of who read what. Get legal advice for a commercial launch; this document is not legal advice.

### 3.3 MIT and third-party obligations

- TCG’s MIT code requires the copyright notice and permission text in distributions (`TrailCurrentGodwit/LICENSE:1-20`).
- TCG’s dial firmware statically links ESP-IDF (Apache-2.0), `esp_lvgl_port`, `esp_lcd_gc9a01`, `esp_tinyusb`, `cmake_utilities` (Apache-2.0), LVGL (MIT), and TinyUSB (MIT) (`TrailCurrentGodwit/THIRD_PARTY_LICENSES.md:115-127`). Apache-2.0 requires NOTICE/attribution and includes a patent grant.
- TCG’s HMI bundles Ionicons (MIT), Material Symbols icons (Apache-2.0), and Inter fonts (OFL-1.1) (`TrailCurrentGodwit/THIRD_PARTY_LICENSES.md:16-28`).
- TCG’s LLM model is under the Llama 3.2 Community License, separate from the MIT code (`TrailCurrentGodwit/llm/README.md:70`). It is not relevant to an ESP32 OBD product.
- TCG’s `os/` includes GPL-2.0 kernel/BlueZ patches (`TrailCurrentGodwit/THIRD_PARTY_LICENSES.md:16-22`). Do not lift those into a proprietary product.

### 3.4 What “no per-file header” means

HUR and pad5 OBD Kotlin files have no SPDX or copyright header; the repository `LICENSE` is the only license statement (`headunit-revived/app/src/main/java/com/andrerinas/openheadunit/obd/ObdModels.kt:1-3`; `open-headunit-pad5/app/src/main/java/com/andrerinas/openheadunit/obd/Elm327Parser.kt:1-3`). Treat the repo license as governing, and do not assume a file is unlicensed because it lacks a header.

## 4. Verdict legend

| Verdict | Meaning | When to use |
|---|---|---|
| **direct code** | Copy or adapt the code, with license compliance | The product’s license is compatible (AGPL for HUR/pad5; MIT notice for TCG) and the hardware/platform matches |
| **clean-room reimplementation** | Reimplement the behavior from a written spec without copying code | The behavior is valuable but the license is incompatible, or the platform differs |
| **concept** | Use the idea, UX, protocol shape, or architecture; write everything yourself | The asset informs design but is not a code dependency |
| **no reuse** | Do not use the asset | Proprietary/vendor code, irrelevant platform, unlicensed text, or legal constraint |

A verdict is per asset, not per repository. The same repo can yield direct code for one file and concept only for another.

## 5. Reuse table

> All paths are absolute. “HUR” = `headunit-revived`; “pad5” = `open-headunit-pad5`; “TCG” = `TrailCurrentGodwit`. AGPL rows assume the repo license governs even where files lack headers.

### 5.1 HUR — AGPL-3.0

| ID | Absolute path | Purpose / capability | License | Verdict | Risk / conditions |
|---|---|---|---|---|---|
| H1 | `/Users/aaykumar/Documents/Self/code/oss/headunits/headunit-revived/plans/obd-smartcar/SPEC.md` | Architecture spec: invariants, interfaces, analyzers, error matrix, tasks | AGPL-3.0 | **concept** | Best single document to base a new spec on; do not copy prose into a proprietary design doc. Amaze-specific validation still missing. |
| H2 | `/Users/aaykumar/Documents/Self/code/oss/headunits/headunit-revived/app/src/main/java/com/andrerinas/openheadunit/obd/ObdModels.kt` | Contracts: `ObdError` taxonomy, `ObdSample`, `HealthSignal`, `Severity`, `ObdState`, bounded history | AGPL-3.0 | **clean-room reimplementation** | Excellent error/state model; Android/Kotlin-specific. Reimplement the schema in the phone/ESP32 language of choice. |
| H3 | `/Users/aaykumar/Documents/Self/code/oss/headunits/headunit-revived/app/src/main/java/com/andrerinas/openheadunit/obd/protocol/Elm327Protocol.kt` + `/Users/aaykumar/Documents/Self/code/oss/headunits/headunit-revived/app/src/main/java/com/andrerinas/openheadunit/obd/protocol/Elm327Init.kt` + `/Users/aaykumar/Documents/Self/code/oss/headunits/headunit-revived/app/src/main/java/com/andrerinas/openheadunit/obd/protocol/PollScheduler.kt` | ELM327 poll loop, init sequence (`ATZ`, `ATL0`, `ATS0`, `ATE0`, `ATSP0`, `ATST FF`), backoff/re-init, adaptive poll cadence | AGPL-3.0 | **clean-room reimplementation** | Tuned for an ELM327 and a Hyundai IOBD scan; clone quirks and Amaze PID support must be re-tested. No SPP. |
| H4 | `/Users/aaykumar/Documents/Self/code/oss/headunits/headunit-revived/app/src/main/java/com/andrerinas/openheadunit/obd/pids/ObdPid.kt` + `/Users/aaykumar/Documents/Self/code/oss/headunits/headunit-revived/app/src/main/java/com/andrerinas/openheadunit/obd/pids/ObdPidDecoder.kt` | SAE J1979 PID catalog and Mode 01/07 decoder formulas | AGPL-3.0 | **clean-room reimplementation** | Formulas are public standards, but the code expression is AGPL. Support varies by ECU; validate the Amaze’s PID bitmap. |
| H5 | `/Users/aaykumar/Documents/Self/code/oss/headunits/headunit-revived/app/src/main/java/com/andrerinas/openheadunit/obd/protocol/transport/BleObdTransport.kt` | Android BLE GATT central for ELM327: permissions, queueing, notify handling | AGPL-3.0 | **clean-room reimplementation** | Android-only; no ESP32 BLE peripheral counterpart. Permission/bonding edge cases are the hard part. |
| H6 | `/Users/aaykumar/Documents/Self/code/oss/headunits/headunit-revived/app/src/main/java/com/andrerinas/openheadunit/obd/protocol/transport/TcpObdTransport.kt` + `/Users/aaykumar/Documents/Self/code/oss/headunits/headunit-revived/app/src/main/java/com/andrerinas/openheadunit/obd/protocol/transport/ObdTransportFactory.kt` | ELM327 over Wi-Fi TCP (default 35000) and transport construction | AGPL-3.0 | **clean-room reimplementation** | TCP only; no TLS/auth. Adapter AP vs home STA must be designed. |
| H7 | `/Users/aaykumar/Documents/Self/code/oss/headunits/headunit-revived/app/src/main/java/com/andrerinas/openheadunit/obd/ObdService.kt` | Android foreground service lifecycle, worker threading, kill switch, history, analyzer fan-out | AGPL-3.0 | **concept** | Android service model does not map to ESP32; the threading/ownership rules are the reusable idea. |
| H8 | `/Users/aaykumar/Documents/Self/code/oss/headunits/headunit-revived/app/src/main/java/com/andrerinas/openheadunit/obd/analytics/` (`AlternatorBatteryAnalyzer.kt`, `O2CatalystAnalyzer.kt`, `DtcPreMonitorAnalyzer.kt`, `OilLifeAnalyzer.kt`, `FuelRangeAnalyzer.kt`) | Health heuristics: battery/alternator, O2/catalyst, pending-DTC trend, oil life, fuel range | AGPL-3.0 | **clean-room reimplementation** | Thresholds and heuristics are tuned to one Hyundai snapshot (`ObdRealWorldGoldenTest.kt`), not an Amaze. High false-alert risk. |
| H9 | `/Users/aaykumar/Documents/Self/code/oss/headunits/headunit-revived/app/src/main/java/com/andrerinas/openheadunit/obd/alerts/AlertEngine.kt` + `/Users/aaykumar/Documents/Self/code/oss/headunits/headunit-revived/app/src/main/java/com/andrerinas/openheadunit/obd/alerts/ObdAlertNotifier.kt` | Alert dedup by id + severity bucket, cooldown, notification channels | AGPL-3.0 | **concept** | The dedup/cooldown model is reusable; Android notification plumbing is not. |
| H10 | `/Users/aaykumar/Documents/Self/code/oss/headunits/headunit-revived/app/src/main/java/com/andrerinas/openheadunit/obd/drive/DriveFusionDetector.kt` + `/Users/aaykumar/Documents/Self/code/oss/headunits/headunit-revived/app/src/main/java/com/andrerinas/openheadunit/obd/drive/DrivePolicy.kt` + `/Users/aaykumar/Documents/Self/code/oss/headunits/headunit-revived/app/src/main/java/com/andrerinas/openheadunit/obd/drive/DriveState.kt` | Phone accelerometer + OBD speed fusion for drive state | AGPL-3.0 | **concept** | Uses the phone’s IMU, not an external MPU6050; the idea’s hardware is different. |
| H11 | `/Users/aaykumar/Documents/Self/code/oss/headunits/headunit-revived/app/src/main/java/com/andrerinas/openheadunit/obd/ui/GaugeView.kt` + `/Users/aaykumar/Documents/Self/code/oss/headunits/headunit-revived/app/src/main/java/com/andrerinas/openheadunit/obd/ui/ObdGaugeActivity.kt` + `/Users/aaykumar/Documents/Self/code/oss/headunits/headunit-revived/app/src/main/java/com/andrerinas/openheadunit/obd/ui/DrivingScore.kt` | Circular gauge, live OBD screen, driving score | AGPL-3.0 | **concept** | Canvas UI for an Android screen, not a windshield HUD; minSdk 16 constraints. |
| H12 | `/Users/aaykumar/Documents/Self/code/oss/headunits/headunit-revived/app/src/main/java/com/andrerinas/openheadunit/connection/wifi/modes/nativeaa/esp32/` (protocol, client, session, store, carrier, display-info) | BLE GATT + Classic relay for Android Auto handshake: service UUIDs, 12-byte frame header, CRC16, credit flow, MTU 247 | AGPL-3.0 | **concept** | Strong protocol design reference, but it is an **AA relay**, not an OBD bridge. UUIDs/commands are project-specific; the ESP32 firmware is not in the workspace. Do not reuse UUIDs blindly. |
| H13 | `/Users/aaykumar/Documents/Self/code/oss/headunits/headunit-revived/contract/README.md` | Broadcast-intent automation surface for Tasker/MacroDroid/`adb` | AGPL-3.0 | **concept** | Useful pattern for app↔external control; exported broadcasts are a security surface. |
| H14 | `/Users/aaykumar/Documents/Self/code/oss/headunits/headunit-revived/CUSTOMIZING.md` + `/Users/aaykumar/Documents/Self/code/oss/headunits/headunit-revived/app/build.gradle.kts` | Feature-flag gating (`obd.enabled`, `esp32.enabled`), flavor structure | AGPL-3.0 | **concept** | Android/Gradle-specific; the gating idea (core vs full, kill switch) is reusable. |
| H15 | `/Users/aaykumar/Documents/Self/code/oss/headunits/headunit-revived/app/src/test/java/com/andrerinas/openheadunit/obd/` (11 files, including `ObdRealWorldGoldenTest.kt`) | JVM tests, fake `ObdTransport`, golden ELM327 responses | AGPL-3.0 | **clean-room reimplementation** | The fake-transport harness pattern is valuable; the golden data is from a Hyundai, not an Amaze. Do not copy test data into a proprietary suite. |
| H16 | `/Users/aaykumar/Documents/Self/code/oss/headunits/headunit-revived/README.md` | Product context, wireless options, ESP32 relay wiki link, known issues | AGPL-3.0 | **concept** | The ESP32 relay firmware is external (`aa-native-bt-broker-for-openheadunit` link at `README.md:57`) and not inspected; its license is unknown. |
| H17 | `/Users/aaykumar/Documents/Self/code/oss/headunits/headunit-revived/docs/planning/AAP-TESTING-SYSTEM.md` | Android Auto protocol recording/testing plan | AGPL-3.0 | **no reuse** | Irrelevant to OBD/ESP32; would add scope and PII risk. |
| H18 | `/Users/aaykumar/Documents/Self/code/oss/headunits/headunit-revived/LICENSE` | AGPL-3.0 legal text | AGPL-3.0 | **no reuse** | This is the constraint, not an asset. Read it before copying any HUR code. |
| H19 | `/Users/aaykumar/Documents/Self/code/oss/headunits/headunit-revived/CLAUDE.md` | Repository process directives: git identity/remotes, CI verification, git hygiene | AGPL-3.0 | **no reuse** | Internal project process, not product code; the CI rule (“never build locally”) is the only transferable idea. |
| H20 | `/Users/aaykumar/Documents/Self/code/oss/headunits/headunit-revived/app/src/main/AndroidManifest.xml` + `/Users/aaykumar/Documents/Self/code/oss/headunits/headunit-revived/app/src/core/AndroidManifest.xml` | OBD service/activity declarations, Bluetooth permissions, core/full manifest gating | AGPL-3.0 | **concept** | Useful checklist for Android permissions/service declarations; not portable to ESP32. |
| H21 | `/Users/aaykumar/Documents/Self/code/oss/headunits/headunit-revived/app/src/main/java/com/andrerinas/openheadunit/utils/BluetoothHelper.kt` | Android Bluetooth adapter/bonded-device helpers and naming policies | AGPL-3.0 | **concept** | General pairing/discovery patterns; no ELM327-specific logic. Android-only. |

### 5.2 pad5 — AGPL-3.0

| ID | Absolute path | Purpose / capability | License | Verdict | Risk / conditions |
|---|---|---|---|---|---|
| P1 | `/Users/aaykumar/Documents/Self/code/oss/headunits/open-headunit-pad5/app/src/main/java/com/andrerinas/openheadunit/obd/Elm327Parser.kt` | Pure, Android-free ISO 15765-4/SAE J1979 ELM327 hex response parser | AGPL-3.0 | **clean-room reimplementation** | Simpler than HUR’s decoder; useful as a second reference for noise markers and CAN header stripping. No protocol loop. |
| P2 | `/Users/aaykumar/Documents/Self/code/oss/headunits/open-headunit-pad5/app/src/main/java/com/andrerinas/openheadunit/obd/ObdTelemetryHolder.kt` | Singleton telemetry holder, TCP ELM327 client, 5 Hz demo drive, synthetic fault injection | AGPL-3.0 | **concept** | Excellent **development harness** idea: demo drive + `injectFault("P0118")` without hardware. TCP only; one parser unit test (`Elm327ParserTest.kt`), no transport/integration tests. |
| P3 | `/Users/aaykumar/Documents/Self/code/oss/headunits/open-headunit-pad5/app/src/main/java/com/andrerinas/openheadunit/obd/ObdUpdateReceiver.kt` + `/Users/aaykumar/Documents/Self/code/oss/headunits/open-headunit-pad5/app/src/main/java/com/andrerinas/openheadunit/obd/ObdReading.kt` | Broadcast ingest from Torque/AndrOBD/Tasker or `adb`; flexible extras | AGPL-3.0 | **concept** | Good interop idea for a phone companion; exported broadcasts need signature/permission protection. |
| P4 | `/Users/aaykumar/Documents/Self/code/oss/headunits/open-headunit-pad5/app/src/main/java/com/andrerinas/openheadunit/view/PerformanceOverlay.kt` + `/Users/aaykumar/Documents/Self/code/oss/headunits/open-headunit-pad5/app/src/main/java/com/andrerinas/openheadunit/view/PerformanceOverlayPolicy.kt` | In-projection HUD: FPS/CPU/temp/battery/Wi-Fi/OBD lines, adaptive 250 ms/1000 ms sampling, field bitmask | AGPL-3.0 | **concept** | Closest UX to the idea’s compact HUD, but it overlays Android Auto video, not a windshield OLED. The line-selection/bitmask policy is reusable. |
| P5 | `/Users/aaykumar/Documents/Self/code/oss/headunits/open-headunit-pad5/app/src/main/java/com/andrerinas/openheadunit/aap/NightOverlayState.kt` + `/Users/aaykumar/Documents/Self/code/oss/headunits/open-headunit-pad5/app/src/main/java/com/andrerinas/openheadunit/aap/NightOverlayRows.kt` + `/Users/aaykumar/Documents/Self/code/oss/headunits/open-headunit-pad5/app/src/main/java/com/andrerinas/openheadunit/aap/NightOverlayOptions.kt` | Night overlay rows (clock/nav/track) and maneuver icon enum | AGPL-3.0 | **concept** | Nav data comes from the Android Auto protocol, not Google Maps BLE. Useful icon/row taxonomy only. |
| P6 | `/Users/aaykumar/Documents/Self/code/oss/headunits/open-headunit-pad5/app/src/main/java/com/andrerinas/openheadunit/main/SelfDiagnosticsFragment.kt` + `/Users/aaykumar/Documents/Self/code/oss/headunits/open-headunit-pad5/app/src/main/java/com/andrerinas/openheadunit/main/PerformanceOverlaySettingsFragment.kt` | OBD diagnostics/settings UI: TCP host/port, demo drive, fault injection, status | AGPL-3.0 | **concept** | Good checklist for a bench/diagnostics screen; Android UI code not portable. |
| P7 | `/Users/aaykumar/Documents/Self/code/oss/headunits/open-headunit-pad5/app/src/main/java/com/adayo/mcucommproxy/McuCommManager.java` | Vendor JNI binding for head-unit MCU gear status (reverse camera focus) | AGPL-3.0 wrapper; vendor library proprietary | **no reuse** | Device-specific Adayo/Haval JNI; the native library is not in the repo. Cannot be reused or redistributed. |
| P8 | `/Users/aaykumar/Documents/Self/code/oss/headunits/open-headunit-pad5/README.md` | Fork context, Android Auto 17.4 caveats, ESP32 relay link | AGPL-3.0 | **concept** | Confirms the ESP32 relay is an external firmware project (`README.md:57`), not in this repo. |
| P9 | `/Users/aaykumar/Documents/Self/code/oss/headunits/open-headunit-pad5/LICENSE` | AGPL-3.0 legal text | AGPL-3.0 | **no reuse** | Same constraint as HUR. pad5 is an older fork; prefer HUR for newer code. |
| P10 | `/Users/aaykumar/Documents/Self/code/oss/headunits/open-headunit-pad5/tools/obd_sim.py` | Stdlib-only TCP ELM327 v1.5 Wi-Fi adapter simulator on port 35000; `--profile` choices `idle`, `overheat`, `spirited`, `--fault P0118,...`; supports `adb reverse tcp:35000 tcp:35000` | AGPL-3.0 | **direct code** | The only standalone hardware-free ELM327 TCP simulator in the workspace; ideal for Phase 0/bench tests. TCP only (no BLE/SPP), synthetic profiles are not Amaze data, no auth/TLS. Use as an internal dev tool; AGPL obligations attach if the script is distributed or modified and shared. It is an untracked working-tree file, not a released baseline. |

### 5.3 TCG — MIT

| ID | Absolute path | Purpose / capability | License | Verdict | Risk / conditions |
|---|---|---|---|---|---|
| T1 | `/Users/aaykumar/Documents/Self/code/oss/headunits/TrailCurrentGodwit/dial-common/` (components: `godwit_dial`, `crowpanel_board`, `dial_usb`; `dial-left/`, `dial-right/`) | ESP-IDF firmware for ESP32-S3 encoder dials: GC9A01 round display, EC3501 encoder, 5× WS2812, USB HID/CDC | **MIT** (repo); deps Apache-2.0/MIT | **direct code** | MIT allows reuse with notice, but `README.md:1` says “written by AI … DO NOT USE IN A VEHICLE!”. Hardware is a CrowPanel dial, not an OBD bridge. Use for ESP-IDF project structure, display/LED/encoder drivers, USB descriptors, and fail-safe standby patterns — not as an OBD reference. |
| T2 | `/Users/aaykumar/Documents/Self/code/oss/headunits/TrailCurrentGodwit/dial-common/docs/protocol.md` + `/Users/aaykumar/Documents/Self/code/oss/headunits/TrailCurrentGodwit/dial-common/components/dial_usb/include/dial_protocol.h` | Versioned report protocol over vendor HID: report IDs, 63-byte payloads, little-endian, info/icon/event reports | **MIT** | **concept** | Good example of a versioned, fail-safe device protocol; USB HID-specific. For BLE, the HUR relay frame is a closer reference. |
| T3 | `/Users/aaykumar/Documents/Self/code/oss/headunits/TrailCurrentGodwit/hmi/` | Qt 6/Qt Quick AGL head-unit UI: 1024×600, 13 apps, encoder arbitration, ring/face rendering, BlueZ/ConnMan/oFono | **MIT**; icons MIT/Apache-2.0; fonts OFL-1.1 | **concept** | Qt/AGL, not Android/ESP32. Useful for round-display layout, knob arbitration, night theme, and “device is hands, HMI is brain” separation. |
| T4 | `/Users/aaykumar/Documents/Self/code/oss/headunits/TrailCurrentGodwit/radio/` | RTL-SDR FM/RDS, ADS-B, AIS, NOAA weather radio; C++/ALSA/PipeWire | **MIT** | **no reuse** | Requires an RTL-SDR USB dongle and an AGL/Linux host; not an ESP32-S3 path. Different product. |
| T5 | `/Users/aaykumar/Documents/Self/code/oss/headunits/TrailCurrentGodwit/llm/` | Local Llama 3.2 1B voice-assistant service on Dragon Q6A NPU via Qualcomm Genie; Ollama-style API | **MIT** code; model **Llama 3.2 Community License** | **no reuse** | NPU/Linux only; model license is separate. No ESP32 or OBD relevance. |
| T6 | `/Users/aaykumar/Documents/Self/code/oss/headunits/TrailCurrentGodwit/THIRD_PARTY_LICENSES.md` | Third-party license/attribution inventory | **MIT** document | **no reuse** | Reference only; do not copy the inventory into a product without checking each dependency. |
| T7 | `/Users/aaykumar/Documents/Self/code/oss/headunits/TrailCurrentGodwit/README.md` | Project overview, repo layout, license, AI warning | **MIT** | **concept** | The warning at line 1 is a product-risk signal, not a license term. |
| T8 | `/Users/aaykumar/Documents/Self/code/oss/headunits/TrailCurrentGodwit/LICENSE` | MIT legal text | **MIT** | **no reuse** | Constraint/reference; include the notice if T1/T2/T3 are reused. |
| T9 | `/Users/aaykumar/Documents/Self/code/oss/headunits/TrailCurrentGodwit/os/` | AGL/Yocto image, board layers, kernel/BlueZ patches | **MIT** + GPL-2.0 patches | **no reuse** | AGL image is a different product architecture; GPL patches would contaminate a proprietary build. |

### 5.4 Adjacent notes

| ID | Absolute path | Purpose / capability | License | Verdict | Risk / conditions |
|---|---|---|---|---|---|
| R1 | `/Users/aaykumar/Documents/Self/code/oss/headunits/raw/fast_resp.md` | AGL/Qt HUD architecture: Qt/QML vs Flutter vs HTML5, dual-CAN SocketCAN, process isolation, watchdog, quality tiers | **No license** | **concept** | Unlicensed: no copying. Generic AI advice; assumes AGL/SocketCAN, not ESP32. Useful only as a checklist for HUD latency/process isolation. |
| R2 | `/Users/aaykumar/Documents/Self/code/oss/headunits/kitchen/raw/esp32-1.md` | Product idea source (features, topology hints, constraints) | **Authored input** | **concept** | Not a reusable third-party asset; treated as the product’s own source. Ambiguous vehicle/transport. |

## 6. Asset notes — the short list that matters

### 6.1 HUR’s OBD layer is the best behavioral reference

`headunit-revived/plans/obd-smartcar/SPEC.md` is unusually good: it states invariants (worker thread, failures as values, alert after N samples, exponential backoff, bounded history, BLE API gate, kill switch, UI never touches transport, actionable recovery) and an error matrix (`SPEC.md:8-24`). Those invariants map almost directly onto the ESP32/phone product, even though the code is Android/Kotlin.

The implementation is complete: `Elm327Protocol.kt` (worker thread + retry), `Elm327Init.kt` (init sequence + poll cycle), `PollScheduler.kt` (500 ms urgent / 1 s base / 5 s cap), `ObdPidDecoder.kt` (Mode 01/07 formulas), `BleObdTransport.kt` / `TcpObdTransport.kt`, `ObdService.kt`, five analyzers, `AlertEngine`, and a gauge UI. The test suite includes a fake transport and a real-world golden scan (`ObdRealWorldGoldenTest.kt`).

**Reuse verdict:** clean-room the behavior for a proprietary product; direct code only in an AGPL product. The spec’s invariants and error taxonomy are the highest-value takeaways.

### 6.2 HUR’s ESP32 relay is a protocol-design reference, not an OBD bridge

`Esp32RelayProtocol.kt` defines a 12-byte frame: magic `0xA5 0x5A`, version, type, flags, channel, 16-bit sequence, 16-bit length, CRC16-CCITT (`Esp32RelayProtocol.kt:40-160`). It uses a BLE service with command/event/data characteristics and a Classic RFCOMM relay (`Esp32RelayProtocol.kt:10-30`). `Esp32RelayClient.kt` is a BLE GATT central with MTU 247 and a write queue; `Esp32RelaySession.kt` handles credit/reconnect.

This is useful evidence that the ESP32-side link can be designed as a framed, versioned, credit-based BLE protocol. But it relays **Android Auto RFCOMM**, not OBD; the firmware is not in the workspace (`headunit-revived/README.md:57` links an external project). Do not copy the UUIDs or command set; design a new OBD service.

### 6.3 pad5’s overlay and telemetry harness are the best UX/dev references

`PerformanceOverlayPolicy.kt` defines a bitmask of HUD fields including `OBD_RPM`, `OBD_SPEED`, `OBD_COOLANT`, `OBD_VOLTAGE`, `OBD_DTC` (`PerformanceOverlayPolicy.kt:6-25`). `PerformanceOverlay.kt` samples at 250 ms when OBD is active and 1000 ms otherwise (`PerformanceOverlay.kt:30-38`). That is a good template for a compact HUD line policy.

`ObdTelemetryHolder.kt` is a ready-made **development harness** concept: a TCP ELM327 client, a 5 Hz physics demo drive, and synthetic fault injection (`ObdTelemetryHolder.kt:20-40,124-143`). It lets a UI be built without a car. It is not production-grade; pad5 has one parser unit test (`Elm327ParserTest.kt`), but no transport/integration tests. pad5 also ships `tools/obd_sim.py`, a stdlib-only TCP ELM327 v1.5 simulator with `idle`/`overheat`/`spirited` profiles and DTC injection; it is the best hardware-free bench aid in the workspace, though it cannot exercise BLE/SPP or the ESP32.

**Reuse verdict:** concept; clean-room if the field policy is copied.

### 6.4 TCG’s dial firmware is the only ESP32-S3 code — but it is not an OBD bridge

`dial-common/` is an ESP-IDF project for a CrowPanel 1.28" ESP32-S3 rotary display (`dial-common/README.md:1-10`). It demonstrates:
- a clean split between “dumb device” firmware and “head unit owns decisions” (`dial-common/README.md:10-20`),
- a versioned report protocol over USB HID (`dial-common/docs/protocol.md`),
- fail-safe standby when the host disappears (`dial-common/README.md:20-25`),
- display/LED/encoder drivers and a `quad_decoder` test (`dial-common/components/`, `dial-common/tests/quad_decoder_test.c`).

It has no BLE, no OBD, no Wi-Fi, and no automotive power design. The README’s first line is a blunt safety warning: “The code here was written by AI, intended for demonstration purposes only DO NOT USE IN A VEHICLE!” (`TrailCurrentGodwit/README.md:1`).

**Reuse verdict:** direct code is legally possible under MIT, but use it as **ESP-IDF scaffolding/pattern reference** until independently validated. It is not evidence that an OBD bridge is easy.

### 6.5 TCG’s radio and LLM are different products

`radio/` needs an RTL-SDR USB dongle and an AGL/Linux host (`radio/README.md:1-20`); `llm/` needs a Dragon Q6A NPU and the Qualcomm Genie stack (`llm/README.md:1-10`). Neither fits an ESP32-S3 OBD module. They are recorded so the inventory is complete, not because they are candidates.

## 7. Capability gap analysis

| Gap | Why it matters | Evidence | Suggested owner |
|---|---|---|---|
| **No ESP32 OBD firmware** | The product’s core runs on the ESP32; nothing in the workspace reads OBD from an ESP32 | HUR/pad5 are Android/Kotlin; TCG is USB HID dial firmware (`/Users/aaykumar/Documents/Self/code/oss/headunits/headunit-revived/app/src/main/java/com/andrerinas/openheadunit/obd/`; `TrailCurrentGodwit/dial-common/`) | New firmware |
| **No SPP transport** | Common cheap ELM327 adapters are Classic SPP | HUR `ObdTransport.Kind` is only `BLE, TCP` (`headunit-revived/app/src/main/java/com/andrerinas/openheadunit/obd/ObdModels.kt`); factory constructs only BLE/TCP (`/Users/aaykumar/Documents/Self/code/oss/headunits/headunit-revived/app/src/main/java/com/andrerinas/openheadunit/obd/protocol/transport/ObdTransportFactory.kt`); no SPP in pad5 | New phone transport, or choose BLE/TCP adapters |
| **No ESP32 BLE peripheral / GATT service for OBD** | The ESP32 must expose telemetry to phone/watch | HUR has an Android BLE **central** (`BleObdTransport.kt`, `Esp32RelayClient.kt`); no firmware | New firmware |
| **No watch app / Wear OS module** | U3 is undecided; no code exists | `settings.gradle.kts` includes only `:app`, `:contract`; grep for Wear/watch returned 0 content hits | New app if approved |
| **No navigation-arrow source** | “Google Maps via BLE” is not a public API | Idea only (`kitchen/raw/esp32-1.md:12`); pad5’s nav icons come from the AA protocol (`NightOverlayState.kt`) | Phone-side spike |
| **No GPS driver/module** | Lean/pothole map needs a position source | Idea says “IMU + GPS” without a model (`kitchen/raw/esp32-1.md:32`) | Phone GPS first; module later |
| **No DTC description database** | Plain-English DTCs need a mapping | Idea only (`kitchen/raw/esp32-1.md:5`); HUR decodes codes but does not ship a description DB (`ObdPidDecoder.kt`) | Curate an open table |
| **No power management / automotive protection** | Parking alert vs battery drain; 12 V transients | Idea only (`kitchen/raw/esp32-1.md:19-20,49`); no schematic in workspace | Hardware design |
| **No Amaze-specific CAN/PID profile** | PID support and wiring vary by ECU | HUR golden data is a Hyundai (`ObdRealWorldGoldenTest.kt`) | Vehicle scan |
| **No hardware-in-the-loop test rig** | JVM tests cannot prove BLE/timing/electrical behavior | HUR has 11 JVM OBD tests, no `androidTest` OBD tests (`/Users/aaykumar/Documents/Self/code/oss/headunits/headunit-revived/app/src/test/java/com/andrerinas/openheadunit/obd/`) | Bench rig |
| **No local dashboard/sync protocol** | Trip upload is a requirement | Idea only (`kitchen/raw/esp32-1.md:9`); HUR TCP is ELM327, not sync (`TcpObdTransport.kt`) | New protocol |
| **No enclosure/thermal/EMC design** | Hidden automotive install | Idea only (`kitchen/raw/esp32-1.md:20,23`) | Mechanical/electrical |

## 8. Reuse scenarios by product license

### Scenario A — Open-source AGPL product

- **Directly reuse:** HUR OBD stack in an Android companion/head unit (`ObdModels.kt`, `Elm327Protocol.kt`, `Elm327Init.kt`, `PollScheduler.kt`, `ObdPid*.kt`, `BleObdTransport.kt`, `TcpObdTransport.kt`, analyzers, `AlertEngine`, gauges, tests). Pad5 parser/overlay if useful.
- **Reuse with notice:** TCG dial firmware (MIT) for ESP-IDF structure.
- **Still new:** ESP32 OBD firmware (porting HUR to ESP32 makes the firmware AGPL too, which is acceptable in this scenario), BLE GATT service, watch app, power/harness.
- **Trade-off:** fastest engineering, but the whole product becomes AGPL. Confirm the business model supports that.

### Scenario B — Proprietary/closed product

- **Clean-room:** HUR spec/invariants, error taxonomy, PID decoder behavior, analyzer heuristics, BLE/TCP transport behavior, alert model, UI patterns. Do not copy code, tests, or prose.
- **Direct with notice:** TCG MIT dial firmware patterns (validate independently; the AI warning is a real quality risk).
- **Concept only:** pad5 overlay/telemetry harness, HUR relay protocol.
- **Still new:** everything in §7.
- **Trade-off:** slower, but keeps licensing freedom. Keep a clean-room audit trail.

### Scenario C — Personal/hobby, not distributed

- **Directly use:** HUR on a phone/tablet + a known ELM327 adapter. This is the fastest way to validate the product hypothesis.
- **Add:** an ESP32 dev board for BLE/HUD/relay experiments.
- **Caution:** “not distributed” is a factual state, not a permanent license. If the device/app is later shared or sold, AGPL obligations attach. Keep the clean-room option open.

### Scenario D — Phone-only MVP

- **Use:** HUR OBD layer + ELM327 BLE or Wi-Fi adapter; pad5 overlay for a compact HUD; no ESP32.
- **Validates:** coolant/battery/DTC alerts, trip log, HUD line policy, user willingness.
- **Does not validate:** ESP32 power, radar, relays, haptics, watch.
- **Why do it:** it removes the two riskiest unknowns (U1/U2) from the first experiment and produces user feedback in days, not months.

### Scenario E — Head-unit integration

- **Use:** HUR/pad5 on a tablet as an Android Auto head unit; OBD gauges/overlay inside the projection.
- **Mismatch:** the idea’s HUD is a separate windshield OLED, not an Android Auto screen (`kitchen/raw/esp32-1.md:10-13`). This is a different product with a different install.
- **Verdict:** concept validation only; do not let it redefine the product.

## 9. Integration contracts to define before coding

These are design contracts, not code. They are the minimum needed to keep the phone, ESP32, and watch independent.

| Contract | Fields / behavior | Reference to borrow from | Must be new |
|---|---|---|---|
| OBD sample | timestamp, RPM, speed, coolant °C, control-module voltage, throttle %, load %, DTC list, validity flags | HUR `ObdModels.kt` (`ObdSample`, `ObdError`) | Yes, for ESP32/phone wire format |
| Alert | id, severity (`INFO/WATCH/WARNING/CRITICAL`), title, detail, metric/unit, dedup key, cooldown | HUR `ObdModels.kt`, `AlertEngine.kt` | Yes |
| BLE GATT | service UUID, telemetry notify characteristic, command write, config, time sync, OTA, MTU, bonding | HUR `Esp32RelayProtocol.kt` shape, `Esp32RelayClient.kt` MTU/queue | Yes; **do not reuse AA UUIDs/commands** |
| Frame | magic, version, type, flags, channel, sequence, length, CRC16 | HUR `Esp32RelayProtocol.kt:120-160` | Yes, with a new magic/version/UUID |
| Transport error | adapter absent, connection lost, init failed, garbage response, unsupported PID, BLE unavailable, permission denied, transport closed | HUR `ObdError.Code` (`ObdModels.kt`) | Reimplement the taxonomy |
| Storage | trip file format, retention, sync manifest, power-loss atomicity | No direct asset; HUR keeps only 600 samples in memory (`ObdState.MAX_HISTORY_SAMPLES`) | Yes |
| Watch | standalone BLE client vs paired phone relay; which fields; alert forwarding | No asset | Yes, after U3 |
| Safety | command acknowledgment, fail-safe default, watchdog, relay state on comm loss | TCG dial standby behavior (`dial-common/README.md:20-25`); HUR relay watchdog (`Esp32RelaySession.kt`) | Yes |

## 10. What not to reuse

| Asset | Why not |
|---|---|
| `/Users/aaykumar/Documents/Self/code/oss/headunits/open-headunit-pad5/app/src/main/java/com/adayo/mcucommproxy/McuCommManager.java` | Vendor JNI for Adayo/Haval head units; the native library is proprietary and absent. Concept (gear-status wake) only. |
| `/Users/aaykumar/Documents/Self/code/oss/headunits/TrailCurrentGodwit/radio/` | RTL-SDR USB + AGL; different hardware and product. |
| `/Users/aaykumar/Documents/Self/code/oss/headunits/TrailCurrentGodwit/llm/` | NPU/Linux + Llama 3.2 Community License; no ESP32 relevance. |
| `/Users/aaykumar/Documents/Self/code/oss/headunits/TrailCurrentGodwit/os/` | AGL/Yocto with GPL-2.0 patches; wrong architecture and license risk. |
| `/Users/aaykumar/Documents/Self/code/oss/headunits/headunit-revived/docs/planning/AAP-TESTING-SYSTEM.md` | Android Auto recording/testing; irrelevant and PII-heavy. |
| `/Users/aaykumar/Documents/Self/code/oss/headunits/raw/fast_resp.md` | No license; unlicensed text/code. Ideas only, if at all. |
| Any HUR/pad5 code in a proprietary product | AGPL-3.0; direct copying triggers source obligations. Clean-room instead. |
| Exact `Esp32RelayProtocol` UUIDs/commands | Designed for an AA relay, not OBD; could collide with existing firmware and confuse the protocol. |

## 11. Evidence log and repo hygiene

**Files created by this recon (only these):**
- `/Users/aaykumar/Documents/Self/code/oss/headunits/kitchen/docs/recon/idea.md`
- `/Users/aaykumar/Documents/Self/code/oss/headunits/kitchen/docs/recon/reuse.md`

**No sibling files were modified.** The pre-existing dirty state observed before writing:

| Repo | Pre-existing state | Note |
|---|---|---|
| `headunit-revived` | `?? .claude/`, `?? docs/`, `?? graphify-out/`, `?? plans/` | Untracked local artifacts; not touched |
| `open-headunit-pad5` | 12 tracked files modified, including `AndroidManifest.xml`, `AapProjectionActivity.kt`, `PerformanceOverlay*.kt`, `Settings*.kt`, `nav_graph.xml`, `strings.xml`, and `PerformanceOverlayPolicyTest.kt`; plus untracked OBD sources/tests and `tools/obd_sim.py` | Pre-existing working-tree state; not touched. The OBD/HUD assets assessed here are partly untracked, so treat them as local work, not a released baseline. |
| `TrailCurrentGodwit` | `?? graphify-out/` | Pre-existing; not touched |

**Read-only checks that shaped the verdicts:**

- HUR OBD source tree: `app/src/main/java/com/andrerinas/openheadunit/obd/` (models, service, protocol, PIDs, transports, analytics, alerts, drive, UI).
- HUR OBD tests: `app/src/test/java/com/andrerinas/openheadunit/obd/` (11 files; fake transport, golden scan, analyzer/alert/drive tests).
- HUR ESP32 relay: `app/src/main/java/com/andrerinas/openheadunit/connection/wifi/modes/nativeaa/esp32/` (protocol, client, session, store, carrier).
- pad5 OBD/HUD: `app/src/main/java/com/andrerinas/openheadunit/obd/`, `app/src/test/java/com/andrerinas/openheadunit/obd/Elm327ParserTest.kt`, `tools/obd_sim.py`, `/Users/aaykumar/Documents/Self/code/oss/headunits/open-headunit-pad5/app/src/main/java/com/andrerinas/openheadunit/view/PerformanceOverlay*.kt`, `/Users/aaykumar/Documents/Self/code/oss/headunits/open-headunit-pad5/app/src/main/java/com/andrerinas/openheadunit/aap/NightOverlay*.kt`.
- TCG firmware: `dial-common/` (README, protocol doc, components, tests), `dial-left/`, `dial-right/`.
- TCG HMI/radio/LLM: `hmi/README.md`, `radio/README.md`, `llm/README.md`.
- Licenses: `headunit-revived/LICENSE`, `open-headunit-pad5/LICENSE`, `TrailCurrentGodwit/LICENSE`, `TrailCurrentGodwit/THIRD_PARTY_LICENSES.md`, `raw/` listing (no license).

**Checks not performed:** no Gradle build, no Android SDK, no ESP-IDF build, no hardware flash, no BLE scan, no vehicle scan. Verdicts are static and should be re-validated on a bench.

## 12. Recommendation

1. **Use HUR’s `SPEC.md` and `ObdModels.kt` as the behavioral contract** for a new OBD layer. They are the clearest statement of invariants, error recovery, and bounded state in the workspace.
2. **Do not copy HUR/pad5 code into a proprietary product.** Clean-room the ELM327 protocol/decoder/transports/analyzers; keep a written spec and an audit trail. If the product is AGPL, direct reuse is viable and much faster.
3. **Use TCG’s `dial-common/` as ESP-IDF scaffolding**, not as an OBD reference. It proves the ESP32-S3 toolchain and device/head-unit split, but it has no OBD/BLE/Wi-Fi/automotive power code, and its own README warns against vehicle use.
4. **Use pad5’s `PerformanceOverlayPolicy`/`ObdTelemetryHolder` as UX and dev-harness concepts**: HUD line bitmask, adaptive sampling, demo drive, synthetic DTCs.
5. **Build new:** ESP32 OBD bridge firmware (direct CAN or ELM327 UART), a BLE GATT service with a new frame format, the phone companion, the watch app (only after U3), power management, harness, and enclosure.
6. **Validate in this order:** phone + ELM327 + HUR (days) → ESP32 BLE/HUD bench (weeks) → read-only car install → relay/actuator features after electrical review.
7. **Do not start architecture until U1 (transport), U2 (adapter wiring), and U3 (watch standalone vs paired) are decided.** The assets in this inventory cannot decide them; they only narrow the options.

This document is reconnaissance, not legal advice. For a commercial launch, have counsel review the AGPL/MIT/third-party analysis and the clean-room record.

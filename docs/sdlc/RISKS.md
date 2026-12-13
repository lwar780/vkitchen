# VKitchen — Risk Register

**Status:** pre-alpha. Risks are planning judgments; no risk has been retired by testing.
**Sources:** `docs/recon/idea.md` §11, `docs/recon/reuse.md` §3/§7, `docs/recon/toolchain.md`, product-line decisions.
**Scoring:** Likelihood (L) and Impact (I) are High/Medium/Low. Score = combined severity used for ordering, not arithmetic.

---

## 1. Risk process

- Reviewed at every phase gate (PLAN §2) and before any vehicle connection.
- Every High risk needs an owner, a mitigation in progress, and a trigger that would escalate it.
- A risk that becomes an incident (electrical damage, false critical alert, data loss, license breach) stops the phase and updates this register.
- **Safety risks are never accepted silently.** A read-only, bench-first posture is the default mitigation for all vehicle-facing work.

### 1.1 Risk appetite

| Area | Appetite |
|---|---|
| Vehicle electrical safety | Zero tolerance for unverified connections; bench first, fused/protected, no transmission |
| False critical alerts | Very low; silence is a product promise |
| License contamination | Zero; clean-room or no reuse |
| Privacy | Zero cloud by default; local-only |
| Hardware cost/schedule | Tolerant; docs and demo come first |
| Feature scope | Low; v1 is intentionally narrow |

---

## 2. Top risks

| ID | Risk | L | I | One-line mitigation |
|---|---|---|---|---|
| R-01 | Transport ambiguity (ELM327 vs direct CAN, BLE vs TCP/SPP) | High | High | Transport abstraction; bench spike before hardware; ADR-0002 |
| R-02 | Electrical damage to car/module | Medium | High | Listen-only, fused/protected, bench only, no actuation in v1 |
| R-03 | AGPL contamination from HUR/pad5 | Medium | High | Clean-room process, no code/test/prose copy, audit trail |
| R-04 | ELM327 clone quirks and adapter variance | High | Medium | Typed errors, re-init, adapter table, multi-adapter bench |
| R-05 | False alerts cause distraction | High | Medium | Debounce, hysteresis, cooldown, field diary gate |
| R-06 | Watch standalone battery/pairing cost | Medium | Medium | Low-rate profile, battery gate, relay reconsidered later |
| R-07 | Head-unit constraints (API 26, no GMS, unknown unit) | High | Medium | Honor Pad 5 + actual unit matrix; no GMS APIs; ambient-only UI |
| R-08 | No local device/emulator; hardware not testable locally | High | Medium | GitHub CI + physical bench matrix; demo-first |
| R-09 | Safety/regulatory overreach (HUD, camera alerts, OBD claims) | Medium | High | Read-only, no ADAS claims, legal review before phase 2 |
| R-10 | Target-37 local-network change for TCP ELM327 | Low | Medium | Target 36 works with INTERNET; handle target-37 permission on migration |
| R-11 | BLE permission split (API 26 vs 31+) breaks scanning | High | Medium | Permission matrix tests on both devices; in-context requests |
| R-12 | Rider sensor calibration drifts / install is unreliable | High | Medium | Calibration flow, reference-probe bench, honest nulls |
| R-13 | Product-line scope creep or engine fork | Medium | High | ADR-0003 configuration rule; architecture test; no duplicate classes |
| R-14 | DTC catalog licensing/quality | Medium | Medium | Curated open table; unknown-code fallback; license check |
| R-15 | CI green hides hardware failure | High | Medium | Bench checklists + field diary as release gates; never claim otherwise |
| R-16 | Data loss/corruption of trips | Low | Medium | Append-only journal, atomic finalise, recovery test |
| R-17 | Unverified toolchain pins (AGP/Kotlin/Compose BOM) | Medium | Medium | First CI PR validates; pin changes isolated |
| R-18 | VK1 UUID collision / protocol confusion with other devices | Low | Medium | Distinct UUIDs/magic/version; collision scan; no HUR UUIDs |
| R-19 | Direct CAN implementation disturbs the bus | Low | High | Listen-only/ACK-off, never transmit, scope + simulator, safety review |
| R-20 | Privacy exposure via trips/location | Low | High | Local-only storage, no location permission, user-initiated export |
| R-21 | Watch rotary-only interaction excludes some users | Medium | Medium | Touch/swipe/tap parity; no bezel-only action; ADR-0005 tests |
| R-22 | Rider resource gates fail (size/startup/battery) | Medium | Medium | Dependency review, CI size check, measured baselines |
| R-23 | Contract/docs drift from `CORE_API` | High | Medium | CORE_API is authoritative; same-PR doc updates; G0 check |
| R-24 | Third-party OBD/DTC/BLE dependency licensing | Medium | High | Clean-room parser; reference-only libs; license review |

---

## 3. Detailed register

### R-01 — Transport ambiguity

- **Evidence:** The source says "CAN transceiver" but never names ELM327; HUR supports only BLE/TCP; no SPP or direct-CAN code exists (`kitchen/raw/esp32-1.md:2`; `docs/recon/idea.md` §10.1/U1–U2; `docs/recon/reuse.md` §7).
- **Why it matters:** Wrong choice rewrites firmware, harness, enclosure and safety case.
- **Mitigation:** `TelemetrySource`/`ElmTransport` abstraction; BLE/TCP first, SPP fallback, direct CAN behind the same contract; bench spike with the exact adapter before any harness; record the decision in ADR-0002.
- **Trigger:** Bench latency/reliability data shows ELM327 cannot meet guardian timing, or direct CAN bench passes.
- **Owner:** engineering.

### R-02 — Electrical damage to car or module

- **Evidence:** The note promises read-only/no interference but gives no protection, fusing, termination or isolation (`kitchen/raw/esp32-1.md:2`; `docs/recon/idea.md` §8.1–§8.2, §10.3).
- **Mitigation:** No actuation in v1; bench-only first; fused, reverse-polarity/load-dump protected supply; listen-only for CAN; never switch compressor high current; second person for first vehicle test; runbook checklists.
- **Trigger:** Any unexplained electrical symptom; stop and inspect.
- **Owner:** hardware/engineering.

### R-03 — AGPL contamination

- **Evidence:** HUR and pad5 are AGPL-3.0; porting or copying tests/prose is still reuse (`docs/recon/reuse.md` §3.1–§3.2).
- **Mitigation:** Clean-room from public standards; concepts only; no HUR/pad5 code, golden data or prose; record who read what; dependency allow-list; legal review before distribution; no LICENSE file until the license decision.
- **Trigger:** Any proposed copy from an AGPL repo.
- **Owner:** owner/legal reviewer.

### R-04 — ELM327 clone quirks

- **Evidence:** HUR's error taxonomy exists because adapters fail in varied ways; clone stability is a recon risk (`docs/recon/idea.md` §11; `docs/recon/reuse.md` H3).
- **Mitigation:** Serialized queries, typed errors, re-init after 3 timeouts, adapter identity log, capability cache, multi-adapter bench, no silent fallback.
- **Trigger:** Reconnect < 90% on bench/field.
- **Owner:** engineering.

### R-05 — False alerts / distraction

- **Evidence:** Recon rates false alerts High/Medium and requires hysteresis/validation (`docs/recon/idea.md` §11; PRD P1).
- **Mitigation:** 3-sample debounce, hysteresis, cooldown, dedupe, stale-data suppression, "silence on normal drive" test, 2-week diary gate.
- **Trigger:** Any false critical alert in the diary.
- **Owner:** product.

### R-06 — Watch standalone battery/pairing

- **Evidence:** No watch exists in the recon; standalone implies its own BLE link, pairing and battery budget (`docs/recon/idea.md` §10.1/U3).
- **Mitigation:** Standalone v1 with 2 Hz cap, screen-off pause, last-adapter only, battery gate W-05, relay/tile deferred to phase 2; adapter single-central conflict shows Degraded instead of fighting.
- **Trigger:** Battery > 8%/h or pairing failures > 1/week.
- **Owner:** engineering.

### R-07 — Head-unit constraints

- **Evidence:** Target unit version unknown; no Play-services guarantee; API 26 floor; ambient-only design (product direction).
- **Mitigation:** No GMS APIs, no dynamic colour/blur; Honor Pad 5 (API 26) plus actual unit matrix; 3-field ambient UI; drive lockout; night palette; no text entry.
- **Trigger:** Crash or unreadable UI on the actual unit.
- **Owner:** engineering.

### R-08 — No local device/emulator

- **Evidence:** `ANDROID_HOME` broken, no adb, no device, no emulator/AVD (`docs/recon/toolchain.md` B1–B5).
- **Mitigation:** ADR-0004 simulation-first; GitHub CI; install CI APKs on physical matrix; bench owner runs device checks; no claim of hardware validation until then.
- **Trigger:** A change cannot be validated in demo or on any available device.
- **Owner:** engineering.

### R-09 — Safety/regulatory overreach

- **Evidence:** HUD, camera alerts and OBD access are jurisdiction-sensitive; blind-spot/impact are not ADAS (`docs/recon/idea.md` §8.6, §11).
- **Mitigation:** Read-only, no ADAS/safety claims, no HUD in MVP, legal review before HUD/camera/voice, visible disclaimer.
- **Trigger:** Any marketing or UI implying certified safety.
- **Owner:** product/legal.

### R-10 — Android 16 local-network behaviour

- **Evidence:** At target 36, TCP works with `INTERNET`; `ACCESS_LOCAL_NETWORK` matters only when targeting 37. The current manifest declares `INTERNET` and no target-37 permission.
- **Mitigation:** Keep target 36 for now; before raising targetSdk to 37, add/verify the local-network permission and a denial state; keep BLE/demo fallback.
- **Trigger:** A target-37 migration is proposed.
- **Owner:** engineering.

### R-11 — BLE permission split

- **Evidence:** API 26 requires location for scan; API 31+ uses nearby-devices; API 33+ notifications; API 34+ FGS type (ARCHITECTURE §8).
- **Mitigation:** Permission matrix tests on Honor Pad 5 and API 36 phone; in-context requests; denial is a state; no background location.
- **Trigger:** Scan fails or permission loop on a target device.
- **Owner:** engineering.

### R-12 — Rider sensor calibration/install

- **Evidence:** No sensor kit exists; recon has no pinout/calibration; bike has no ECU (`kitchen/raw/esp32-1.md:21`; `docs/recon/idea.md` §10.3).
- **Mitigation:** Wheel circumference/IMU/divider calibration; reference-probe bench; honest nulls/missing-data handling; removable, fused install; runbook; no safety claims.
- **Trigger:** Speed error > 2%, lean drift > 2°, temp offset unstable.
- **Owner:** hardware/engineering.

### R-13 — Product-line scope creep/fork

- **Evidence:** Two lines and three surfaces invite duplication; "Go-like" could be misread as a hardware fork (ADR-0003).
- **Mitigation:** One `:core`; typed `ProductLineConfig`; architecture test against duplicate engine classes; no low-RAM flags; Rider gates measured, not asserted.
- **Trigger:** A line-specific parser/health/trip implementation appears.
- **Owner:** engineering.

### R-14 — DTC catalog licensing/quality

- **Evidence:** Recon U10: no DTC database; proprietary datasets may restrict redistribution; HUR decodes but ships no descriptions (`docs/recon/idea.md` §10.2; `docs/recon/reuse.md` §7).
- **Mitigation:** Small curated open table; cite source; unknown codes render raw with "no entry"; license check before bundling.
- **Trigger:** Catalog entry cannot be redistributed or is wrong/unsafe.
- **Owner:** product.

### R-15 — CI green hides hardware failure

- **Evidence:** CI has no emulator/BLE/hardware; ADR-0004 consequences.
- **Mitigation:** Bench checklist and field diary are release gates; artifacts installed on every target; explicit "not run" language in docs.
- **Trigger:** A release gate is marked passed with only CI evidence.
- **Owner:** owner.

### R-16 — Trip data loss/corruption

- **Evidence:** Trips are the receipt/timeline foundation; power loss in a car is normal.
- **Mitigation:** Append-only journal, atomic finalise, schema version, recovery tests, bounded retention.
- **Trigger:** Any corrupt or duplicate receipt.
- **Owner:** engineering.

### R-17 — Unverified toolchain pins

- **Evidence:** The first CI run failed because Compose BOM 2026.12.00 / Wear Compose 1.7.2 require compileSdk 37 + AGP 9; pins were corrected to Compose BOM 2026.06.01 and Wear Compose 1.6.2 for compileSdk 36 / AGP 8.13.2. A green run on the corrected pins is recorded on `main`.
- **Mitigation:** Keep pins in the version catalog, isolate future upgrades, and require a green CI run before claiming compatibility; do not combine a BOM upgrade with feature work.
- **Trigger:** Dependency resolution, compile or lint failure on the corrected pins.
- **Owner:** engineering.

### R-18 — VK1 UUID collision/protocol confusion

- **Evidence:** HUR relay UUIDs are project-specific and must not be reused (`docs/recon/reuse.md` §6.2, §10); VK1 UUIDs are provisional.
- **Mitigation:** Distinct service UUID, `VK1` magic + version + checksum, collision scan, no HUR UUIDs, version negotiation.
- **Trigger:** Another device advertises the same service or a version mismatch loop.
- **Owner:** engineering.

### R-19 — Direct CAN disturbs the bus

- **Evidence:** A faulty node that ACKs/transmits can disturb the bus; the promise is no interference (`docs/recon/idea.md` §8.1; `kitchen/raw/esp32-1.md:2`).
- **Mitigation:** Phase 2 only; listen-only/ACK-disabled; never transmit; fused/protected; scope verification; simulator first; safety review.
- **Trigger:** Any transmit path or ACK enabled.
- **Owner:** hardware/engineering.

### R-20 — Privacy exposure

- **Evidence:** Trips reveal location/time; recon flags retention/consent (`docs/recon/idea.md` §8.6).
- **Mitigation:** Local-only, no account/upload, no location permission, bounded retention, user-initiated export in phase 2.
- **Trigger:** Any network call with trip data.
- **Owner:** product.

### R-21 — Rotary-only interaction excludes users

- **Evidence:** Bezel exists on Watch 4 Classic only; other Wear devices lack it (ADR-0005).
- **Mitigation:** Rotary + swipe + tap parity; no critical action bezel-only; content descriptions; no colour-only alerts; no-bezel tests.
- **Trigger:** A flow reachable only by bezel.
- **Owner:** design/engineering.

### R-22 — Rider resource gates fail

- **Evidence:** Rider must be lighter; shared dependencies can leak in (ADR-0003).
- **Mitigation:** Dependency review, CI APK size check, startup/battery measurement in phase 4; trim features, not fork.
- **Trigger:** APK > 8 MB debug or cold start > 1.5 s `[PROVISIONAL]`.
- **Owner:** engineering.

### R-24 — Third-party OBD/DTC/dependency licensing

- **Evidence:** `obd-java-api` 1.0 is Apache-2.0 but archived/2017 and blocking-stream shaped; AndroidOBD 1.9.0 is minSdk 28 with license ambiguity; OBDex is CC0 data/MIT code; Nordic BLE is BSD-3.
- **Impact:** License contamination, stale code, or a dependency that forces a higher minSdk.
- **Mitigation:** Thin clean-room parser; obd-java-api reference-only; reject AndroidOBD; OBDex compact subset only after review; Nordic BLE with notice; no GPL/NC fixtures.
- **Trigger:** Any proposal to add an OBD/DTC library.
- **Owner:** engineering/legal reviewer.

### R-23 — Contract/documentation drift

- **Evidence:** The repo gained Gradle modules and a frozen `CORE_API.md` while product docs were being written; an early docs draft used different module names, CI commands and VK1 format.
- **Impact:** Contributors implement against stale docs; tests assert the wrong signatures; two wire formats appear.
- **Mitigation:** `CORE_API.md` is the single authority; docs link to it and must be updated in the same PR as a contract change; the docs baseline check (PLAN G0) verifies module names, CI command, VK1 format and app IDs; ADR-0006 records the VK1 amendment.
- **Trigger:** Any doc/API mismatch or a second parser implementation.
- **Owner:** engineering.

---

## 4. Watchlist (not yet risks)

| Item | Why watched |
|---|---|
| Vehicle profile portability between phones | Could force export/import earlier than phase 2 |
| Wear OS Data Layer relay | Would change watch ownership; needs an ADR |
| iOS demand | ADR-0001 trigger |
| Fuel price source | Local input vs bundled data; licensing/privacy |
| GPS odometer on Rider | Battery and privacy cost |
| Legal status of windshield HUD in Delhi | Could remove a phase-2 feature |

---

## 5. Open safety questions

1. What is the actual OBD-II pinout/protocol on the 2016 Amaze? (recon assumption, `docs/recon/idea.md` §10.3)
2. Can the ESP32-S3 TWAI peripheral be proven listen-only on the bench?
3. What is the quiescent-current budget for any always-on parking feature? (deferred)
4. Does the bike's ignition/charging system tolerate the sensor-kit load?
5. Which head-unit panel and night luminance are safe at distance?

These must be answered before the corresponding hardware work, not after.

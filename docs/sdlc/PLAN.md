# VKitchen — SDLC Plan

**Status:** pre-alpha. This plan defines how work will be done; no phase is complete.
**Scope:** VKitchen Core, Auto, Rider.
**Related:** [TEST_PLAN](TEST_PLAN.md), [RISKS](RISKS.md), [PRD](../product/PRD.md), [ARCHITECTURE](../architecture/ARCHITECTURE.md), [ADRs](../adr/).

---

## 1. Operating model

- **Docs are the source of truth until code exists.** A change in behavior updates the PRD/ARCHITECTURE/ADR first or in the same PR.
- **No local build requirement.** CI on GitHub-hosted runners is the acceptance environment ([ADR-0004](../adr/0004-simulation-first-github-actions.md)). Local builds are allowed but never evidence.
- **Simulation before hardware.** Every feature is demoable before it is bench-tested.
- **One engine, two lines.** No fork, no duplicate telemetry/health/trip code ([ADR-0003](../adr/0003-shared-core-surface-ui.md)).
- **Read-only until an explicit ADR says otherwise.** No write/clear/actuation command in v1.
- **Clean-room.** No AGPL code, prose, tests or golden data copied. Concepts only, with a record of what was read (`docs/recon/reuse.md` §3.2).
- **No claims without evidence.** Docs say "planned", "not run", "provisional" until a CI run, bench check or field diary entry exists.

---

## 2. Phases, deliverables, gates

Dates are deliberately omitted. A phase ends when its gate evidence exists, not when a calendar says so.

### Phase 0 — Documentation, contracts and module scaffold (current)

**Deliverables**

- README, PRD, BACKLOG, ARCHITECTURE, ADR-0001..0006, PLAN, TEST_PLAN, RISKS.
- Runbooks: ESP32 bridge, ESP32 sensor kit, watch install.
- Frozen v0.1 contract: `docs/architecture/CORE_API.md` (`VehicleSnapshot`, `ConnectionStatus`, `ElmTransport`/`Elm327Client`, `TelemetrySource`, `VehicleConnection`, `VehicleUiState`, domain records).
- Module scaffold: `:core` (Kotlin/JVM), `:data` (Android library), `:ui` (Compose library), `:app-phone`/`:app-wear`/`:app-headunit` (applications, `vehicle` flavors), version catalog, wrapper.
- CI workflow `.github/workflows/ci.yml` with the exact command in §5.
- Surface mock (reference only): `docs/design/mock.html`.
- Device targets: Honor Pad 5 (API 26), API 36 phone, Galaxy Watch 4 (API 30+), aftermarket head unit (API 26+).
- Clean-room note and no-license statement.

**Gate G0 — Docs and scaffold baseline**

- [ ] All listed docs exist and agree with `CORE_API.md` on names, modules, app IDs, commands, VK1 format and device targets.
- [ ] Every ADR (0001–0006) is linked from README and ARCHITECTURE.
- [ ] No source, Gradle, CI, mock or `raw/` file was modified by the docs work.
- [ ] No claim that a build/test has passed; the first CI failure and current pin correction are recorded honestly.
- [ ] Risk register has an owner and mitigation for every high risk.

### Phase 1 — Engine implementations and demo (`:core`, `:data`, `:ui`)

**Deliverables**

- `:core`: product-line config; `SimulatedTelemetrySource`/`DemoVehicleConnection`; ELM327 protocol/client/decoders with a fake `ElmTransport`; VK1 parser/codec; rule/health/trip logic; diagnostics counters.
- `:data`: DataStore Preferences `SettingsRepository`, JSONL `TripStore` implementation (Room deferred to phase 2).
- `:ui`: `VehicleUiState`/`VehicleAction` wiring and shared surface primitives.
- Unit tests for the vectors in TEST_PLAN §2–§6.
- CI green on the existing workflow.

**Gate G1 — Engine correctness**

- [ ] `./gradlew --no-daemon test lint assembleDebug` green in CI (the exact workflow command).
- [ ] `./gradlew --no-daemon :core:test` green locally/CI.
- [ ] Parser/scheduler/alert/trip coverage per TEST_PLAN; no flaky tests (3 consecutive runs).
- [ ] Contract tests prove one engine, both line configs, capability hiding and staleness.
- [ ] No write/clear command in the allow-list test.

### Phase 2 — VKitchen Auto phone MVP (demo-first)

**Deliverables**

- `:app-phone` `driver` flavor: onboarding/profile, adapter selection, pre-drive check, vitals, guardian, DTC catalog, receipt, timeline, settings/diagnostics.
- `:app-phone` `rider` flavor scaffold on the same engine (onboarding, pre-ride, glance, receipt) using the simulated kit.
- Demo scenarios for all Auto moments and Rider ride.

**Gate G2 — Demo acceptance**

- [ ] All PRD phone acceptance criteria that do not require hardware pass in demo.
- [ ] `:app-phone:assembleDriverDebug` and `:app-phone:assembleRiderDebug` green; APKs uploaded.
- [ ] `:app-phone:lint` green.
- [ ] Manual usability script M9: pre-drive verdict + receipt in ≤ 2 minutes, no hardware.
- [ ] No unsupported metric ever renders a number; read-only badge present.

### Phase 3 — Bench validation, watch, head unit

**Deliverables**

- Auto bench: ELM327 BLE and TCP against the Honor Pad 5 / API 36 phone; SPP if an adapter exists.
- `:app-wear` `driver`/`rider`: status page, standalone connection, haptic, demo.
- `:app-headunit` `driver`: ambient dashboard, night palette, drive lockout, banner.
- Bench logs and field diary started.

**Gate G3 — Auto hardware read**

- [ ] Bench checklist (TEST_PLAN §8) passes for BLE and TCP on both target devices.
- [ ] 2-week field diary: zero false critical alerts, no safety incident, reconnect ≥ 90%.
- [ ] Watch battery W-05 measured within target; head unit runs on Honor Pad 5 and the actual unit without GMS.
- [ ] API 26 BLE location flow and API 36 BLE permissions verified; Android 16 local-network behaviour recorded (RISK R-14).
- [ ] All five assemble variants and app lint green.

### Phase 4 — VKitchen Rider

**Deliverables**

- ESP32 sensor-kit bench prototype (not production firmware): VK1 over BLE, wheel speed, engine temp, battery, lean, odometer.
- Rider calibration flow, low-rate profile, rider receipt, sensor-loss handling.
- Rider resource measurements: APK size, cold start, battery/poll rate.

**Gate G4 — Rider readiness**

- [ ] Sensor-kit bench validation and calibration pass (runbook).
- [ ] Rider size measured on a minified (R8 + resource shrinking) build; ≤ 8 MB target `[PROVISIONAL]`; cold start ≤ 1.5 s on the target phone. If the gate fails, extract `:feature-obd-depth` rather than fork.
- [ ] 1-hour ride simulation and bench ride: no link loss > 5 s unhandled; missing values are null/unsupported in the receipt, not fabricated.
- [ ] No fuel/trim/coolant/DTC catalog in Rider UI; no head-unit artifact.
- [ ] Auto and Rider share one `:core`; diff shows no duplicated engine classes.

### Phase 5 — Phase-2 features (individually gated)

Each item starts only after MVP gates and its own gate (BACKLOG §3):

| Item | Gate |
|---|---|
| Direct CAN listen-only | Pinout/protocol verified; electrical/safety review; simulator bench; no transmit |
| DTC clear | Explicit product/legal trust decision; confirmation UX; audit log; test plan for write path |
| ESP32 firmware v1 | Runbook bench; OTA/rollback considered; no-vehicle-first rule |
| Logs/export | Storage schema stable; user-initiated share; no cloud |
| HUD | Optical bench + legal review |
| Voice | Safety review; local-only STT; push-to-talk |
| Watch tile/complication | Watch battery baseline |

**Gate G5 — Phase-2 entry** requires G2–G4 complete, a risk review, and a new ADR for any decision that changes read-only, transport or surface strategy.

---

## 3. Definition of Done

A work item is Done only when all apply:

1. **Acceptance**: the PRD/BACKLOG acceptance ID is satisfied and demonstrated (demo, test, or bench log).
2. **Tests**: unit tests added/updated for changed logic; TEST_PLAN rows updated if a vector or behavior changed.
3. **CI**: all required jobs green on the PR; no skipped/ignored tests without a linked issue.
4. **Docs**: README/PRD/ARCHITECTURE/ADR/runbook updated where behavior or decisions changed.
5. **Contracts**: public contract changes noted; no UI reaching a transport; no duplicated engine logic.
6. **Safety/licensing**: no write command, no AGPL copy, no proprietary asset; read-only badge unaffected.
7. **Product lines**: impact on both Auto and Rider stated; flags/config defaulted safely.
8. **Artifacts**: affected variants assemble; sizes recorded if Rider.
9. **Review**: PR checklist complete; one approving review when another maintainer exists; otherwise a recorded self-review with the checklist.
10. **No regressions**: existing tests and bench scripts still pass.

"Done" for documentation means: consistent names/links, citations for recon claims, provisional hardware marked, and no unverified "passed" claim.

---

## 4. Branch, PR and commit conventions

### 4.1 Branches

| Pattern | Use |
|---|---|
| `main` | Protected; always releasable; no direct pushes except an emergency docs typo with a follow-up PR |
| `feat/<area>-<slug>` | New capability (`feat/core-elm327-session`) |
| `fix/<area>-<slug>` | Bug fix |
| `docs/<slug>` | Documentation-only |
| `test/<slug>` | Test-only |
| `chore/<slug>` | Build/CI/repo hygiene |
| `adr/<nnnn>-<slug>` | ADR proposal |

Areas: `core`, `phone`, `wear`, `headunit`, `auto`, `rider`, `ci`, `docs`.

### 4.2 Commits (Conventional Commits)

```text
<type>(<scope>): <imperative summary>

<body: why, not what>

Refs: PRD PH-05; RISKS R-04
```

Types: `feat`, `fix`, `docs`, `test`, `refactor`, `perf`, `build`, `ci`, `chore`.
Scopes: `core`, `phone`, `wear`, `headunit`, `rider`, `auto`, `docs`, `ci`.
Rules: imperative mood, ≤ 72 characters, one logical change, no secrets, no generated artifacts, no `raw/` content.

### 4.3 Pull requests

Template checklist:

- [ ] Linked acceptance ID / backlog item.
- [ ] Summary and user-visible behavior.
- [ ] Test evidence (CI job links; bench steps if hardware).
- [ ] Docs/ADR updated or "no contract/decision change".
- [ ] Both product lines considered; unsupported states handled.
- [ ] Read-only allow-list unchanged (or explicitly reviewed).
- [ ] No AGPL/proprietary material; no `raw/` file.
- [ ] Rider size/startup impact recorded if dependencies changed.
- [ ] Screenshots for UI changes (phone/watch/head unit as applicable).

Merge: squash into `main`, title = Conventional Commit, delete branch. No merge commits on `main`.

---

## 5. CI policy

- Workflow: `.github/workflows/ci.yml` (present; first run failed on the original BOM/Wear pins, now corrected).
- Runner: GitHub-hosted `ubuntu-latest`, JDK 17, Android SDK 36 (platform + build-tools 36.0.0).
- One job runs tests, lint and debug assembly for every module/variant.
- Exact command (must match the workflow):

```sh
./gradlew --no-daemon test lint assembleDebug
```

- Focused commands for a module (same tasks, narrower scope; not a substitute for CI):

```sh
./gradlew --no-daemon :core:test
./gradlew --no-daemon :app-phone:assembleDriverDebug :app-phone:assembleRiderDebug
```

- No emulator, instrumentation, screenshot or device tests in PR CI.
- Artifact: one `debug-apks` upload from `apps/*/build/outputs/apk/**/*.apk`; retention 14 days; no signing secrets.
- Cache: Gradle wrapper/dependencies via `gradle/actions/setup-gradle`; fail on dependency verification errors.
- A red CI is never bypassed; a flaky test is fixed or quarantined with a linked issue and an expiry.

### 5.1 Artifacts

| Variant | Gradle task | Path (CI glob) |
|---|---|---|
| Auto phone | `:app-phone:assembleDriverDebug` | `apps/phone/build/outputs/apk/driver/debug/*.apk` |
| Rider phone | `:app-phone:assembleRiderDebug` | `apps/phone/build/outputs/apk/rider/debug/*.apk` |
| Auto watch | `:app-wear:assembleDriverDebug` | `apps/wear/build/outputs/apk/driver/debug/*.apk` |
| Rider watch | `:app-wear:assembleRiderDebug` | `apps/wear/build/outputs/apk/rider/debug/*.apk` |
| Auto head unit | `:app-headunit:assembleDriverDebug` | `apps/headunit/build/outputs/apk/driver/debug/*.apk` |

---

## 6. Versioning and release checklist

Versioning: `0.MINOR.PATCH` while pre-alpha; `versionCode` monotonic. No 1.0 until G3/G4 and a license decision. No release dates are promised.

### Release checklist (alpha)

- [ ] All MVP acceptance criteria pass in demo; hardware ones have bench/field evidence.
- [ ] CI green on `main` for all five variants; artifacts archived.
- [ ] Version bump and changelog entry (what changed, what is known broken).
- [ ] Docs consistent: README status, PRD, ARCHITECTURE, ADRs, runbooks.
- [ ] RISKS reviewed; no unowned high risk; new risks added.
- [ ] Clean-room audit: no AGPL code/data, notices for any MIT/Apache dependency.
- [ ] Safety: read-only badge, disclaimer, no write command, no actuation.
- [ ] Device install matrix passed: Honor Pad 5 (API 26), API 36 phone, Galaxy Watch 4, head unit.
- [ ] Rider gates recorded (size, start, battery) if Rider ships.
- [ ] Release signing decision recorded (not configured today).
- [ ] Rollback: previous APK/artifact retained; known-issues note published.

### Hotfix

Branch `fix/...` from `main`, minimal diff, same CI, PR review (or self-review), patch release; no docs drift.

---

## 7. Traceability

| Requirement | Design | Verification |
|---|---|---|
| PRD §8.1 core | ARCHITECTURE §5 | TEST_PLAN §2–§7 |
| PRD §8.2 phone | ARCHITECTURE §4, §9 | TEST_PLAN §5, §6, §8 |
| PRD §8.3 watch | ARCHITECTURE §11 | TEST_PLAN §6, §8; install-watch |
| PRD §8.4 head unit | ARCHITECTURE §12 | TEST_PLAN §6, §8 |
| PRD §8.5 Rider | ARCHITECTURE §2, §6.3 | TEST_PLAN §4, §8; sensor-kit runbook |
| PRD §8.6 transport | ARCHITECTURE §6–§7 | TEST_PLAN §3, §8; bridge runbook |
| PRD §9 NFR | ARCHITECTURE §8–§13 | TEST_PLAN §6, §8 |

Every PR references at least one row above, or states "no requirement change".

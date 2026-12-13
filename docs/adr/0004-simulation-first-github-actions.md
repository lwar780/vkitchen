# ADR-0004 — Simulation-first development, GitHub-hosted CI only

- **Status:** Accepted (v1 baseline)
- **Date:** 2026-12-13
- **Deciders:** product/engineering (single-owner project)
- **Supersedes:** none
- **Related:** [ARCHITECTURE](../architecture/ARCHITECTURE.md) §10, §14, [PLAN](../sdlc/PLAN.md), [TEST_PLAN](../sdlc/TEST_PLAN.md)

## Context

The development environment cannot build or run the product locally:

- `ANDROID_HOME` points at a directory that does not exist; the real SDK is at `/opt/homebrew/share/android-commandlinetools` (`docs/recon/toolchain.md` §1, B1).
- `adb` is not on PATH, no device is attached, and no emulator/system image/AVD is installed (`docs/recon/toolchain.md` §1, B2, B5).
- The project now has its own Gradle wrapper (8.14.4), but the first CI run failed because the originally pinned Compose BOM/Wear Compose needed a newer compileSdk/AGP; the pins were corrected to Compose BOM 2026.06.01 / Wear Compose 1.6.2 and are not yet shown green.
- The recon records the sibling's process rule "never build locally" as the one transferable idea (`docs/recon/reuse.md` H19).
- Hardware (ELM327, ESP32, sensor kit, car, bike) is not available to CI, and must not be required to validate UI/logic.

Without a deliberate strategy, the project would either block on hardware or produce an unverifiable app.

## Decision

1. **Simulation-first.** `SimulatedTelemetrySource` lives in `:core` and implements the same `TelemetrySource`/`VehicleConnection` contracts as hardware. It supports deterministic scenarios and fault injection (ARCHITECTURE §10). Every MVP screen must be reachable in demo with no adapter, bike, sensor or permission.
2. **Fake transports in unit tests.** `ElmTransport` has an in-memory fake; parser/scheduler/session tests never open Bluetooth or sockets.
3. **CI on GitHub-hosted runners only.** `.github/workflows/ci.yml` exists and runs on `ubuntu-latest` with JDK 17 and Android SDK 36, executing exactly `./gradlew --no-daemon test lint assembleDebug`.
4. **No emulator, instrumentation or screenshot tests in v1 CI.** CI covers unit tests, lint and debug assembly for all five variants (`assembleDebug`), then uploads `apps/*/build/outputs/apk/**/*.apk` as the `debug-apks` artifact.
5. **No local build requirement.** Contributors and the owner may build locally, but acceptance is CI + artifact install. "Works on my machine" is not evidence.
6. **No signing/secrets in CI yet.** Debug artifacts only; release signing is a separate, later decision (the recon found a 0-byte keystore, not a configured release path).
7. **Bench/manual validation is explicit.** Hardware behavior (BLE, SPP, timing, electrical) is validated with the runbooks and TEST_PLAN bench checklists, and recorded in the field diary; CI green does not imply hardware correctness.

## Alternatives considered

| Alternative | Why not now |
|---|---|
| Local builds as the primary loop | Environment is broken (B1/B2/B5); not reproducible; contradicts recon process guidance. |
| Self-hosted runner on the dev machine | Adds a machine dependency and secrets; no benefit before hardware tests exist. |
| Emulator/instrumentation in CI | Slow, flaky on hosted runners, and still cannot test BLE/ELM327; low value for the engine. |
| Hardware-in-the-loop CI | Requires a car/bike, adapter and electrical setup; phase 2+ at the earliest. |
| Screenshot/golden tests | Compose screenshot infra is immature and adds dependency weight; manual mock review is enough for MVP. |

## Consequences

**Positive**

- UI and engine work can proceed with zero hardware and zero local Android SDK.
- Deterministic demo makes bugs reproducible; the same scenarios drive tests and manual review.
- CI is cheap, fork-friendly and secret-free; artifacts are installable on real devices for bench checks.
- Forces clean contracts: if it cannot run on a fake, the design is too coupled.

**Negative / risks**

- **Green CI can hide hardware failure** (BLE permissions, adapter timing, electrical issues). Mitigation: bench checklists and a field diary are release gates.
- No automated performance/battery measurement; Rider gates are manual until a benchmark phase.
- Hosted-runner limits (minutes, memory) may slow the full variant matrix; mitigation: cache Gradle, split jobs.
- Network dependency for dependency resolution; mitigation: standard Gradle caches and pinned versions.
- The workflow has run once and failed on the original Compose/Wear pins; the corrected pins still need a green run, and the badge reflects the live status.
- No emulator means API-level UI behaviour (e.g., Android 8 BLE permission dialogs) is validated only on physical targets.

**Mitigations**

- Physical device matrix: Honor Pad 5 (API 26), API 36 phone, Galaxy Watch 4 (Wear OS), aftermarket head unit.
- Each release checklist requires installing CI artifacts and running the relevant bench script.
- Demo scenarios include failure/degradation paths (permission denied, BLE off, sensor loss).

## Revisit trigger

- Hardware-in-the-loop becomes routine (e.g., a dedicated bench ESP32 + adapter) → add a separate, explicitly gated workflow; keep PR CI hosted-only.
- Compose screenshot testing matures and proves stable on hosted runners → consider a non-blocking job.
- CI minutes/cost make the 5-variant matrix impractical → split assemble jobs or cache more aggressively, not drop variants.
- Release signing is needed → separate ADR with secret-management design.

The first CI run happened and failed on the BOM/Wear pin mismatch; a green run on the corrected pins is still future work.

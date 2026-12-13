# ADR-0001 — Android-first Kotlin/Compose, not Kotlin Multiplatform, for v1

- **Status:** Accepted (v1 baseline)
- **Date:** 2026-12-13
- **Deciders:** product/engineering (single-owner project)
- **Supersedes:** none
- **Related:** [ADR-0003](0003-shared-core-surface-ui.md), [ARCHITECTURE](../architecture/ARCHITECTURE.md) §3, §14

## Context

VKitchen has three Android surfaces (phone, Wear OS watch, Android head unit) and two product lines (Auto, Rider), all sharing one engine. The recon found:

- The only reusable OBD code in the workspace is Android/Kotlin (`headunit-revived`, AGPL; `open-headunit-pad5`, AGPL), and the sibling head-unit project is a single-activity Android app (`docs/recon/reuse.md` §1, §6.1).
- The installed toolchain is JDK 17, Gradle 8.14.4, AGP 8.13.2, Kotlin 2.4.20; Compose is the planned UI toolkit, with Wear Compose 1.6.2 for the watch (`docs/recon/toolchain.md` §2–§4; pins corrected after the first CI run).
- There is **no iOS, desktop, web, or KMP asset** anywhere in the inspected workspace, and no evidence of demand (`docs/recon/reuse.md` §7; the watch has only a scaffold, no implementation).
- BLE, foreground services, Wear APIs and head-unit behaviour are Android-specific; a KMP shared layer would still need Android-specific expect/actual code for most of the engine's I/O.

Kotlin Multiplatform would add a second build target, a different test matrix, and a UI decision (Compose Multiplatform vs native SwiftUI) before the product has validated its three moments. The recon's own recommendation is a staged, read-only MVP validated first with a phone (`docs/recon/idea.md` §9, §13).

## Decision

Build v1 as **Android-only Kotlin modules with Jetpack Compose and Wear Compose**:

- `:core` is a pure Kotlin/JVM library containing domain, protocol and engine code, with no Android imports. `:data` and `:ui` are Android libraries for storage/platform I/O and Compose state/shared UI.
- `:app-phone`, `:app-wear`, `:app-headunit` are Android application modules with `driver`/`rider` flavors (head unit: `driver` only).
- No KMP source sets, no iOS target, no Compose Multiplatform, no shared Swift module.
- The engine's contracts (`VehicleSnapshot`, `ConnectionStatus`, `TelemetrySource`, `VehicleConnection`) are kept platform-neutral in shape so a future KMP extraction is possible without changing semantics.

## Alternatives considered

| Alternative | Why not now |
|---|---|
| KMP with shared core + Compose Multiplatform UI | Adds toolchain and UI risk before product validation; Wear Compose is Android-only anyway; no iOS demand evidence. |
| KMP core only, native UIs | Still adds a second toolchain and a Swift/Android duplication for surfaces with no user yet. |
| Flutter / React Native | Weak Wear OS and head-unit integration, BLE plugin variance, and a rewrite of the Android knowledge the recon already gathered. |
| Two separate native apps from day one | Premature; doubles maintenance before the engine exists. |

## Consequences

**Positive**

- One toolchain (JDK 17 / Gradle 8.14.4 / AGP 8.13.2 / Kotlin 2.4.20), matching the proven sibling pins (`docs/recon/toolchain.md` §4).
- Direct access to Android BLE, foreground services, Wear Compose and head-unit APIs.
- `:core` unit tests run on the JVM in GitHub Actions without an emulator; `:data`/`:ui`/apps use Android unit tests where applicable.
- Faster path to a demoable MVP and to the Rider line, which reuses the same engine.

**Negative / risks**

- No iOS client; if demand appears, the engine must be extracted later.
- `:core` can drift into Android-specific APIs; discipline (no Compose, no Activity, narrow Android use) is required.
- Compose/Wear Compose/head-unit rendering differences must be solved per surface, not by one shared UI.
- A future KMP migration will need expect/actual work for BLE and storage.

**Mitigations**

- Keep protocol/decoder/rule/trip classes Android-free and covered by JVM tests (TEST_PLAN).
- Reject `android.*` imports in the pure packages via a lint/architecture test when the build exists.
- Record contract semantics independently of Kotlin platform types.

## Revisit trigger

Revisit this ADR when **any** of the following is true:

1. Validated iOS demand: at least 20 independent requests or a committed pilot user, not just "would be nice".
2. The product needs a desktop/web dashboard that cannot be met by a local file export.
3. `:core` remains > 70% platform-neutral after two release cycles, making extraction cheap.
4. Wear OS/iOS parity becomes a stated product requirement.

A revisit produces a new ADR; it does not rewrite this one.

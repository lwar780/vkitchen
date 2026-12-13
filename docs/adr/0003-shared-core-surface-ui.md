# ADR-0003 — One shared engine, product-line configuration, per-surface UI

- **Status:** Accepted (v1 baseline)
- **Date:** 2026-12-13
- **Deciders:** product/engineering (single-owner project)
- **Supersedes:** none
- **Related:** [ARCHITECTURE](../architecture/ARCHITECTURE.md) §2–§3, [README](../../README.md), [PRD](../product/PRD.md) §5

## Context

VKitchen serves two different vehicles and three surfaces:

- **VKitchen Auto** — four-wheeler with OBD-II, full metric set, phone + watch + head unit.
- **VKitchen Rider** — two-wheeler whose 2016 Jupiter has **no ECU** (`kitchen/raw/esp32-1.md:21`; `docs/recon/idea.md` §2), sensor-first, fewer metrics, phone + watch, lower resource cost.
- **VKitchen Core** — the engine both need: sources, snapshots, capabilities, rules, trips, health, storage, demo.

The obvious failure mode is a fork: copy the app, delete features, ship a "Rider" APK with its own parser, its own health rules and its own bugs. That duplicates exactly the code the recon identified as the valuable, hard part (ELM327 lifecycle, PID decoding, alert hysteresis, trip accounting) and doubles every fix.

The second failure mode is a single mega-app with runtime mode switches: Rider users get Auto's dependencies, screens, permissions and APK size, and the "lighter" promise becomes cosmetic.

The product direction also uses an Android/Android Go **analogy**: one engine, a focused line with a smaller surface. That is a strategy analogy only. The target devices are an Honor Pad 5 at API 26, an API 36 phone, a Galaxy Watch 4 and an aftermarket head unit — **not** low-RAM Go hardware. No Android Go flags or hardware assumptions are permitted.

## Decision

1. **One engine in `:core`.** Telemetry parsing, capabilities, scheduling, rules, health, trips, timeline, storage and demo exist once. No line-specific parser/health/trip implementation.
2. **`ProductLine` is configuration.** `ProductLine { Auto, Rider }` plus `ProductLineConfig` selects:
   - feature flags (fuel/trims/DTC catalog/head unit vs lean/engine temp/sensor kit),
   - metric set and capability filtering,
   - thresholds and rule set,
   - poll/notify profile (Rider ≤ 2 Hz),
   - strings, navigation and UI density,
   - surfaces (Auto: phone/watch/head unit; Rider: phone/watch).
3. **Separate app modules and flavors, not separate codebases.** `:app-phone` and `:app-wear` have `driver`/`rider` flavors; `:app-headunit` has only `driver`. Application IDs remain `dev.headunits.obd.driver`, `dev.headunits.obd.rider`, `dev.headunits.obd.driver.headunit`.
4. **Per-surface UI, shared state.** Phone and head unit use Jetpack Compose; watch uses Wear Compose. Each surface consumes `VehicleUiState` (the frozen name for the brief's `ObdUiState`) and composes its own layout. Sharing a layout across a wrist and a 1920×1200 head unit is explicitly rejected.
5. **Reject the fork/duplicate-app option.** If a line needs different behavior, it changes configuration or adds a shared capability — not a copied module.
6. **Rider quality is measured, not asserted.** APK size, cold start, battery and poll rate are release gates (PRD §10, PLAN).
7. **Module shape.** `:core` is a pure Kotlin/JVM engine; `:data` and `:ui` are shared Android libraries; the three `:app-*` modules own surfaces and the `vehicle` flavor dimension (`driver`/`rider`, head unit `driver` only).
8. **Rider lightness has an enforcement plan.** Auto-only depth lives in `driver` flavor source sets and `:ui` composables; `ProductLines.Rider` disables Auto-only features/metrics; Rider size gates use R8 full mode + resource shrinking; if gates still fail, extract a `:feature-obd-depth` module rather than fork. Manual DI keeps optional dependencies out of Rider.

## Alternatives considered

| Alternative | Why rejected |
|---|---|
| Fork the app into Auto and Rider codebases | Duplicates the engine and every bug fix; contradicts one-engine strategy; guaranteed drift. |
| Single APK with runtime Auto/Rider mode | Ships both dependency sets and surfaces; blurs permission/UI scope; no clean artifact per line. |
| Rider as a stripped-down "lite" build with low-RAM flags | Wrong hardware model; target devices are API 26+ with 3/4 GB RAM; lightness is UX/polling/dependency discipline. |
| One shared Compose UI across watch/phone/head unit | Wear Compose and head-unit constraints differ fundamentally; shared layout would be bad on all three. |
| KMP/Flutter to share UI | See ADR-0001; adds risk with no iOS target. |

## Consequences

**Positive**

- One test suite and one set of protocol/health/trip semantics for both lines.
- A fix to ELM327 parsing or alert hysteresis benefits Auto and Rider immediately.
- Clean artifacts: users install only their line; Rider avoids head-unit, fuel and trim code paths.
- Product-line configuration is explicit and reviewable; feature flags are not scattered `if` statements.
- Surface UI can optimize for wrist, phone or dashboard without forking state.

**Negative / risks**

- `ProductLineConfig` can become a dumping ground; it needs a typed schema and tests per line.
- Feature flags risk combinatorial testing; the MVP matrix is fixed (5 variants) to bound it.
- Rider's size/startup gates may fail if shared dependencies leak in (e.g., charts, maps).
- Two watch flavors and two phone flavors double artifact count and install confusion.
- UI divergence means a design change may need three implementations.

**Mitigations**

- Config values typed and validated; a test asserts each line's metric set and threshold table.
- Rider CI measures APK size; dependency review is part of the PR checklist.
- Shared UI components for common primitives (verdict chip, alert row), never shared screens.
- Distinct labels ("VKitchen Auto", "VKitchen Rider") and flavor-specific launcher icons.

## Revisit trigger

- Rider requirements diverge so far that configuration exceeds ~20 line-specific branches, or a line needs a fundamentally different engine → split **modules** with a shared contract, not a fork.
- Rider cannot meet its size/startup/battery gates after dependency trimming → reconsider what ships in the rider flavor before considering a separate app.
- A third product line appears → generalize `ProductLineConfig` only with evidence; do not add speculative flags.
- Watch relay via phone replaces standalone → new ADR; it changes connection ownership, not this engine decision.

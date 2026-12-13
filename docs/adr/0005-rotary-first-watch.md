# ADR-0005 — Rotary-first watch navigation with touch fallback

- **Status:** Accepted (v1 watch interaction)
- **Date:** 2026-12-13
- **Deciders:** product/design/engineering
- **Supersedes:** none
- **Related:** [ARCHITECTURE](../architecture/ARCHITECTURE.md) §11, [PRD](../product/PRD.md) §8.3, [TEST_PLAN](../sdlc/TEST_PLAN.md) §7.2, [install-watch](../runbooks/install-watch.md)

## Context

The primary watch target is a **Samsung Galaxy Watch 4 Classic** with a physical rotating bezel. The other target is the non-Classic Watch 4 (and other Wear devices) with no bezel. The watch is the "moment" surface: it must answer a question in one glance, often with gloves on, without requiring precise touch.

Two failure modes are unacceptable:

1. **Bezel-only navigation.** A critical alert or the status page must never require a rotating bezel that some devices do not have.
2. **Touch-only navigation.** On a Classic, the bezel is the most reliable input while moving or gloved; ignoring it wastes the platform's best affordance.

The watch also has a small round screen, an ambient mode, and a battery budget (PRD W-05). Navigation must not wake the screen unnecessarily or keep polling at full rate in ambient.

## Decision

1. **Dial-first page model.** Rotation changes pages among a small, fixed set:
   - **Status** (link, health verdict, last trip),
   - **Live** (the one or two glanceable values for the line),
   - **Trip** (current/last receipt summary),
   - **Codes** only when DTCs exist (Auto).
   The page set is line-configured; Rider omits Codes and may rename Trip to Ride.
2. **Detents and indicator.** One haptic detent at each page boundary; a visible page indicator (`PositionIndicator`) and `TimeText` in a round-safe layout. No wrap-around at the ends.
3. **Select is explicit.** Tap/center selects the page's single action (e.g., acknowledge an alert, open last trip). Scrolling within a focused vertical list uses the same rotary input; page changes only when the pager is active.
4. **Platform APIs.** Use Wear Compose rotary APIs (`RotaryScrollEvent` / `RotaryScrollable`) or the Horologist equivalent. Consume events only when the pager or list is focused; on a device without a bezel, ignore rotary events gracefully.
5. **Touch/swipe/tap parity.** Every destination and action reachable by bezel is reachable by swipe and tap. No critical action is bezel-only.
6. **Round-safe and glanceable.** `ScalingLazyColumn`, `PositionIndicator`, `TimeText`, large numerics, content inside the round safe area; alerts use icon + text, never colour alone.
7. **Ambient discipline.** Ambient mode dims the screen and pauses polling/animations; resuming restores the same page and values, then reconnects if needed.
8. **No text entry, no long lists.** Codes is a short list, not a catalog; detail lives on the phone.

## Alternatives considered

| Alternative | Why not |
|---|---|
| Swipe-only pager | Wastes the Classic bezel; harder with gloves; more screen wake |
| Bezel-only | Excludes non-Classic devices; accessibility failure |
| Single scrolling list | Rotary scroll is fine, but "one glance" needs distinct pages and a stable status page |
| Complication/tile only | Useful later (phase 2), but not a substitute for the in-app status page |
| Phone-relay UI | Contradicts standalone v1 (ARCHITECTURE §11) |

## Consequences

**Positive**

- Fast, gloved, eyes-free page changes on the primary device.
- Identical destinations on bezel and non-bezel devices.
- Stable page model is unit-testable without a watch (TEST_PLAN ROT-01..12).
- Ambient pause protects battery and burn-in.

**Negative / risks**

- Two input paths to test and keep in parity.
- Rotary event handling can conflict with list scrolling; focus rules must be explicit.
- Haptic detents can be missed or annoying; they must be subtle and respect system haptics settings.
- Wear Compose rotary APIs may change; an abstraction layer is required.

**Mitigations**

- A pure `WatchNavigationModel` owns page index, focus and detent events; UI adapters are thin.
- Tests cover page boundaries, list-vs-page, no-bezel, ambient resume, reconnect.
- Manual matrix includes Classic and non-Classic/emulator.

## Revisit trigger

- Most target watches lack a bezel → keep rotary support but re-prioritize swipe as primary.
- Wear Compose/Horologist rotary API changes or is deprecated → swap the adapter, not the model.
- A critical alert cannot be made visible on every page → redesign the alert surface before release.
- Phone-relay/tile becomes the primary watch path → new ADR; this one remains for the standalone app.

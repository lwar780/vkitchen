# ADR-0002 — Transport abstraction: ELM327 now, direct CAN later, one contract

- **Status:** Accepted (transport shape); hardware details `[PROVISIONAL]`
- **Date:** 2026-12-13
- **Deciders:** product/engineering (single-owner project)
- **Supersedes:** none
- **Related:** [ARCHITECTURE](../architecture/ARCHITECTURE.md) §6–§7, [esp32-bridge](../runbooks/esp32-bridge.md), [ADR-0004](0004-simulation-first-github-actions.md)

## Context

The recon found the OBD access method **undecided and blocking**:

- The source note says "₹150 CAN transceiver … set to read-only" but names no protocol, pinout, power or isolation (`kitchen/raw/esp32-1.md:2`; `docs/recon/idea.md` §10.1/U2).
- The sibling Android code supports only ELM327 over BLE and TCP; there is **no SPP and no direct-CAN code** in the workspace (`docs/recon/idea.md` §10.1/U1; `docs/recon/reuse.md` §7).
- The ESP32-S3 is documented as BLE 5.0, not Classic; it cannot be assumed to be an SPP endpoint (`kitchen/raw/esp32-1.md:21`).
- Cheap adapters are often Classic SPP, so a phone-side SPP fallback has real value (`docs/recon/reuse.md` §7).
- Direct CAN is a different harness, firmware and safety case, and must not block the first product.

A hardcoded BLE-only design would strand SPP and TCP adapters and make the phase-2 CAN work a rewrite. A direct-CAN-first design would delay all software validation until an electrical/safety review that has not happened.

## Decision

1. **Two-layer abstraction (frozen in CORE_API).**
   - `ElmTransport` exchanges one command/response for a link: BLE, TCP, SPP, or a fake. It owns link framing and returns text.
   - `TelemetrySource` publishes `VehicleSnapshot`s and capabilities for one data path: the ELM327 source (`Elm327Client`), the ESP32 sensor source (VK1), and `SimulatedTelemetrySource`.
2. **Ship ELM327 over BLE and TCP in v1**, with SPP as a phone fallback (`[PROVISIONAL]` until bench-tested). Demo is always available.
3. **Ship an ESP32 BLE-UART bridge** that speaks the versioned **VK1** line protocol: comma/equals fields, checksum, one line per snapshot ([ADR-0006](0006-vk1-wire-format.md)). UUIDs are provisional Nordic-UART-style values, deliberately not the HUR Android-Auto relay UUIDs (`docs/recon/reuse.md` §6.2, §10).
4. **Keep direct CAN behind the same `TelemetrySource` contract.** Phase 2 adds an ESP32 TWAI listen-only source; no app module changes.
5. **Read-only allow-list.** `Elm327Client` may send AT init commands and Mode 01/03/07/0A queries only. No `04`, no actuation, no writes.
6. **No silent fallback** between transports; `ConnectionTarget` selects the adapter and failures surface as `Result.failure`/`ConnectionState.Error` with a message.
7. **Library posture.** BLE uses `no.nordicsemi.android:ble-ktx:2.11.0` (BSD-3) for GATT and platform `BluetoothLeScanner` for discovery. OBD parsing stays thin and clean-room: `obd-java-api` 1.0 (Apache-2.0, archived/2017, blocking-stream shaped) is reference-only; AndroidOBD 1.9.0 is rejected (minSdk 28, license ambiguity). DTC data may later use OBDex's compact CC0 subset; v0.1 uses a curated catalog.

## Alternatives considered

| Alternative | Why not |
|---|---|
| BLE-only, ELM327 hardcoded | Excludes TCP/SPP adapters; couples engine to Android GATT; no path to CAN. |
| Direct CAN first | Needs pinout verification, protection design, listen-only proof and a safety review before any app value; blocks the MVP. |
| One `ObdTransport` that parses AT text | Mixes byte link and protocol session; makes mock/CAN reuse and testing harder. |
| Reuse HUR's `ObdTransport`/ESP32 relay protocol | AGPL-3.0, Android-specific, and the relay is an Android-Auto link, not OBD (`docs/recon/reuse.md` §3.2, §6.2). |
| Bluetooth Classic everywhere | ESP32-S3 is BLE-only; SPP availability varies by phone/adapter. |

## Consequences

**Positive**

- One engine works with BLE, TCP, SPP, an ESP32 bridge and the simulator; CI uses the mock.
- Direct CAN and future HUD/ESP32 paths slot in as sources without touching UI.
- Transport bugs are isolated behind a small byte interface and fake-testable.
- The read-only promise is enforceable at one choke point.

**Negative / risks**

- Adapter variance (UUIDs, echo, timing, clone firmware) remains the hard part; a clean interface does not fix it.
- SPP needs Classic Bluetooth permissions/pairing and may fail on some phones; marked provisional.
- VK1 UUIDs and wiring are provisional and could collide with existing devices.
- Direct CAN is **not** made safe by this ADR; it needs its own electrical/safety gate.
- Android 16 local-network behaviour may affect TCP and must be verified.

**Mitigations**

- Fake transport + recorded/constructed responses in unit tests (no AGPL test data).
- Adapter table + capability cache + typed errors + re-init policy.
- Bench checklist per transport in TEST_PLAN; no vehicle connection before bench pass.
- UUID collision scan and a distinct magic/version in VK1.

## Revisit trigger

- Direct CAN bench passes and the Amaze pinout/protocol is verified → add the CAN source and consider promoting it.
- Field data shows one adapter class dominates (e.g., BLE-only) → simplify the default UI, but keep the contract.
- SPP cannot be made reliable across target phones → demote it to an advanced/experimental path (new ADR note).
- Android 16 blocks LAN sockets without a permission the product cannot justify → make TCP an explicit advanced path.

This ADR does not authorize any write command or vehicle-bus transmission.

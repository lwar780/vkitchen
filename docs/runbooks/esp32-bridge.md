# Runbook — ESP32 BLE-UART bridge (VKitchen Auto)

**Status:** design/bench plan only. No firmware exists, no board has been flashed, no vehicle test has been performed.
**Applies to:** VKitchen Auto (four-wheeler), optional bridge between an ELM327 module (or, later, a direct-CAN tap) and the phone/watch.
**Related:** [ARCHITECTURE](../architecture/ARCHITECTURE.md) §6.3–§6.4, [ADR-0002](../adr/0002-transport-abstraction.md), [TEST_PLAN](../sdlc/TEST_PLAN.md) §9.1.

> **Hardware is provisional.** The MCU is named in the source note (ESP32-S3-N16R8, BLE 5.0, `kitchen/raw/esp32-1.md:21`), but the bridge wiring, UUIDs, power tree and UART assumptions are engineering proposals, not recon facts. Do not connect anything to a vehicle until every bench check in §7 passes.

---

## 1. Purpose and position in the system

The bridge exists so the phone and watch do not each have to run an ELM327 session, and so a future direct-CAN tap can reuse the same app contract.

```text
 OBD-II port ──► ELM327 module ──UART──► ESP32-S3 ──BLE UART (VK1)──► phone
 (or, phase 2)                            │                          └► watch
 CAN-H/L ──► transceiver ──TWAI───────────┘
```

- **v1 mode:** the ESP32 owns the ELM327 session (AT init, PID polling), decodes values and emits **VK1 snapshot lines**. The app uses the sensor `TelemetrySource` with `SensorFrameParser`; it does not send AT commands over the bridge.
- **Phase 2 mode:** the same firmware shape reads a listen-only CAN transceiver instead of the ELM327 UART and emits the same VK1 lines. The app is unchanged.
- **Read-only:** the bridge never clears codes, never writes coding and never transmits on the vehicle bus.

Why not transparent BLE-UART passthrough? It would move timing, re-init and parsing back into every surface, duplicate the session on watch and phone, and make the read-only allow-list harder to enforce. Parsing on the bridge is the intended design; it also matches the "dumb device, app owns decisions" pattern observed in the recon (`docs/recon/reuse.md` §6.4).

---

## 2. Assumptions (verify before wiring)

| ID | Assumption | Verification |
|---|---|---|
| A1 | ESP32-S3-N16R8 has BLE 5.0 only (no Classic/SPP) | Datasheet; BLE scan from phone; no SPP pairing expected (`kitchen/raw/esp32-1.md:21`; `docs/recon/idea.md` §10.1/U1) |
| A2 | The ELM327 module exposes a 3.3 V or 5 V UART at 38400/8N1 (common default) | Module datasheet + logic analyser |
| A3 | ESP32 UART RX tolerates the module's TX level; TX is shifted if the module expects 5 V | Scope both lines; use a level shifter if needed |
| A4 | OBD-II pin 16 is +12 V and pins 4/5 are ground on this car | Service manual + multimeter, **ignition off first** (`docs/recon/idea.md` §10.3) |
| A5 | A fused 12 V→5 V buck can supply the ESP32 and module within the OBD box | Current budget + thermal test |
| A6 | BLE notifications at 5 Hz with ~120-byte lines are sustainable | 1-hour soak with phone and watch |
| A7 | The proposed UUIDs do not collide with nearby devices | BLE scan + collision check; never reuse HUR AA relay UUIDs (`docs/recon/reuse.md` §6.2) |

---

## 3. BLE UART service (provisional)

| Role | UUID | Properties |
|---|---|---|
| Service | `6E400001-B5A3-F393-E0A9-E50E24DCCA9E` | primary |
| Phone → ESP32 | `6E400002-B5A3-F393-E0A9-E50E24DCCA9E` | write (with response preferred), max 20 bytes per write unless MTU negotiated |
| ESP32 → phone | `6E400003-B5A3-F393-E0A9-E50E24DCCA9E` | notify |
| Device info | standard `0x180A` | model/firmware strings |

- Request MTU 247 opportunistically; do not require it.
- One central at a time in v1. If the watch and phone both connect, the second gets `Degraded(Busy)` rather than corrupting frames.
- Bonding/pairing: provisional "just works" with no PIN; do not claim security. A future revision may require bonding.

### 3.1 VK1 framing

```text
VK1,ver=1,seq=1234,t=1700000000000,spd=42,rpm=3200,tmp=78,bat=12.4,lean=18,odo=12345.6*09\n
```

- ASCII, comma-separated `key=value`, `\n` terminator, `*` + two hex XOR digits over the preceding bytes.
- There is no `HELLO`/subscription message in v0.1. Capabilities are inferred from which keys appear; the app hides absent metrics. The emit rate is configured in firmware/app policy (Auto up to 5 Hz, Rider ≤ 2 Hz).
- Units fixed: km/h, rpm, °C, V, degrees, km. Missing key = unsupported, never zero.
- Limits: 256-byte line, 20 fields, max 5 Hz (Auto) / 2 Hz (Rider). Invalid checksum/version/malformed field → drop line and log; never forward a partial snapshot.
- `seq` is monotonic per session; duplicates are dropped by the app.

---

## 4. Wiring and power (provisional)

```text
 OBD-II plug
 ┌──────────────┐
 │ 16  +12 V ───┼──► fuse 1 A ──► TVS/load-dump ──► buck 12→5 V ──► 5 V rail
 │ 4/5 GND ─────┼──► common ground ────────────────────────────────► GND
 │ 6/14 CAN ────┼──► (phase 2 only) transceiver ──► ESP32 TWAI
 └──────────────┘
 ELM327 module 5 V/GND ──► 5 V rail
 ELM327 TX ──► level shift if needed ──► ESP32 RX (GPIO provisional)
 ELM327 RX ◄── level shift if needed ◄── ESP32 TX (GPIO provisional)
 ESP32 3V3 ◄── buck output (or module 3V3 if the board allows)
```

GPIO numbers are **not assigned in this document**; they must match the board variant and be recorded in the firmware README when it exists.

### 4.1 Cautions

- **Disconnect the vehicle battery before making any connection.** Never wire a live OBD plug by feel.
- Fuse the +12 V feed; add reverse-polarity and load-dump/TVS protection. Automotive 12 V is not a clean bench supply (`docs/recon/idea.md` §8.2).
- Do not power the ESP32 from OBD pin 16 without a buck and protection; do not back-feed the module.
- Keep the UART/antenna away from ignition and injector wiring; route cables away from brake lines and moving parts.
- The enclosure must tolerate cabin heat and vibration; no exposed boards in the footwell.
- If the bridge loses power, the car must behave exactly as stock. The bridge is a listener, not an inline device.
- Do not attempt the direct-CAN tap until §8's gate is met.

---

## 5. Firmware responsibilities (when written)

1. Bring up UART, BLE UART service and a watchdog.
2. Run the ELM327 init/PID schedule (same semantics as `:core`, but implemented in firmware).
3. Decode values and emit VK1 at the configured rate, with version, checksum and sequence.
4. Handle adapter absence, `NO DATA`, timeouts and re-init; report state in its own logs/diagnostics.
5. Never send Mode 04 or any actuation/write command.
6. Fail safe: if the adapter or app disappears, keep the last known state out of the stream; never emit stale values as fresh.
7. Persist no trip data in v1; the phone owns receipts. (Firmware logging is phase 2.)

ESP-IDF scaffolding may use MIT patterns from `TrailCurrentGodwit` with attribution and independent validation; its README warns the code is AI-written and not for vehicle use (`docs/recon/reuse.md` §6.4). No AGPL firmware is copied.

---

## 6. Bench setup

- USB power only; **no vehicle connection**.
- ELM327 module on the bench, ignition simulator or a 12 V bench supply with current limit.
- Phone (API 36) and Watch 4 Classic for the BLE link.
- Logic analyser on UART TX/RX; serial log from the ESP32.
- The app in `SensorBle` mode with a recorded VK1 capture; or a BLE scanner that can subscribe/write.

---

## 7. Bench validation checklist

- [ ] BLE scan finds the service; connect, MTU, subscribe to notify.
- [ ] First valid frame carries `ver=1`; app connects and shows only supported metrics.
- [ ] VK1 lines parse; checksum verified independently; bad checksum is dropped.
- [ ] 10-minute stream at 5 Hz: no dropped line, sequence monotonic, no phantom values.
- [ ] ELM327 init succeeds; RPM/speed/coolant/voltage sane against a bench simulator.
- [ ] Adapter unplug → bridge reports degraded; replug → re-init and stream resumes.
- [ ] Phone and watch: only one central connected; second shows `Degraded(Busy)`.
- [ ] 1-hour soak: no reset, no memory growth, enclosure temperature recorded.
- [ ] Power cut/restore: no corrupted frame; the first valid frame after reconnect is accepted cleanly.
- [ ] Read-only audit: no `04`, no write/actuation command in the UART log.
- [ ] UUID collision scan and firmware version string recorded.

Only after all boxes are checked may a vehicle bench session be scheduled, with the safety preconditions in TEST_PLAN §9.

---

## 8. Direct-CAN future path (phase 2 gate)

```text
 OBD pins 6 (CAN-H) / 14 (CAN-L)
        │
        ▼
 ISO 11898 transceiver (provisional part) ──► ESP32-S3 TWAI
        │                                      listen-only, ACK disabled
        └── termination/protection per bus
```

Gate before any car connection:

1. Verify pinout/protocol on the actual vehicle (11-bit/500k assumed, `[PROVISIONAL]`; recon U5).
2. Prove listen-only/ACK-off on a bench CAN simulator with a scope.
3. Confirm the firmware has **no transmit path** compiled in.
4. Fused/protected supply; common ground; transceiver protection.
5. Electrical/safety review recorded; then a stationary vehicle test, engine off, then idle only.

Direct CAN must keep the same VK1 output; the app must not need a new transport to benefit.

---

## 9. Troubleshooting

| Symptom | Check |
|---|---|
| No BLE advertisement | Power, antenna, firmware boot log, BLE stack init |
| Connects but no notifications | Subscription/CCCD, MTU, characteristic properties |
| Checksum failures | XOR implementation, line-ending inclusion, encoding |
| Values frozen | Adapter stall, re-init loop, stale suppression working as designed |
| Phone and watch fight | v1 single-central policy; expect `Busy` on the second |
| Adapter works on bench, not in car | Pinout, ignition state, adapter power, protocol auto |
| ESP32 resets when engine cranks | Supply droop; buck/input protection; never rely on OBD pin 16 alone |

---

## 10. Safety

This bridge is a read-only convenience device. It is not a diagnostic instrument, not safety-certified, and must not be used to justify driving a damaged vehicle. If the vehicle shows an overheat or charging fault, stop safely and investigate; the app's silence is not proof of health.

# ADR-0006 — VK1 wire format: comma/equals, versioned, checksummed

- **Status:** Accepted; amends `CORE_API.md`'s VK1 section (frozen for v0.1)
- **Date:** 2026-12-13
- **Deciders:** product/engineering
- **Supersedes:** the pipe-delimited VK1 sketch in CORE_API v0.1 (never implemented)
- **Related:** [CORE_API](../architecture/CORE_API.md#esp32-sensor-line-protocol-vk1), [ARCHITECTURE](../architecture/ARCHITECTURE.md) §6.3, [esp32-bridge](../runbooks/esp32-bridge.md), [esp32-sensor-kit](../runbooks/esp32-sensor-kit.md), [TEST_PLAN](../sdlc/TEST_PLAN.md) §4

## Context

CORE_API's first VK1 sketch used pipe-delimited fields (`VK1|<epoch>|<seq>|speed=42|...`). The product brief for the ESP32 sensor path explicitly requires **comma/equals fields, versioned** over BLE UART, with framing, reconnect and validation documented. No firmware or parser implementation existed at the time of this decision, so there is no deployed format to migrate.

Two wire formats would be worse than either choice: the app, bridge and sensor kit would drift, and the "one contract" promise would fail at the first prototype.

## Decision

VK1 is:

```text
VK1,ver=1,seq=1234,t=1700000000000,spd=42,rpm=3200,tmp=78,bat=12.4,lean=18,odo=12345.6*09\n
```

- Comma-separated `key=value`, `\n`-terminated, optional CR tolerated.
- `ver` mandatory (currently `1`); `seq` monotonic; `t` epoch milliseconds.
- `*` + two uppercase hex digits = XOR of all bytes before `*`; trailing `\n` excluded.
- Fixed units; keys map to `Metric` (`spd`, `rpm`, `cool`, `tmp`, `intake`, `thr`, `bat`, `frate`, `flevel`, `load`, `maf`, `stft`, `ltft`, `lean`, `odo`).
- Unknown keys ignored; missing key means unsupported, never zero.
- Max 256 bytes / 20 fields; bad checksum, unsupported version, missing `ver` or malformed field → `Result.failure`.
- CORE_API's `SensorFrame`, `SensorFrameParser` and `SensorLineCodec` signatures are unchanged; only the encoded string changes.

## Consequences

**Positive**

- One documented format across parser, bridge, kit and tests.
- Version and checksum make evolution and corruption detectable without a second protocol.
- Comma/equals is trivial to log and inspect on a bench.

**Negative / risks**

- XOR is not a strong error-detecting code; it catches truncation/typos, not adversarial input. Acceptable for a local sensor link, not a security control.
- Adding a field requires a `ver` decision; unknown-key tolerance reduces the need to bump.
- Any existing prototype capture is invalid; none is claimed.

## Alternatives

| Alternative | Why not |
|---|---|
| Keep pipes | Contradicts the product requirement; no implementation benefit |
| JSON | Heavier on BLE, more parsing/allocation on ESP32, harder to hand-inspect |
| Binary frames | Better density, but premature for a 2–5 Hz sensor line and harder to debug |
| No version/checksum | Cannot evolve or detect corruption; tests would be weaker |

## Revisit trigger

- A binary/framed protocol is needed for higher rates (e.g., HUD or direct CAN at scale).
- A second device class needs authenticated frames (then add signing/HMAC, not a stronger XOR).

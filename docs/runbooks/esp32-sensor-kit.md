# Runbook — ESP32 sensor kit (VKitchen Rider)

**Status:** design/bench plan only. No sensor kit exists, no firmware has been flashed, no bike has been instrumented.
**Applies to:** VKitchen Rider (two-wheeler), starting with the 2016 Jupiter that has **no ECU** (`kitchen/raw/esp32-1.md:21`; `docs/recon/idea.md` §2).
**Related:** [ARCHITECTURE](../architecture/ARCHITECTURE.md) §2, §6.3, §11, [ADR-0002](../adr/0002-transport-abstraction.md), [TEST_PLAN](../sdlc/TEST_PLAN.md) §9.2.

> **Everything below is provisional.** The recon contains no pinout, BOM, enclosure or sensor model for a bike kit. Values marked `[PROVISIONAL]` must be verified on the bench before a road test. The bike must remain fully functional if the kit is removed or loses power.

---

## 1. Why a sensor kit

The Rider line must not assume OBD. The 2016 Jupiter is an analog scooter with no ECU; the recon's second vehicle context is explicitly non-OBD (`kitchen/raw/esp32-1.md:21-38`; `docs/recon/idea.md` §2, §10.2/U4). Modern bikes with OBD may use the ELM327 source instead, but that is optional, not the default.

The kit provides the Rider metric set:

| Metric | Source (provisional) | Notes |
|---|---|---|
| Speed | Hall/reed wheel sensor | Calibrated wheel circumference |
| RPM | Optional inductive pickup, or absent | Never assume; show "not supported" |
| Engine temperature | NTC/DS18B20 on cylinder head | Range 0–150 °C; heat-rated probe |
| Battery voltage | Resistor divider on 12 V rail | Fused, clamped, calibrated |
| Lean angle | MPU6050 IMU | Filtered, zero-calibrated; not safety-rated |
| Odometer | Wheel pulses × circumference | GPS optional later |

---

## 2. Provisional bill of materials

| Item | Role | Provisional notes |
|---|---|---|
| ESP32-S3-N16R8 | MCU + BLE | Named in the source (`kitchen/raw/esp32-1.md:21`); BLE only, no Classic |
| Hall-effect sensor + magnet (or reed switch) | Wheel speed | Gap and mounting must be vibration-proof; reed is cheaper but bounces |
| NTC thermistor (or DS18B20) | Engine temperature | Must survive head temperatures; probe clamp, not adhesive only |
| Resistor divider + clamp | Battery voltage | 12 V → ADC range; protect against load dump |
| MPU6050 | Lean/IMU | Named in the source (`kitchen/raw/esp32-1.md:20,32`); I²C; calibrate offsets |
| Optional GPS | Odometer backup/phase 2 | Battery and privacy cost; not required for v1 |
| 12 V→5 V buck, fuse, TVS, reverse-polarity protection | Power | Automotive rail is not a bench supply |
| IP-rated enclosure, connectors, strain relief | Install | Hidden, removable, vibration-tolerant |

No prices are asserted here; the source's INR figures are for its own accessory list, not this kit (`docs/recon/idea.md` §5.4).

---

## 3. Wiring (provisional)

```text
 12 V bike rail ──► fuse 1 A ──► TVS/reverse protection ──► buck 12→5 V ──► 5 V
       │                                                                    │
       ├──► divider (1:5) ──► ADC (battery)                                 │
       │                                                                    ▼
 wheel sensor ──► GPIO interrupt (pull-up)                          ┌──────────────┐
 NTC/DS18B20 ──► ADC / 1-Wire                                       │  ESP32-S3    │
 MPU6050 ──► I²C (SDA/SCL)                                          │  BLE UART    │
 optional RPM pickup ──► opto/conditioner ──► GPIO (if used)         └──────┬───────┘
                                                                            │ VK1 2 Hz
                                                                     phone / watch
```

- GPIO numbers are **not fixed** here; record them in the firmware README when the board is chosen. Avoid strapping pins and ADC2 while Wi-Fi is active.
- Use a common ground; keep sensor grounds separate from high-current lighting grounds where possible.
- Shield/route cables away from the ignition coil, spark plug lead and brake lines. Do not drill load-bearing frame members or brake components.
- The wheel sensor must not foul the tire, brake disc, fork or swingarm at full suspension travel.

### 3.1 Power cautions

- Fuse the feed; add reverse-polarity and load-dump/TVS protection.
- The buck must tolerate cranking/charging swings; measure idle and revving voltages before connecting the MCU.
- Keep quiescent current low if the kit stays powered when the bike is off; a switched feed is preferred in v1.
- Disconnect the battery before wiring. No live work.
- Enclosure: heat (near engine/exhaust), water, vibration and cable strain are the failure modes, not the MCU.

---

## 4. VK1 fields and rate

```text
VK1,ver=1,seq=1,t=1700000000000,spd=42.5,rpm=2100,tmp=88,bat=12.4,lean=-12.3,odo=12345.6*10\n
```

| Key | Unit | Notes |
|---|---|---|
| `ver` | — | Protocol version; mandatory |
| `seq` | — | Monotonic; duplicates dropped |
| `t` | epoch ms | Source timestamp; the app also uses arrival time for staleness |
| `spd` | km/h | Calibrated |
| `rpm` | rpm | Omit if unsupported |
| `tmp` | °C | Engine temperature |
| `bat` | V | Calibrated divider |
| `lean` | degrees | Signed, filtered, zeroed |
| `odo` | km | Accumulated; may be omitted if not yet valid |
| `cool`, `intake`, `thr`, `frate`, `flevel`, `load`, `maf`, `stft`, `ltft` | °C / % / L/h / g/s | Optional; ignored by the Rider UI unless configured |

- **Rate: 2 Hz maximum** (PRD R-05). The app caps publication at 2 Hz regardless of source rate.
- Checksum: XOR of bytes before `*`, two uppercase hex digits.
- Missing key = unsupported; a malformed field fails the line; an out-of-range value is dropped/flagged by the consumer (v0.1 has no quality field).
- Capabilities are inferred from present keys: omit `rpm`/`lean` and the app hides them; there is no `HELLO` in v0.1.

UUIDs are the same provisional BLE UART service as the bridge (ARCHITECTURE §6.3); do not reuse HUR AA relay UUIDs.

---

## 5. Calibration

### 5.1 Wheel circumference

1. Mark the tire and the ground; sit the bike upright with normal load.
2. Roll exactly 10 wheel revolutions in a straight line.
3. Measure the distance in millimetres; circumference = distance / 10.
4. Enter it in the app; verify against a GPS/known distance over ≥ 1 km (target error ≤ 2%).

### 5.2 IMU zero and lean

1. Park on level ground, bike upright, stationary.
2. Run "zero lean"; store gyro/accel offsets.
3. Verify at 0°, 15° and 30° against a phone/gauge; target ±2°.
4. Re-check after 24 h and after a ride; drift beyond ±2° requires recalibration (and may indicate a loose mount).

### 5.3 Battery divider

1. Measure the battery with a multimeter at rest and with the engine running.
2. Compare with the app's raw reading; adjust the divider ratio/offset.
3. Bench-verify at 12.0 V, 12.6 V and 13.8 V with a current-limited supply.

### 5.4 Engine temperature

1. Use a reference probe in a controlled bath (not a hot engine) at two points.
2. Fit offset/slope; verify at ambient and warm.
3. On the bike, confirm the probe is in good thermal contact and the cable is heat-rated.

---

## 6. Bench validation checklist

- [ ] First valid frame with `ver=1`; app connects and shows only supported metrics.
- [ ] 10 wheel revolutions by hand produce the expected distance (± 2%).
- [ ] Reference bath temperatures match within ± 2 °C after calibration.
- [ ] Battery supply at 12.0/12.6/13.8 V matches a multimeter within ± 0.1 V.
- [ ] Static lean at 0/15/30° matches within ± 2°; zero survives restart.
- [ ] Sensor disconnect: app marks stale within 3 s; receipt omits/leaves missing values null.
- [ ] Bad checksum/version/malformed frames are rejected; out-of-range fields are flagged by the consumer, not fabricated.
- [ ] 1-hour 2 Hz soak: no reset, no memory growth, packet loss recorded.
- [ ] Power cut/restore: clean reconnect, no duplicate odometer jump.
- [ ] No OBD dependency: kit works with the bike's ECU absent (it is).
- [ ] Enclosure temperature and vibration check on a stationary running bike.

Only then a low-speed private-area test, with the safety preconditions in TEST_PLAN §9. No public-road test until the kit is mechanically secure and removable without tools left on the bike.

---

## 7. Optional RPM and OBD paths

- **RPM pickup (provisional):** an inductive/clamp pickup on the spark plug lead through a conditioner/opto-isolator. Never connect the ignition high-voltage side directly to the MCU. If the signal is unreliable, omit RPM; the Rider UI supports "not supported".
- **OBD on a modern bike:** if the bike exposes OBD-II, the ELM327 source can provide RPM/coolant-like data. This does not change the Rider contract; capabilities decide what is shown.
- **GPS odometer:** phase 2; battery and privacy cost; wheel odometry remains the primary source.

---

## 8. Installation and fail-safe

- The bike must run and charge exactly as before with the kit removed.
- No cutting the factory harness; use a fused accessory feed and removable connectors.
- Secure every cable with strain relief; nothing may touch the wheel, brake, suspension or steering.
- Keep the enclosure away from exhaust/engine heat and water ingress; test in rain only after bench confidence.
- Do not present lean angle as a safety or performance measurement; it is an informational, calibrated estimate.

---

## 9. Troubleshooting

| Symptom | Check |
|---|---|
| No speed | Magnet gap, sensor orientation, pull-up, interrupt wiring |
| Speed doubles/halves | Magnets per revolution and wheel circumference setting |
| Temperature implausible | Probe contact, NTC table, ADC reference, cable heat damage |
| Voltage offset | Divider ratio, ground offset, ADC calibration |
| Lean drifts | Mount rigidity, gyro bias, zero calibration, vibration |
| Odometer jumps | Duplicate pulses, reboot handling, seq/odometer persistence |
| Link drops when engine runs | EMI, antenna placement, ground loop, supply droop |
| Watch and phone conflict | Single-central policy; expect `Busy` on the second |

---

## 10. Safety

This kit is not a certified instrument, not an ADAS sensor, and not a substitute for the bike's controls or the rider's judgment. Do not look at the watch while riding; use haptics/glances only. If the kit interferes with the bike in any way, remove it and restore the stock configuration.

# Kitchen Recon — Product Idea

**Status:** recon only. No code, no schematic, no build has been produced.
**Source of intent:** `kitchen/raw/esp32-1.md` (49 lines, 8,794 B), read in full.
**Workspace root:** `/Users/aaykumar/Documents/Self/code/oss/headunits`
**Companion document:** `kitchen/docs/recon/reuse.md` (asset inventory, licenses, reuse verdicts).

## Citation convention

- Claims about the idea cite `kitchen/raw/esp32-1.md` by line.
- Claims about sibling projects cite their path; absolute paths for every candidate asset are in `reuse.md`.
- Engineering assumptions that are **not** stated in any workspace file are marked `[ASSUMPTION]` and listed again in §10.3, because they must be verified before they become architecture.
- The source is a brainstorm, not a specification. Where it contradicts itself, this document records both readings rather than silently choosing one.
- Statements labeled “recon”, “suggested”, or “recommendation” are judgments, not source claims. Engineering assumptions are marked `[ASSUMPTION]`.

---

## 1. Executive summary

The raw note proposes one product in two voices: an ESP32-S3-N16R8 module hidden in a vehicle that reads OBD-II data and drives accessories, with a phone (and possibly a watch) as the user surface. It opens with a 2016 Honda Amaze S MT and a ₹150 CAN transceiver on the OBD-II port (`kitchen/raw/esp32-1.md:1-2`), then switches mid-document to a 2016 Jupiter scooter (`kitchen/raw/esp32-1.md:21`) and lists seven scooter features (`kitchen/raw/esp32-1.md:22-36`), before returning to Amaze-specific audio and air-conditioning ideas (`kitchen/raw/esp32-1.md:39-49`).

The coherent product underneath the two lists is:

> A fail-safe, read-only vehicle telemetry and accessory controller that adds early diagnostics, driver feedback, a windshield HUD, and comfort/safety automations to an older car — without cutting factory wiring or touching the instrument cluster.

Three findings dominate the recon:

1. **The OBD access method is undecided.** The note says “CAN transceiver” (`kitchen/raw/esp32-1.md:2`). It never mentions ELM327. The sibling Android code assumes an ELM327 adapter over BLE or Wi-Fi/TCP (`headunit-revived/app/src/main/java/com/andrerinas/openheadunit/obd/protocol/transport/ObdTransportFactory.kt`). Direct CAN and ELM327 are different products with different firmware, wiring, cost, and risk.
2. **The phone link is undecided.** The note uses BLE for live phone interaction (`kitchen/raw/esp32-1.md:12`) and Wi-Fi for home sync (`kitchen/raw/esp32-1.md:9`), but never defines a protocol or says whether the ESP32 is a BLE peripheral, central, or both.
3. **The watch does not exist in the source.** No workspace file proposes a watch app, and no Wear OS module or asset exists in the inspected repos (see §10.1, U3). “Watch standalone vs paired” is therefore a new product decision, not a recovered requirement.

The recommended framing for the next phase is a **staged, read-only MVP**: OBD telemetry → coolant/battery/DTC alerts → HUD and trip log, validated first with a phone and a known ELM327 adapter, then moved onto the ESP32. Relay-driven comfort features (AC cut, auto-climate, seat popper, lighting) should not be in the first build because they are the highest-consequence, least-specified part of the note.

---

## 2. Provenance and source quality

| Item | Observation | Citation |
|---|---|---|
| Raw idea | 49 lines, unstructured prose, two vehicle contexts, no headings, no BOM, no pinout, no protocol | `kitchen/raw/esp32-1.md` |
| First context | 2016 Honda Amaze S MT, ECU, OBD-II under the steering column, manual transmission | `kitchen/raw/esp32-1.md:1-20` |
| Second context | 2016 Jupiter analog scooter, no ECU, handlebar/seat/lighting features | `kitchen/raw/esp32-1.md:21-38` |
| Third context | Amaze audio and manual AC | `kitchen/raw/esp32-1.md:39-49` |
| Hardware named | ESP32-S3-N16R8, 8 MB PSRAM, BLE 5.0, 16 MB flash | `kitchen/raw/esp32-1.md:9,21` |
| OBD hardware named | ₹150 CAN transceiver, read-only, plugged into OBD-II | `kitchen/raw/esp32-1.md:2` |
| Phone link named | BLE (live/nav), Wi-Fi (home sync), SIM module (optional alert path) | `kitchen/raw/esp32-1.md:9,12,20` |
| Watch | Not mentioned anywhere | whole-file read of `kitchen/raw/esp32-1.md`; grep result in §10.1/U3 |
| ELM327 | Not mentioned anywhere | whole-file read of `kitchen/raw/esp32-1.md` |
| SPP / Classic Bluetooth | Not mentioned anywhere | whole-file read of `kitchen/raw/esp32-1.md` |
| Schematics / BOM / firmware | None in `kitchen/` | `kitchen/` contains `raw/esp32-1.md` and `docs/recon/`; no schematic, BOM, or firmware file was found |
| Adjacent note | `raw/fast_resp.md` is an AGL/Qt HUD architecture answer, not a vehicle idea; no license file in `raw/` | `raw/fast_resp.md:1-5`; `raw/` directory listing |

One reading of the first and twenty-first lines together is that this is a **migration memo**: the same ESP32-S3 moves from the 2016 Jupiter to the 2016 Amaze, and the Jupiter list is legacy. Under that reading, the Amaze is the target and the scooter features are a reservoir of transferable ideas (haptics, radar, lighting), not a second product. That reading is plausible but not stated; U4 keeps the question open.

The note reads like a model-generated brainstorm: it mixes “your ESP32-S3” with a scooter that has no ECU, and it repeats the blind-spot radar idea in both lists (`kitchen/raw/esp32-1.md:15,22-23`). It should be treated as a **feature reservoir**, not a backlog with priorities.

---

## 3. Product intent

### 3.1 Problem

A 2016 Amaze S MT has an ECU and an OBD-II port but a minimal cluster: the coolant gauge is effectively a blue/red warning light, and a check-engine light gives no explanation (`kitchen/raw/esp32-1.md:4-5`). The owner wants modern-car information and conveniences without replacing the stock cluster or cutting factory harnesses (`kitchen/raw/esp32-1.md:1-2,10`).

### 3.2 Target user

The owner-driver of an older, manual-transmission car who is comfortable with DIY electronics and wants:
- early warning before damage (`kitchen/raw/esp32-1.md:4-5,19`),
- better mileage and driving feedback (`kitchen/raw/esp32-1.md:6-9`),
- less distraction and more safety awareness (`kitchen/raw/esp32-1.md:10-17`),
- luxury-car conveniences on a budget (`kitchen/raw/esp32-1.md:18-20,39-49`).

The note is written in the second person (“your ESP32”, “your Amaze”), which confirms a single-owner, install-it-yourself product rather than a fleet product (`kitchen/raw/esp32-1.md:1-2`).

### 3.3 Value proposition

| Value | What the product does | Source |
|---|---|---|
| Prevent damage | Exact coolant °C, alert before the stock red light; battery/alternator health | `kitchen/raw/esp32-1.md:4,19` |
| Avoid overcharging | Read DTCs and push a plain-English explanation to the phone | `kitchen/raw/esp32-1.md:5` |
| Save fuel | Shift coach from RPM/speed/load/throttle; trip and idle logging | `kitchen/raw/esp32-1.md:6-9` |
| Reduce distraction | Windshield HUD for speed, coolant, and navigation arrows; haptic cues | `kitchen/raw/esp32-1.md:10-13,24-25,38` |
| Add safety | Blind-spot radar, overspeed chime, parking impact/tow alert | `kitchen/raw/esp32-1.md:15,17,20` |
| Add comfort | Speed-sensitive volume, reverse mute, auto-climate, AC cut on overtake, auto-dry | `kitchen/raw/esp32-1.md:41-49` |

### 3.4 Non-goals (derived, not stated)

These are recon judgments, not source claims:
- **Not a replacement instrument cluster.** The note explicitly keeps the stock cluster untouched (`kitchen/raw/esp32-1.md:10`).
- **Not engine tuning or ECU flashing.** The OBD link is described as read-only (`kitchen/raw/esp32-1.md:2`).
- **Not a safety-certified ADAS.** The blind-spot and impact features are driver aids, not homologated systems (`kitchen/raw/esp32-1.md:15,20`).
- **Not a full head unit.** The note uses a small OLED/LED bar, not a tablet or Android Auto screen (`kitchen/raw/esp32-1.md:11`).
- **Not a universal product (yet).** Every concrete detail is Amaze-specific (`kitchen/raw/esp32-1.md:1,40,46,48`).

---

## 4. Feature inventory

The source’s numbered ideas decompose into 22 feature rows (the blind-spot radar appears twice and is counted once; F22 groups the telematics items). “Vehicle” records which context the line belongs to; “Phase” is the recon’s suggested staging, not a source claim.

| ID | Feature | Vehicle | What the source says | Source | Suggested phase |
|---|---|---|---|---|---|
| F1 | Coolant temperature + early overheat alert | Amaze | Exact °C; alert above 98 °C | `kitchen/raw/esp32-1.md:4` | MVP |
| F2 | DTC reader + plain-English explanation | Amaze | Read exact DTC; push explanation to phone | `kitchen/raw/esp32-1.md:5` | MVP |
| F3 | Manual-transmission shift / eco coach | Amaze | RPM, speed, load, throttle; green upshift LED, red when lugging | `kitchen/raw/esp32-1.md:6-8` | 2 |
| F4 | Trip and mileage logger | Amaze | Fuel, idle time, distance to 16 MB flash; sync over Wi-Fi | `kitchen/raw/esp32-1.md:9` | MVP |
| F5 | Windshield HUD | Amaze | Speed, coolant, Google Maps turn arrows via BLE; BH1750 auto-dim | `kitchen/raw/esp32-1.md:10-13` | MVP |
| F6 | Blind-spot radar + pillar LEDs | Both | Two HLK-LD2410 behind bumper; amber LEDs in A-pillars | `kitchen/raw/esp32-1.md:15,22-23` | 4 |
| F7 | Cabin air quality / drowsiness guard | Amaze | CO2/VOC sensor; chime to switch to fresh air | `kitchen/raw/esp32-1.md:16` | 4 |
| F8 | Speed-camera / overspeed chime | Amaze | OBD speed; beep at 60/80 km/h in Delhi camera zones | `kitchen/raw/esp32-1.md:17` | 2 |
| F9 | Battery / alternator health | Amaze | Cranking voltage drop every morning; warn weeks early | `kitchen/raw/esp32-1.md:19` | MVP |
| F10 | Parking impact / tow alert | Amaze | MPU6050 in hidden OBD box; timestamp + phone alert | `kitchen/raw/esp32-1.md:20` | 4 |
| F11 | Haptic handlebar navigation | Jupiter | Left/right coin motors for turns; both pulse for blind spot | `kitchen/raw/esp32-1.md:24-25` | 2 (car: seat/steering) |
| F12 | Welcome lighting + adaptive brake light | Jupiter | WS2812B sweep within 3 m of phone; F1-style strobe on hard decel | `kitchen/raw/esp32-1.md:26-28` | Defer |
| F13 | Electronic seat popper | Jupiter | 12 V actuator parallel to cable; capacitive touch/phone; key still works | `kitchen/raw/esp32-1.md:29-30` | Defer |
| F14 | Lean-angle / pothole heatmap | Jupiter | IMU + GPS to flash; Wi-Fi dashboard; route color-coded | `kitchen/raw/esp32-1.md:31-32` | Defer |
| F15 | Auto-canceling turn-signal reminder | Jupiter | IMU detects completed turn; blinker >10 s → chirp/haptic | `kitchen/raw/esp32-1.md:33-34` | Defer |
| F16 | Hidden gesture / combo-switch shortcuts | Jupiter | Read pass-light/horn via optocoupler; double-tap/long-press webhook | `kitchen/raw/esp32-1.md:35-36` | Defer |
| F17 | Steering-column haptics | Amaze | 12 V eccentric motor under shroud/seat for blind-spot, overspeed, turn cues | `kitchen/raw/esp32-1.md:38` | 2 |
| F18 | Music Dash | Amaze | Speed-sensitive volume, reverse auto-mute, gesture shortcut; parallel to stock buttons | `kitchen/raw/esp32-1.md:39-44` | 3 |
| F19 | DIY automatic climate control | Amaze | BME280; AC cycles at 23 °C / 24.5 °C | `kitchen/raw/esp32-1.md:45-47` | 3 |
| F20 | “Overtake Boost” WOT AC cut | Amaze | Throttle >85 % → cut AC compressor 6 s → re-engage | `kitchen/raw/esp32-1.md:48` | 3 |
| F21 | Post-drive mold prevention | Amaze | Blower speed 1 for 60 s after ignition off if battery >12.4 V | `kitchen/raw/esp32-1.md:49` | 3 |
| F22 | Telematics / Honda Connect clone | Amaze | Battery health + impact/tow + optional SIM/Wi-Fi alert | `kitchen/raw/esp32-1.md:18-20` | 4 |

**Duplication and conflict notes**
- F6 and the Jupiter blind-spot idea are the same sensor concept (`kitchen/raw/esp32-1.md:15,22-23`).
- F11’s handlebar motors have no direct Amaze analogue; F17 is the car-safe alternative the note itself proposes (`kitchen/raw/esp32-1.md:38`).
- F12–F16 are scooter-only in the source; carrying them to a car is an inference, not a requirement (`kitchen/raw/esp32-1.md:26-36`).
- F19–F21 assume the Amaze’s manual AC is a simple electrical switch; the note says to relay the switch signal, not the compressor high-current wire (`kitchen/raw/esp32-1.md:46`).

---

## 5. Hardware topology

### 5.1 Topology as written in the source

```text
                        2016 Honda Amaze S MT (12 V)
                        │
      ┌─────────────────┴──────────────────┐
      │ OBD-II port under steering column  │
      │  (ECU / ABS / airbags on bus)      │
      └─────────────────┬──────────────────┘
                        │  ₹150 CAN transceiver, "read-only"
                        │  (source: kitchen/raw/esp32-1.md:2)
                        ▼
              ┌─────────────────────┐
              │ ESP32-S3-N16R8      │
              │ 8 MB PSRAM          │
              │ 16 MB flash         │
              │ BLE 5.0 + Wi-Fi     │
              │ (kitchen/raw/esp32-1.md:9,21)   │
              └───┬───────┬─────┬───┘
                  │       │     │
     BLE 5.0      │       │     │   Wi-Fi STA (home)
     (live)       │       │     │   (trip sync)
                  ▼       │     ▼
              ┌───────┐   │   ┌──────────────┐
              │ Phone │   │   │ Home router /│
              │ (HUD  │   │   │ local dash   │
              │  nav, │   │   └──────────────┘
              │ alerts│   │
              └───────┘   │
                          │ GPIO / UART / I2C / ADC
                          ▼
      ┌─────────────────────────────────────────────────────┐
      │ Accessories named in the note                       │
      │  • RGB shift LED / OLED / LED-bar HUD (F3,F5)       │
      │  • BH1750 ambient light (F5)                        │
      │  • WS2812B strip (F12)                              │
      │  • 2× HLK-LD2410 mmWave radar (F6)                  │
      │  • MPU6050 IMU (F10,F14,F15)                        │
      │  • BME280 + CO2/VOC sensor (F7,F19)                 │
      │  • Piezo buzzer + vibration motors (F8,F11,F15,F17) │
      │  • Relay on AC switch signal (F19,F20,F21)          │
      │  • Optocouplers: reverse light, steering buttons,   │
      │    pass-light/horn (F16,F18)                        │
      │  • 12 V seat actuator + capacitive touch (F13)      │
      └─────────────────────────────────────────────────────┘

      Watch: not present in the source or in any inspected repo (see §10.1/U3).
```

The diagram is deliberately drawn at the **capability** level. The source gives no pin numbers, no power tree, no ground scheme, and no enclosure (`kitchen/raw/esp32-1.md:1-49`).

### 5.2 The central fork: direct CAN vs ELM327

The source says “CAN transceiver” (`kitchen/raw/esp32-1.md:2`). The sibling Android projects implement an **ELM327** protocol layer instead (`headunit-revived/plans/obd-smartcar/SPEC.md:1-10`; `headunit-revived/app/src/main/java/com/andrerinas/openheadunit/obd/protocol/Elm327Init.kt:1-12`). These are not interchangeable:

| Option | Signal path | Who implements OBD? | What it buys | What it costs / risks | Workspace evidence |
|---|---|---|---|---|---|
| **A. Direct CAN** (source wording) | OBD-II pins → CAN transceiver → ESP32 CAN peripheral | ESP32 firmware: ISO-TP + SAE J1979 requests, multi-frame, DTC parsing | Cheapest BOM; fastest raw data; no adapter clone risk; can be truly listen-only | Most firmware work; bus/termination/protection design; easy to disturb the bus if not isolated; no proven code in workspace | `kitchen/raw/esp32-1.md:2`; no ESP32 CAN/ISO-TP firmware in the workspace (pad5 has only a host-side ELM327 response parser: `open-headunit-pad5/app/src/main/java/com/andrerinas/openheadunit/obd/Elm327Parser.kt`) |
| **B. ELM327 wired to ESP32** | OBD-II → ELM327 module → UART → ESP32 | ELM327 firmware; ESP32 sends AT/PID strings | Proven protocol; DTC support; ESP32 stays simple; adapter isolates the bus | Extra module, space, 12 V feed; clone quality; UART level shifting; adapter may be BLE-only with no UART pads | ELM327 command tables exist (`headunit-revived/app/src/main/java/com/andrerinas/openheadunit/obd/protocol/Elm327Init.kt`); no ESP32-side UART bridge exists |
| **C. ELM327 wireless to phone** | OBD-II → ELM327 → BLE or Wi-Fi/TCP → phone; phone ↔ ESP32 over BLE | Phone app (existing HUR OBD layer) | Reuses the most complete OBD code; no automotive wiring on ESP32; fastest prototype | Phone must be present; two radios; latency; AGPL obligations if HUR code is reused | `headunit-revived/app/src/main/java/com/andrerinas/openheadunit/obd/protocol/transport/BleObdTransport.kt`; `headunit-revived/app/src/main/java/com/andrerinas/openheadunit/obd/protocol/transport/TcpObdTransport.kt`; `headunit-revived/app/src/main/java/com/andrerinas/openheadunit/obd/protocol/transport/ObdTransportFactory.kt` |
| **D. ELM327 Classic SPP to phone** | OBD-II → ELM327 (Classic) → phone SPP | Phone app; new SPP transport | Works with common cheap Classic ELM327 adapters | No SPP transport in HUR OBD; ESP32-S3 documented as BLE 5.0 (`kitchen/raw/esp32-1.md:21`), with no Classic/SPP support documented, so the ESP32 cannot be assumed to be the SPP endpoint; unverified | `headunit-revived/app/src/main/java/com/andrerinas/openheadunit/obd/protocol/transport/ObdTransportFactory.kt` constructs only BLE/TCP; `README.md:108` mentions RFCOMM only for CarPlay iAP2 |
| **E. Phone-only MVP** | OBD-II → ELM327 → phone; no ESP32 | Phone app | Validates the product hypothesis in days; no custom hardware; uses HUR directly | No HUD/relay/radar; phone-only; still needs an adapter | `headunit-revived/app/src/main/java/com/andrerinas/openheadunit/obd/ui/ObdGaugeActivity.kt`; `open-headunit-pad5/app/src/main/java/com/andrerinas/openheadunit/view/PerformanceOverlay.kt` |

**Wiring-level implications** (these are engineering implications, not source facts; pin numbers and levels are `[ASSUMPTION]`s to verify in §10.3):

- **A — direct CAN:** OBD-II +12 V and ground → fuse/protection → buck → ESP32; CAN-H/CAN-L → 3.3 V CAN transceiver → ESP32 CAN RX/TX; termination, common-mode choke, and TVS protection; transceiver in listen-only mode. The note gives none of this (`kitchen/raw/esp32-1.md:2`).
- **B — ELM327 UART:** ELM327 board TX/RX/GND/VCC → ESP32 UART; level-shift if the adapter is 5 V; power the adapter from the OBD rail or a protected buck; verify the adapter actually exposes UART pads (many cheap BLE/Wi-Fi adapters do not).
- **C/D — wireless ELM327:** no ESP32-to-OBD wiring at all; the phone owns the adapter. The ESP32 only needs protected 12 V power and its BLE/Wi-Fi link to the phone. This is the lowest electrical risk and the highest phone dependency.

**Recon recommendation:** prototype with **E**, specify **B or C** for the first ESP32 build, and treat **A** as a later optimization only if the firmware team can own ISO-TP and the electrical design. Do not start with **A** unless the direct-CAN risk is explicitly accepted. Direct CAN is the source’s wording, but it is the highest-engineering-risk path and has zero reusable code in the workspace.

### 5.3 Transport matrix

| Link | Role in the idea | Source | Workspace support | Caveat to verify |
|---|---|---|---|---|
| BLE 5.0, phone ↔ ESP32 | Live nav arrows, alerts, config | `kitchen/raw/esp32-1.md:12,21` | Android BLE GATT central in `headunit-revived/app/src/main/java/com/andrerinas/openheadunit/obd/protocol/transport/BleObdTransport.kt` and `headunit-revived/app/src/main/java/com/andrerinas/openheadunit/connection/wifi/modes/nativeaa/esp32/Esp32RelayClient.kt`; no ESP32 BLE peripheral firmware in workspace | GATT service/characteristic design, MTU, bonding, reconnect, iOS/Android differences |
| Wi-Fi STA, ESP32 → home router | Trip upload, local dashboard | `kitchen/raw/esp32-1.md:9` | No sync code in workspace; HUR’s TCP transport is ELM327 TCP, not a sync protocol (`headunit-revived/app/src/main/java/com/andrerinas/openheadunit/obd/protocol/transport/TcpObdTransport.kt:15-20`) | Provisioning, credentials, retry, storage format |
| Wi-Fi TCP, phone ↔ ELM327 | ELM327 over Wi-Fi, port 35000 | Not in idea | `TcpObdTransport.kt` defaults to 35000 (`DEFAULT_PORT`) | Adapter AP vs home STA; phone may lose internet |
| Classic SPP, phone ↔ ELM327 | Common cheap adapter path | Not in idea | No OBD SPP transport in HUR or pad5 (`ObdTransportFactory.kt` only BLE/TCP) | ESP32-S3 cannot be the SPP endpoint if it is BLE-only; phone must own it |
| Direct CAN, ESP32 ↔ OBD-II | Source’s primary path | `kitchen/raw/esp32-1.md:2` | No CAN/ISO-TP code in workspace | Transceiver, termination, listen-only, ISO-TP, PID support, 12 V protection |
| USB serial | Bench/debug only | Not in idea | TCG dial firmware uses USB HID/CDC (`TrailCurrentGodwit/dial-common/README.md:23-31`) | Not suitable for in-car link |

**Why SPP matters:** the most common low-cost ELM327 adapters are Classic Bluetooth SPP. If the product standardizes on one of those, the phone must own the link, because the idea’s ESP32-S3 is documented as BLE 5.0 (`kitchen/raw/esp32-1.md:21`), with no Classic/SPP support documented. That is consistent with HUR’s ESP32 relay being explicitly an **original ESP32** (`headunit-revived/README.md:57`), not an S3. SPP can therefore only exist **phone↔ELM327**, or would require a different ESP32 variant / relay board; the S3 itself cannot be assumed to be an SPP endpoint. That turns the ESP32 into a BLE accessory controller, not the OBD master. This is a product-shape decision, not a coding detail.

### 5.4 Candidate BOM (as named by the source)

| Component | Role | Source | Model status | Notes |
|---|---|---|---|---|
| ESP32-S3-N16R8 | Main MCU | `kitchen/raw/esp32-1.md:21` | Named | 8 MB PSRAM, 16 MB flash, BLE 5.0 |
| CAN transceiver | OBD physical layer | `kitchen/raw/esp32-1.md:2` | Unspecified, ₹150 | Needs a CAN controller; protection/termination not specified |
| BH1750 | Ambient light for HUD dimming | `kitchen/raw/esp32-1.md:13` | Named, ₹40 | I2C |
| WS2812B strip | Welcome/brake lighting | `kitchen/raw/esp32-1.md:27` | Named | 5 V, current budget |
| HLK-LD2410 ×2 | Blind-spot radar | `kitchen/raw/esp32-1.md:15,23` | Named | UART; through-plastic mounting |
| MPU6050 | Impact, lean, brake, turn detection | `kitchen/raw/esp32-1.md:20,28,32,34` | Named | I2C; vibration/offset calibration |
| BME280 | Cabin temperature/humidity | `kitchen/raw/esp32-1.md:47` | Named, ₹150 | I2C |
| CO2/VOC sensor | Cabin air quality | `kitchen/raw/esp32-1.md:16` | Unspecified | Model and calibration missing |
| Piezo buzzer | Overspeed/turn chime | `kitchen/raw/esp32-1.md:17,34` | Unspecified | Drive from GPIO/timer |
| Coin vibration motors / 12 V eccentric motor | Haptics | `kitchen/raw/esp32-1.md:24,38` | Unspecified | Driver circuit missing |
| Digital potentiometer | Steering-button resistance emulation | `kitchen/raw/esp32-1.md:40` | Unspecified, ₹80 | Or optocouplers + resistors |
| Optocouplers | Reverse light, steering buttons, pass-light/horn | `kitchen/raw/esp32-1.md:36,40,42` | Unspecified | Isolation and polarity matter |
| Relay | AC switch signal | `kitchen/raw/esp32-1.md:46` | Unspecified | Must not switch compressor high current |
| 12 V actuator + capacitive touch | Seat popper | `kitchen/raw/esp32-1.md:30` | Unspecified, ₹300 | Mechanical fail-safe required |
| OLED / LED bar / RGB LED | HUD and shift light | `kitchen/raw/esp32-1.md:8,11` | Unspecified | Sunlight readability, night dimming |
| GPS | Lean/pothole map | `kitchen/raw/esp32-1.md:32` | Unspecified | Phone GPS vs module undecided |
| SIM module | Parking alert without phone/Wi-Fi | `kitchen/raw/esp32-1.md:20` | Optional | Cost, subscription, power |
| Phone | UI, alerts, nav source | `kitchen/raw/esp32-1.md:5,12` | Assumed Android | Platform not stated |
| Watch | Glanceable UI | Not mentioned | Absent | See U3 |

Prices are the source’s INR figures and are indicative only (`kitchen/raw/esp32-1.md:2,13,30,40,47`).

### 5.5 Power and electrical topology (unresolved)

The note implies two incompatible power modes:

- **Ignition-switched behavior:** cranking-voltage logging every morning (F9, `kitchen/raw/esp32-1.md:19`) and auto-dry after ignition off (F21, `kitchen/raw/esp32-1.md:49`) need an ignition sense and a delayed-off timer.
- **Always-on behavior:** parking impact/tow alert (F10, `kitchen/raw/esp32-1.md:20`) needs the MCU or an IMU wake path alive while parked. That is a quiescent-current and battery-protection problem the note does not address.

A workable design must add, at minimum: 12 V → 5 V/3.3 V buck, reverse-polarity and load-dump protection, fuse, ignition-sense divider, deep-sleep/wake (IMU or CAN activity), and a low-voltage cutoff. None of these are in the source; they are `[ASSUMPTION]` items to engineer and test. The only voltage threshold the source gives is 12.4 V for auto-dry (`kitchen/raw/esp32-1.md:49`).

---

## 6. User stories and journeys

Each story is grounded in a source line. “Acceptance” is the recon’s testable translation, not a source claim.

| ID | Story | Trigger and system behavior | Acceptance signal | Source |
|---|---|---|---|---|
| J1 | As the driver, I want an early overheat warning before the stock red light. | Ignition on → read coolant °C → if >98 °C, HUD red + buzzer + phone notification. | Alert appears before the cluster warning; 2 °C hysteresis; stale sensor never alerts. | `kitchen/raw/esp32-1.md:4` |
| J2 | As the driver, I want a check-engine code explained in plain English. | MIL on or periodic Mode 03/07 → decode DTC → push code + description to phone. | Code and description shown; pending vs confirmed distinguished; no clear without user action. | `kitchen/raw/esp32-1.md:5` |
| J3 | As a manual driver, I want a shift cue that improves mileage. | Live RPM/speed/load/throttle → RGB LED green at optimal upshift, red when lugging. | Cue updates <100 ms; thresholds configurable; dims at night. | `kitchen/raw/esp32-1.md:6-8` |
| J4 | As the owner, I want a trip log without manual bookkeeping. | Ignition on/off → log fuel, idle, distance to flash → sync over home Wi-Fi. | Trip survives power loss; no duplicates; flash wear bounded. | `kitchen/raw/esp32-1.md:9` |
| J5 | As the driver, I want speed, coolant, and turn arrows in my line of sight. | Phone route → BLE turn arrows + OBD speed/coolant → windshield HUD; BH1750 dims. | Arrow latency <300 ms; readable in sun; auto-dim at night. | `kitchen/raw/esp32-1.md:10-13` |
| J6 | As the driver, I want a blind-spot warning without looking down. | mmWave radar detects vehicle → amber A-pillar LED + haptic pulse. | Detection 0.2–5 m; <200 ms; no false alert in rain; both sides independent. | `kitchen/raw/esp32-1.md:15,23,38` |
| J7 | As the driver, I want a chime when I exceed a camera-zone limit. | OBD speed crosses 60/80 km/h → gentle beep; zone table configurable. | Uses OBD speed, not GPS; hysteresis; mute control. | `kitchen/raw/esp32-1.md:17` |
| J8 | As the owner, I want to know my battery is dying before it strands me. | Every morning → log cranking voltage drop → warn weeks early. | Baseline learned; warning at a configurable sag; no crank-dip false alarm. | `kitchen/raw/esp32-1.md:19` |
| J9 | As the owner, I want to know if someone bumps or tows my parked car. | Parked → IMU wake → timestamp + phone alert (BLE/Wi-Fi/SIM). | Wake from deep sleep; <5 s alert; wind false alarms filtered; battery cutoff. | `kitchen/raw/esp32-1.md:20` |
| J10 | As the driver, I want the AC to cut briefly when I floor it to overtake. | Throttle >85 % → relay opens AC switch signal 6 s → re-engage; monitor coolant. | Relay only on switch signal; fail-safe off; no compressor short-cycle; driver override. | `kitchen/raw/esp32-1.md:48` |
| J11 | As the driver, I want the cabin held at a target temperature. | BME280 vs target → cycle AC at 23 °C / 24.5 °C; manual override. | Hysteresis; no relay chatter; battery-safe. | `kitchen/raw/esp32-1.md:45-47` |
| J12 | As the owner, I want the vents dried after a long AC run. | Ignition off after AC → blower speed 1 for 60 s if battery >12.4 V. | Runs once per trip; aborts on low voltage; no drain. | `kitchen/raw/esp32-1.md:49` |
| J13 | As the driver, I want volume to rise with road noise and mute in reverse. | Speed change → volume pulses; reverse light → mute; restore on exit. | Factory buttons still work; no stuck mute; fail-safe bypass. | `kitchen/raw/esp32-1.md:41-42` |
| J14 | As the rider, I want turn cues I can feel, not see. | Nav instruction → left/right motor; both pulse for blind spot. | Distinguishable patterns; no false turn detection; comfort threshold. | `kitchen/raw/esp32-1.md:24-25,34` |
| J15 | As the owner, I want a watch glance for speed/coolant/alerts. | **Speculative:** watch shows telemetry and alerts. | Undefined until U3 is decided. | No source; see §10.1/U3 |

**Journey notes**
- J1/J2/J8 are the “save money / prevent damage” core; they need the least actuation and the least safety review (`kitchen/raw/esp32-1.md:4-5,19`).
- J5 is the most underspecified: “Google Maps turn arrows … via BLE” (`kitchen/raw/esp32-1.md:12`) does not name an API. `[ASSUMPTION]` Google Maps does not expose a public BLE turn-arrow service, so the phone app would have to derive navigation state from notifications, an accessibility service, or a maps SDK. This is a blocking integration question (U8).
- J10/J11/J12/J13 actuate the car. They are the highest-consequence stories and should be gated behind a separate electrical/safety review (`kitchen/raw/esp32-1.md:41-49`).

---

## 7. Explicit requirements

### 7.1 Functional requirements

Priority is the recon’s suggested staging (`MVP` → `2` → `3` → `4` → `defer`), not a source claim.

| ID | Requirement | Priority | Source |
|---|---|---|---|
| R1 | Read coolant temperature in °C and alert above 98 °C. | MVP | `kitchen/raw/esp32-1.md:4` |
| R2 | Read diagnostic trouble codes and show a plain-English explanation on the phone. | MVP | `kitchen/raw/esp32-1.md:5` |
| R3 | Read RPM, vehicle speed, engine load, and throttle position. | MVP | `kitchen/raw/esp32-1.md:7` |
| R4 | Drive an RGB shift light: green at the ideal upshift, red when lugging. | 2 | `kitchen/raw/esp32-1.md:8` |
| R5 | Log fuel consumption, idle time, and trip distance to 16 MB flash. | MVP | `kitchen/raw/esp32-1.md:9` |
| R6 | Sync logs to the phone/local dashboard over home Wi-Fi. | MVP | `kitchen/raw/esp32-1.md:9` |
| R7 | Project speed, coolant, and navigation turn arrows onto a windshield HUD. | MVP | `kitchen/raw/esp32-1.md:10-12` |
| R8 | Auto-dim the HUD at night with a BH1750 ambient-light sensor. | MVP | `kitchen/raw/esp32-1.md:13` |
| R9 | Read two mmWave radars and drive left/right amber A-pillar LEDs. | 4 | `kitchen/raw/esp32-1.md:15,23` |
| R10 | Read a CO2/VOC sensor and chime to prompt fresh air. | 4 | `kitchen/raw/esp32-1.md:16` |
| R11 | Chime at 60/80 km/h using OBD speed. | 2 | `kitchen/raw/esp32-1.md:17` |
| R12 | Track cranking voltage drop and warn before battery failure. | MVP | `kitchen/raw/esp32-1.md:19` |
| R13 | Detect parking impact/tow with an MPU6050, log time, alert phone. | 4 | `kitchen/raw/esp32-1.md:20` |
| R14 | Run a welcome light sweep when the phone is within 3 m. | Defer | `kitchen/raw/esp32-1.md:27` |
| R15 | Strobe a secondary brake light on hard deceleration. | Defer | `kitchen/raw/esp32-1.md:28` |
| R16 | Pop the seat with a 12 V actuator via touch/phone; key still works. | Defer | `kitchen/raw/esp32-1.md:30` |
| R17 | Log lean angle, G-force, and pothole spikes with IMU + GPS; map on dashboard. | Defer | `kitchen/raw/esp32-1.md:32` |
| R18 | If a turn signal stays on >10 s after a completed turn, chirp/haptic. | 3 | `kitchen/raw/esp32-1.md:34` |
| R19 | Read pass-light/horn gestures via optocoupler; trigger webhook/GPS pin. | Defer | `kitchen/raw/esp32-1.md:36` |
| R20 | Drive a steering-column/seat vibration motor for alerts. | 2 | `kitchen/raw/esp32-1.md:38` |
| R21 | Emulate steering-wheel audio buttons for speed-sensitive volume and reverse mute. | 3 | `kitchen/raw/esp32-1.md:41-43` |
| R22 | Cycle the AC to hold a target cabin temperature (23 °C / 24.5 °C). | 3 | `kitchen/raw/esp32-1.md:47` |
| R23 | Cut the AC for 6 s when throttle >85 %, then re-engage. | 3 | `kitchen/raw/esp32-1.md:48` |
| R24 | Run the blower 60 s after ignition off if battery >12.4 V. | 3 | `kitchen/raw/esp32-1.md:49` |

### 7.2 Non-functional requirements

| ID | Requirement | Source |
|---|---|---|
| N1 | OBD link is read-only; it must never interfere with ECU, ABS, or airbags. | `kitchen/raw/esp32-1.md:2` |
| N2 | Do not cut factory wires or modify the stock instrument cluster. | `kitchen/raw/esp32-1.md:1,10,40` |
| N3 | Fail safe: if the ESP32 loses power, factory buttons, stereo, key, and cluster work normally. | `kitchen/raw/esp32-1.md:30,44` |
| N4 | Relay the AC **switch signal**, not the high-current compressor wire. | `kitchen/raw/esp32-1.md:46` |
| N5 | Hidden installation; radar sees through plastic and is waterproof. | `kitchen/raw/esp32-1.md:20,23` |
| N6 | Use the ESP32-S3-N16R8: 8 MB PSRAM, 16 MB flash, BLE 5.0, Wi-Fi. | `kitchen/raw/esp32-1.md:9,21` |
| N7 | Live phone link over BLE; bulk sync over Wi-Fi. | `kitchen/raw/esp32-1.md:9,12` |
| N8 | Automotive 12 V tolerance, cranking dips, and low-voltage cutoff (12.4 V named). | `kitchen/raw/esp32-1.md:19,49` |
| N9 | HUD must be in the driver’s line of sight and dim at night; no distracting UI. | `kitchen/raw/esp32-1.md:11-13` |
| N10 | Cost targets are consumer-DIY (₹40–₹300 per accessory in the note). | `kitchen/raw/esp32-1.md:2,13,30,40,47` |
| N11 | Speed-camera/overspeed behavior is Delhi-specific and configurable. | `kitchen/raw/esp32-1.md:17` |
| N12 | System must tolerate adapter/phone disconnects and recover automatically. | Inherited from sibling design, not the idea: `headunit-revived/plans/obd-smartcar/SPEC.md:10-20` |

---

## 8. Constraints

### 8.1 Safety constraints

| Constraint | Why it matters | Source |
|---|---|---|
| Read-only OBD / listen-only CAN | A faulty node that ACKs or transmits can disturb the bus; the note explicitly promises no interference with ECU/ABS/airbags. | `kitchen/raw/esp32-1.md:2` |
| No cutting factory wiring | Warranty, resale, and failure isolation. | `kitchen/raw/esp32-1.md:1,10,40` |
| Parallel/fail-safe actuation | The physical key and factory buttons must work if electronics die. | `kitchen/raw/esp32-1.md:30,44` |
| Relay the AC switch signal only | Switching compressor high current is dangerous and outside the note’s intent. | `kitchen/raw/esp32-1.md:46` |
| No safety-critical claims | Blind-spot/impact features are aids, not certified ADAS. | `kitchen/raw/esp32-1.md:15,20` |

### 8.2 Electrical and mechanical constraints

- 12 V automotive rail with cranking dips and load-dump transients; the note only names a 12.4 V threshold (`kitchen/raw/esp32-1.md:49`).
- Hidden packaging in the OBD box/dashboard; radar behind plastic bumper (`kitchen/raw/esp32-1.md:20,23`).
- Heat, vibration, and EMC in the cabin/engine bay; no enclosure or thermal design in the source (`kitchen/raw/esp32-1.md:1-49`).
- Current budget for WS2812B strips, relays, actuators, and haptics; no budget in the source (`kitchen/raw/esp32-1.md:24-30`).
- Quiescent current for parking alert vs battery health; unresolved (see §5.5).

### 8.3 Platform constraints

- ESP32-S3-N16R8 is the named MCU (`kitchen/raw/esp32-1.md:21`).
- The idea documents BLE 5.0 and Wi-Fi, not Classic Bluetooth/SPP (`kitchen/raw/esp32-1.md:21`). Any SPP design needs hardware verification.
- 16 MB flash for logs (`kitchen/raw/esp32-1.md:9`); 8 MB PSRAM for buffering/UI (`kitchen/raw/esp32-1.md:21`).
- Phone platform is not stated; the sibling code is Android/Kotlin (`headunit-revived/app/src/main/java/com/andrerinas/openheadunit/obd/ObdModels.kt`).
- The sibling head-unit app has `minSdk 16`, with BLE gated to API 21+ (`headunit-revived/plans/obd-smartcar/SPEC.md:16`; `headunit-revived/app/src/main/java/com/andrerinas/openheadunit/obd/protocol/transport/ObdTransportFactory.kt:17-21`).

### 8.4 Connectivity constraints

- Live link BLE (`kitchen/raw/esp32-1.md:12`); home sync Wi-Fi (`kitchen/raw/esp32-1.md:9`).
- Optional SIM path for parking alerts when neither phone nor Wi-Fi is present (`kitchen/raw/esp32-1.md:20`).
- No protocol, pairing, or security model in the source (`kitchen/raw/esp32-1.md:1-49`).

### 8.5 Cost constraints

The note repeatedly targets cheap commodity parts: ₹150 CAN transceiver (`kitchen/raw/esp32-1.md:2`), ₹40 BH1750 (`kitchen/raw/esp32-1.md:13`), ₹80 digital potentiometer (`kitchen/raw/esp32-1.md:40`), ₹150 BME280 (`kitchen/raw/esp32-1.md:47`), ₹300 actuator (`kitchen/raw/esp32-1.md:30`). A production BOM must add protection, connectors, enclosure, fusing, and assembly; these are not in the note.

### 8.6 Legal, regulatory, and privacy constraints

- Speed-camera alerts and windshield HUDs are regulated differently by jurisdiction; the note is Delhi-specific (`kitchen/raw/esp32-1.md:17`). `[ASSUMPTION]` Legal review is required before shipping.
- OBD access and emissions-related diagnostics may be regulated; read-only access reduces but does not eliminate risk (`kitchen/raw/esp32-1.md:2`).
- Trip logs, location, and driving behavior are personal data; the note says local dashboard/sync (`kitchen/raw/esp32-1.md:9,32`) but defines no retention or consent model.
- The sibling HUR project is AGPL-3.0 (`headunit-revived/LICENSE`), which has network-use source obligations if its code is reused in a service. See `reuse.md`.

---

## 9. Scope and phasing (recon recommendation)

| Phase | Scope | Why | Exit criteria |
|---|---|---|---|
| **0. Bench validation** | Phone + known ELM327 adapter + HUR OBD layer; if no adapter, pad5’s `open-headunit-pad5/tools/obd_sim.py` TCP simulator (port 35000, profiles and fault injection); ESP32 dev board + BLE notify; no car wiring | Proves the data path and the user value before automotive risk | RPM/speed/coolant/voltage/DTC read reliably; BLE link stable; one alert end-to-end |
| **1. Read-only install** | F1/F2/F4/F5/F9: coolant, DTC, trip log, HUD, battery health | Highest value, lowest actuation risk | 2-week drive with no false critical alerts; logs survive power cycles; HUD readable |
| **2. Driver feedback** | F3/F8/F11/F17: shift light, overspeed, haptics | Still read-only except haptics; improves daily use | Cues are timely and not distracting; disable switch works |
| **3. Comfort actuation** | F18/F19/F20/F21: music, auto-climate, AC cut, auto-dry | Requires relay/optocoupler harness and safety review | Fail-safe bypass proven; no relay chatter; factory behavior intact |
| **4. Sensors/telematics** | F6/F7/F10/F22: blind spot, air quality, impact/tow, telematics | Highest install complexity and false-alarm risk | Sensor calibration; parking-current budget; alert fatigue measured |
| **Defer** | F12/F13/F14/F15/F16: lighting, seat popper, lean/pothole, turn reminder, gestures | Novelty-heavy; weak link to core value; some are scooter-only | Revisit after MVP data |

**License note for Phase 0:** using HUR directly is fine for a private prototype, but if the product will be proprietary, treat HUR as a behavioral reference and clean-room the implementation before any distribution. pad5’s `obd_sim.py` is also AGPL-3.0; use it as an internal bench tool, not a distributed component. See `kitchen/docs/recon/reuse.md` §3 and §8.

**Decision gates**
1. Choose the vehicle and OBD path (U1/U2/U4) before any harness design.
2. Choose watch strategy (U3) before any UI work beyond the phone/HUD.
3. Choose the phone app/license strategy (U6) before reusing HUR/pad5 code.
4. Pass an electrical/safety review before any relay or actuator is connected.

---

## 10. Unknowns

### 10.1 Blocking architecture unknowns

These three must be decided before schematic, firmware architecture, or UI commitments.

#### U1 — Transport type: BLE vs Wi-Fi vs SPP vs direct CAN

| Aspect | Current evidence | Why it blocks |
|---|---|---|
| Source | BLE for live phone interaction (`kitchen/raw/esp32-1.md:12`), Wi-Fi for home sync (`kitchen/raw/esp32-1.md:9`), CAN transceiver for OBD (`kitchen/raw/esp32-1.md:2`) | Three different links are implied, but no protocol, roles, or fallback |
| Sibling code | HUR supports only BLE and TCP for ELM327 (`headunit-revived/app/src/main/java/com/andrerinas/openheadunit/obd/protocol/transport/ObdTransportFactory.kt`; `headunit-revived/app/src/main/java/com/andrerinas/openheadunit/obd/ObdModels.kt` `Kind { BLE, TCP }`) | No SPP implementation to reuse |
| Hardware | ESP32-S3 documented as BLE 5.0 (`kitchen/raw/esp32-1.md:21`); Classic/SPP not documented. HUR’s relay is explicitly an original ESP32 (`headunit-revived/README.md:57`), not an S3. | SPP can only be phone↔ELM327, or would need a different ESP32 variant/relay board; the S3 cannot be assumed to be an SPP endpoint. |
| Decision options | (a) BLE GATT phone↔ESP32 + Wi-Fi sync; (b) Wi-Fi TCP ELM327 to phone; (c) Classic SPP to phone with ESP32 as accessory; (d) direct CAN + BLE phone | Each changes the firmware, BOM, and phone app |
| Resolution test | Build a bench link with the exact adapter and phone; measure latency, reconnect, and power for each candidate | Must be done before architecture |

#### U2 — Adapter wiring: how the ESP32 reaches the OBD-II bus

| Aspect | Current evidence | Why it blocks |
|---|---|---|
| Source wording | “₹150 CAN transceiver plugged into the OBD-II port (set to read-only)” (`kitchen/raw/esp32-1.md:2`) | A transceiver alone is not a protocol stack; no pins, power, or isolation |
| Sibling code | ELM327 over BLE/TCP (`headunit-revived/app/src/main/java/com/andrerinas/openheadunit/obd/protocol/Elm327Init.kt`, `headunit-revived/app/src/main/java/com/andrerinas/openheadunit/obd/protocol/transport/TcpObdTransport.kt`) | No direct CAN/ISO-TP code in the workspace |
| Missing | OBD-II pinout, 12 V feed, ground, termination, TVS/load-dump protection, listen-only method, adapter model | Wrong wiring can damage the ECU or the ESP32 |
| Decision options | A direct CAN (transceiver + ESP32 CAN peripheral), B ELM327 UART, C ELM327 wireless, D SPP | Determines BOM, enclosure, firmware, and safety case |
| Resolution test | Verify the Amaze’s OBD protocol and pinout with a service manual and a known scanner; bench-test a listen-only tap with an oscilloscope before connecting to the car | Must be done before any harness is built |

#### U3 — Watch: standalone vs paired

| Aspect | Current evidence | Why it blocks |
|---|---|---|
| Source | **No watch mention anywhere** in `kitchen/raw/esp32-1.md` | The feature is not defined; scope and UI are unknown |
| Workspace | No Wear OS/watch module or asset in HUR, pad5, or TCG; grep for `Wear OS|wearos|smartwatch` returned zero content hits; the `watch` matches in `Esp32RelaySession.kt` are `watchdog`/`projectionFailWatch` identifiers (e.g. lines 70 and 478), not a wearable (`headunit-revived/app/src/main/java/com/andrerinas/openheadunit/connection/wifi/modes/nativeaa/esp32/Esp32RelaySession.kt:70,478`) | No code, protocol, or UX to reuse |
| Standalone implications | Watch needs its own BLE link to the ESP32, own app, own pairing/provisioning, own battery budget; works without the phone | More engineering; duplicated UI; Wear OS constraints |
| Paired implications | Watch relays through the phone (Wear OS data layer/notifications); less engineering; phone must be present; latency | Simpler, but not independent |
| Decision options | (a) no watch in v1; (b) paired companion; (c) standalone BLE client; (d) hybrid | Determines whether the ESP32 exposes a second BLE role/service and whether the phone app needs a Wear module |
| Resolution test | Prototype a Wear OS tile/app against a mock BLE service; measure battery and latency with phone present/absent | Must be done before promising the feature |

### 10.2 Other open questions

| ID | Question | Why it matters | Current evidence | Resolution |
|---|---|---|---|---|
| U4 | Which vehicle is the target: Amaze, Jupiter, or both? | The two lists have different sensors and actuation; a scooter has no OBD-II | `kitchen/raw/esp32-1.md:1` vs `:21` | Pick one; archive the other list |
| U5 | What OBD protocol/profile does the Amaze use (ISO 15765-4 CAN 11/500k, KWP, etc.)? | Determines adapter, PIDs, and whether direct CAN works | `kitchen/raw/esp32-1.md:2` only says CAN transceiver | Scan with a known ELM327; read service manual |
| U6 | What is the phone app, and under what license? | HUR/pad5 are AGPL-3.0; direct reuse changes the product’s license | `headunit-revived/LICENSE`; `open-headunit-pad5/LICENSE` | Decide open-source vs proprietary; see `reuse.md` §3/§6 |
| U7 | Always-on vs ignition-switched power? | Parking alert needs always-on; battery health needs ignition; quiescent current is unspecified | `kitchen/raw/esp32-1.md:19-20,49` | Measure sleep current; design cutoff; choose feature priority |
| U8 | Where do turn arrows come from? | The note names no API; `[ASSUMPTION]` Google Maps has no public BLE turn-arrow API, so the phone app must derive nav state | `kitchen/raw/esp32-1.md:12` | Prototype notification/accessibility/SDK integration |
| U9 | GPS source: phone or ESP32 module? | Lean/pothole map needs GPS; no module is named | `kitchen/raw/esp32-1.md:32` | Use phone GPS for MVP; add module only if standalone |
| U10 | DTC description database: which source and license? | “Plain-English explanation” needs a mapping; proprietary datasets may restrict redistribution | `kitchen/raw/esp32-1.md:5` | Use an open DTC table or write a small curated set |
| U11 | Which actuation features are in v1? | AC, seat, lights, and audio are high-consequence and warranty-sensitive | `kitchen/raw/esp32-1.md:29-30,39-49` | Gate behind electrical/safety review |
| U12 | Data retention, cloud vs local, privacy model? | Trip/location data is personal; the note says local dashboard but no policy | `kitchen/raw/esp32-1.md:9,32` | Define local-first storage and consent |
| U13 | Production BOM and enclosure? | The note gives hobby prices, not a manufacturable BOM | `kitchen/raw/esp32-1.md:2,13,30,40,47` | Build a prototype BOM; add protection/connectors |
| U14 | Regulatory status of HUD, speed-camera alerts, OBD access? | Jurisdiction-specific; could block shipping | `kitchen/raw/esp32-1.md:17` | Legal review before launch |

### 10.3 Engineering assumptions to verify

These are **not** source claims; they are the assumptions a designer would otherwise make silently.

| Assumption | Why it is needed | Verification |
|---|---|---|
| OBD-II pins 4/6/14/16 are GND/CAN-H/CAN-L/+12V on this car | Standard ISO 15765-4 wiring | Service manual + multimeter/scope |
| The ESP32-S3 CAN/TWAI peripheral can be put in listen-only mode | “Read-only” promise | Datasheet + bench test |
| The ELM327 adapter exposes BLE GATT or Wi-Fi TCP as HUR expects | Reuse of HUR transports | Adapter datasheet + scan |
| The phone can supply navigation turn data to a background app | HUD arrows | Platform/API spike |
| A 12 V→5 V buck and protection fit in the OBD box/dashboard | Hidden install | Mechanical prototype |
| The car’s AC switch is a low-current signal that can be relayed | F19/F20 | Wiring diagram + measurement |
| The steering-wheel buttons are resistance-ladder inputs | F18 | Wiring diagram + measurement |
| The reverse light can be tapped with an optocoupler without CAN/body-computer faults | F18 | Wiring diagram + test |
| The MPU6050 can wake the ESP32 from deep sleep | F10 | Bench test |
| The HLK-LD2410 works through the Amaze bumper plastic | F6 | Range test |

---

## 11. Risks

| Risk | Likelihood | Impact | Mitigation | Evidence |
|---|---|---|---|---|
| Wrong OBD path chosen (direct CAN vs ELM327) | High | Rework of firmware, harness, enclosure | Decide U1/U2 with a bench spike first | `kitchen/raw/esp32-1.md:2`; `headunit-revived/app/src/main/java/com/andrerinas/openheadunit/obd/protocol/transport/ObdTransportFactory.kt` |
| Electrical damage to car or module | Medium | High (ECU, warranty, safety) | Listen-only, fused, protected, opto-isolated; bench-test before install | `kitchen/raw/esp32-1.md:2,46` |
| False alerts cause distraction | High | Medium | Hysteresis, debounce, severity model, mute; validate over 2 weeks | `kitchen/raw/esp32-1.md:4,17` |
| Parking alert drains the battery | Medium | High | Deep sleep, IMU wake, low-voltage cutoff; measure quiescent current | `kitchen/raw/esp32-1.md:20` |
| AGPL contamination from HUR/pad5 | High if code copied | High (licensing) | Clean-room or adopt AGPL; see `reuse.md` | `headunit-revived/LICENSE` |
| “Google Maps via BLE” is underspecified as written | High | Medium | Reframe as phone-derived nav state; prototype U8 | `kitchen/raw/esp32-1.md:12` |
| Watch scope creep | Medium | Medium | Defer until U3; no watch in v1 | no source |
| Adapter clone instability | Medium | Medium | Test multiple adapters; error taxonomy/backoff from HUR spec | `headunit-revived/plans/obd-smartcar/SPEC.md:10-20` |
| Vehicle-specific assumptions fail on another car | High | Medium | Keep PID/profile abstraction; don’t hardcode Amaze | `kitchen/raw/esp32-1.md:1,40,46,48` |
| Regulatory/insurance objection | Low–Medium | High | Legal review; read-only; no safety claims | `kitchen/raw/esp32-1.md:17` |

---

## 12. Source line map (appendix)

| Lines | Topic |
|---|---|
| 1–2 | Amaze context, OBD-II port, ₹150 CAN transceiver, read-only promise |
| 3–5 | Coolant temperature and DTC decoding |
| 6–9 | Manual-transmission shift coach and trip logger |
| 10–13 | Windshield HUD, BLE nav arrows, BH1750 auto-dim |
| 14–17 | Blind-spot radar, cabin air quality, overspeed chime |
| 18–20 | Battery/alternator health, parking impact/tow alert, SIM/Wi-Fi alert |
| 21 | ESP32-S3-N16R8 specs and the contradictory “2016 Jupiter” sentence |
| 22–25 | Scooter blind-spot radar and haptic handlebar navigation |
| 26–30 | Welcome/brake lighting, seat popper |
| 31–36 | Lean/pothole logging, turn-signal reminder, gesture shortcuts |
| 38 | Steering-column haptic alternative |
| 39–44 | Music Dash: speed-sensitive volume, reverse mute, gestures, fail-safe |
| 45–49 | Manual AC: auto-climate, overtake AC cut, post-drive auto-dry |

---

## 13. Bottom line

The idea is worth prototyping, but not as written. Its strongest, most defensible core is **read-only OBD telemetry + early warnings + a simple HUD + a trip log** (`kitchen/raw/esp32-1.md:4-13,19`). Its weakest parts are the vehicle ambiguity, the undefined OBD path, the undefined phone/watch transport, and the relay/actuator features that touch the car’s harness (`kitchen/raw/esp32-1.md:2,21,29-30,39-49`).

Before architecture, resolve three things: **transport type (U1)**, **adapter wiring (U2)**, and **watch standalone vs paired (U3)**. The reuse assessment in `kitchen/docs/recon/reuse.md` shows that the workspace has a strong Android OBD layer but **no ESP32 OBD firmware, no SPP transport, and no watch app**, so those are new builds regardless of which path is chosen.

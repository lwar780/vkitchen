# VKitchen — Architecture

**Status:** pre-alpha design baseline. No Gradle build, APK, firmware or test has been produced.
**Scope:** VKitchen Core engine, VKitchen Auto (four-wheeler), VKitchen Rider (two-wheeler).
**Sources:** `docs/recon/idea.md`, `docs/recon/reuse.md`, `docs/recon/toolchain.md`, `kitchen/raw/esp32-1.md` (local-only).
**Decisions:** [ADR-0001](../adr/0001-android-first-compose.md), [ADR-0002](../adr/0002-transport-abstraction.md), [ADR-0003](../adr/0003-shared-core-surface-ui.md), [ADR-0004](../adr/0004-simulation-first-github-actions.md), [ADR-0005](../adr/0005-rotary-first-watch.md).

Claims about the vehicle idea cite recon paths; hardware marked `[PROVISIONAL]` is an engineering assumption, not a recon fact. The recon explicitly warns that the OBD path, phone link and watch were undecided (`docs/recon/idea.md` §10.1/U1–U3).

---

## 1. Architectural goals

| Goal | Consequence |
|---|---|
| One engine, two product lines | All telemetry, health, trip and alert logic lives in `:core`; lines supply configuration and UI. |
| Transport-agnostic | The engine knows `TelemetrySource`, never BLE/TCP/SPP/can details. |
| Read-only by construction | The command allow-list contains no clear/actuation; the transport layer is write-only for AT/PID queries. |
| Surface-appropriate | Watch, phone and head unit share state, not layouts. |
| Hardware-free development | Demo source and fake transports make every flow testable in CI and on a desk. |
| Graceful old-car behaviour | Capabilities, staleness and "not supported" are first-class states. |
| Local-first | No network dependency except a user-configured TCP adapter on the local link. |

Non-goals: engine tuning, code clearing (MVP), relay/actuator control, ADAS, cloud sync, multi-user accounts.

---

## 2. Platform and product lines

Two product lines share one engine. `ProductLine` is engine configuration, not a code fork ([ADR-0003](../adr/0003-shared-core-surface-ui.md)).

```text
                    ┌─────────────────────────────────────────────┐
                    │              VKitchen Core                  │
                    │  ProductLineConfig · sources · snapshot     │
                    │  capabilities · rules · trips · timeline    │
                    │  storage · demo · diagnostics               │
                    └───────────────┬──────────────┬──────────────┘
                                    │              │
                    ┌───────────────▼───┐      ┌───▼────────────────┐
                    │  Auto config      │      │  Rider config      │
                    │  driver flavor    │      │  rider flavor      │
                    │  ELM327 + bridge  │      │  sensor kit (VK1)  │
                    │  full metrics     │      │  lean/temp/odo     │
                    │  phone+watch+HU   │      │  phone+watch       │
                    └───────────────────┘      └────────────────────┘
```

| Concern | Shared (`:core`) | Auto (`driver`) | Rider (`rider`) |
|---|---|---|---|
| Contracts/state | all | uses | uses |
| Source adapters | ELM327 BLE/TCP/SPP, VK1, simulated | ELM327 primary; ESP32 bridge optional; direct CAN later | sensor kit primary; ELM327 optional |
| Metrics | enum + capability model | RPM, coolant, intake, throttle, fuel, load, MAF, trims, DTC | speed, RPM-if-available, engine temp, battery, lean, odometer |
| Thresholds | rule engine | coolant/voltage/DTC/trim/redline | engine-temp/voltage/lean/link |
| Poll profile | scheduler tiers | fast (5 Hz class), DTC sweep | low-rate (≤ 2 Hz), no mid-ride DTC sweep |
| Screens | nav + shared components | pre-drive, vitals, receipt, timeline, DTC catalog | pre-ride, glance, receipt, calibration |
| Feature flags | flag plumbing | fuel economy, trims, DTC catalog, watch, head unit | lean, engine temp, sensor kit, no head unit |
| Surfaces | primitives | phone + watch + head unit | phone + watch |
| Quality gates | unit/lint | full matrix | APK size, startup, battery, poll rate |

**Rules**

1. A line may select, threshold and render; it may not parse protocols, compute health or account trips.
2. A feature that is not supported by the configured source must be represented as `Unsupported`, never zero.
3. Adding a line means adding a `ProductLine` value and a config, not copying `:core`.

`VehicleKind { TwoWheeler, FourWheeler }` is separate from `ProductLine { Auto, Rider }`: a four-wheeler could run the Rider build, and a modern bike with OBD could run Auto-like metrics. In practice the flavors pair them (`driver` sets `FourWheeler`, `rider` sets `TwoWheeler`), but the engine does not assume the pairing.

---

## 3. Module graph

```text
┌────────────────────────────────────────────────────────────────────────┐
│                              :core                                     │
│  (Android library, Kotlin, no Compose, no Activity, no R references)   │
│                                                                        │
│  domain/        VehicleProfile, Metric, VehicleSnapshot, Alert,        │
│                 PreDriveCheck, TripReceipt, HealthAssessment,          │
│                 HealthTimeline, FuelEconomy, DtcRecord                 │
│  source/        TelemetrySource, Elm327TelemetrySource,                │
│                 Esp32SensorTelemetrySource, SimulatedTelemetrySource   │
│  protocol/      ElmTransport, Elm327Session (ObdConnection),           │
│                 Elm327Codec, PidDecoder, Vk1Parser                     │
│  engine/        PollScheduler, RuleEngine, TripRecorder, HealthEngine, │
│                 TimelineStore, DtcCatalog, FuelEconomyCalculator       │
│  store/         TripStore, ProfileStore, AlertLog (interfaces + impl)  │
│  ui/            VehicleConnection, ObdUiState, surface view models     │
└───────────────────────────────┬────────────────────────────────────────┘
                                │ depends on (one direction)
        ┌───────────────────────┼────────────────────────┐
        │                       │                        │
┌───────▼────────┐     ┌────────▼───────┐      ┌─────────▼──────────┐
│  :app-phone    │     │  :app-wear     │      │  :app-headunit     │
│ driver, rider  │     │ driver, rider  │      │ driver only        │
│ Compose + FGS  │     │ Wear Compose   │      │ Compose, ambient   │
└────────────────┘     └────────────────┘      └────────────────────┘
```

- `:core` has no dependency on any app module; app modules depend only on `:core`.
- `:core` may use Android APIs (BLE, storage) but exposes JVM-testable pure logic. Parser/decoder/rule classes have no Android imports.
- No module other than `:app-*` declares an Activity or Compose theme.
- Planned Gradle pins and minSdk 26: `docs/recon/toolchain.md` §4; minSdk is raised from the recon's Wear minimum of 25 because the oldest target is the Honor Pad 5 at API 26.

---

## 4. Data flow

```text
   ELM327 adapter                  ESP32 bridge / sensor kit            Demo
   (BLE / TCP / SPP)               (BLE UART, VK1 lines)                (deterministic)
          │                                  │                              │
          ▼                                  ▼                              ▼
   ┌──────────────┐                   ┌──────────────┐              ┌──────────────┐
   │ ElmTransport │                   │ Vk1Parser    │              │ Scenario     │
   │ (bytes)      │                   │ (lines)      │              │ generator    │
   └──────┬───────┘                   └──────┬───────┘              └──────┬───────┘
          ▼                                  │                              │
   ┌──────────────┐                          │                              │
   │ Elm327Session│  AT init, query, retry   │                              │
   │ (ObdConnection)                         │                              │
   └──────┬───────┘                          │                              │
          ▼                                  ▼                              ▼
   ┌───────────────────────────────────────────────────────────────────────────┐
   │                        TelemetrySource (per line)                         │
   │        Elm327TelemetrySource · Esp32SensorTelemetrySource · Simulated     │
   └───────────────────────────────┬───────────────────────────────────────────┘
                                   ▼
                    VehicleSnapshot (values + quality + capabilities)
                                   │
          ┌────────────────────────┼─────────────────────────┐
          ▼                        ▼                         ▼
   ┌─────────────┐          ┌─────────────┐          ┌──────────────┐
   │ RuleEngine  │          │ TripRecorder│          │ HealthEngine │
   │ alerts      │          │ receipt     │          │ Good/Watch/  │
   │ hysteresis  │          │ + journal   │          │ Service      │
   └──────┬──────┘          └──────┬──────┘          └──────┬───────┘
          │                        │                        │
          └────────────┬───────────┴────────────┬───────────┘
                       ▼                        ▼
              ┌─────────────────┐      ┌──────────────────┐
              │ VehicleConnection│      │ TimelineStore    │
              │ (flows/state)    │      │ (last 30 trips)  │
              └────────┬─────────┘      └──────────────────┘
                       ▼
              ┌─────────────────┐
              │ ObdUiState      │  filtered by ProductLineConfig + capabilities
              └───┬─────────┬───┴──────────┬──────────────┐
                  ▼         ▼              ▼              ▼
               watch     phone         head unit      diagnostics
```

### 4.1 Invariants

1. **Single in-flight ELM327 query.** The adapter is a serial command/response device; concurrency corrupts responses.
2. **Snapshots are immutable and conflated.** UI observes the latest; slow collectors skip intermediate values.
3. **No UI reads a transport.** Only `VehicleConnection` and `ObdUiState` cross into app modules.
4. **Failures are values.** A failed read produces a typed `ObdError` and a degraded/stale state; exceptions do not escape the engine.
5. **Capabilities precede rendering.** A metric with `Unsupported` never reaches a numeric widget.
6. **Trip journal is append-only until finalisation.** Power loss may lose the tail, never corrupt a finished trip.

---

## 5. Public contracts

Signatures are illustrative Kotlin, not committed source. They are the interface freeze for phase 1.

### 5.1 `VehicleSnapshot`

```kotlin
data class VehicleSnapshot(
    val atMillis: Long,                 // wall clock at publication
    val seq: Long,                      // monotonic per source session
    val sourceId: SourceId,             // ELM327_BLE | ELM327_TCP | ELM327_SPP | ESP32_VK1 | SIMULATED
    val values: Map<Metric, MetricValue>,
    val capabilities: MetricCapabilities,
)

data class MetricValue(
    val value: Double,
    val unit: Unit,
    val quality: Quality,               // Good | Stale | Suspect
    val atMillis: Long,
)

enum class Metric {
    Speed, Rpm, Coolant, EngineTemp, Intake, Throttle, Battery,
    FuelRate, FuelLevel, Load, Maf, ShortTrim, LongTrim, LeanAngle, Odometer
}

class MetricCapabilities private constructor(
    private val support: Map<Metric, Support>,
) {
    enum class Support { Supported, Unsupported, Unknown }
    operator fun get(metric: Metric): Support
    fun supported(): Set<Metric>
    fun hideUnsupported(requested: Set<Metric>): Set<Metric>
}
```

Rules: values may be missing while support is `Unknown` during discovery; `Stale` is set by the publisher when `now - atMillis > stalenessBudget(metric)` (3 s default; 10 s for slow metrics); a snapshot is never mutated in place.

### 5.2 `ConnectionStatus`

```kotlin
sealed interface ConnectionStatus {
    data object Idle : ConnectionStatus
    data class Scanning(val transport: TransportKind) : ConnectionStatus
    data class Connecting(val transport: TransportKind, val target: String?) : ConnectionStatus
    data class Initializing(val step: InitStep) : ConnectionStatus
    data class Connected(
        val source: SourceId,
        val displayName: String,
        val transport: TransportKind,
    ) : ConnectionStatus
    data class Degraded(val reason: ObdError, val retryInMillis: Long?) : ConnectionStatus
    data object Disconnected : ConnectionStatus
    data class Failed(val reason: ObdError) : ConnectionStatus
}

enum class InitStep { Reset, EchoOff, LinefeedsOff, SpacesOff, ProtocolAuto, TimeoutSet, Capabilities, Ready }

sealed class ObdError(val code: String, val userMessageKey: String) {
    // AdapterNotFound, PermissionDenied, BluetoothOff, ConnectTimeout, InitFailed,
    // GarbageResponse, UnsupportedPid, TransportClosed, ProtocolMismatch,
    // LocalNetworkBlocked, StorageFull, Internal
}
```

`ConnectionStatus` is the only connection state surfaces render. `Degraded` is recoverable; `Failed` requires a user action (permissions, adapter choice, Bluetooth).

### 5.3 `ElmTransport`

```kotlin
enum class TransportKind { Ble, Tcp, Spp, Esp32Uart, Mock }

interface ElmTransport {
    val kind: TransportKind
    suspend fun open(): Result<Unit>
    suspend fun write(bytes: ByteArray): Result<Unit>
    fun incoming(): Flow<ByteArray>     // raw notifications/reads, no line semantics
    suspend fun close()
}
```

The transport moves bytes and nothing else. It does not know AT commands, PIDs, line endings or reconnection policy. Reconnection belongs to the source; line assembly to `Elm327Codec`.

### 5.4 `ObdConnection`

```kotlin
interface ObdConnection {
    val adapter: AdapterInfo?            // name, protocol string, voltage if reported
    suspend fun initialize(): Result<AdapterInfo>
    suspend fun query(command: String): Result<String>   // one command, one response, serialized
    suspend fun close()
}
```

This is the ELM327-specific session contract, implemented by `Elm327Session` over an `ElmTransport`. It was the top-level name in the first brief; at the app-facing layer it is superseded by `VehicleConnection` (ADR-0002). It remains public inside `:core` because fake implementations make parser/scheduler tests deterministic.

**Command allow-list (v1):** `ATZ`, `ATE0`, `ATL0`, `ATS0`, `ATSP0`, `ATST FF`, `ATI`, `ATDPN`, `01xx`, `03`, `07`, `0A`, `0100/0120/0140`. No `04`, no `AT` write/actuation commands, no service writes.

### 5.5 `TelemetrySource`

```kotlin
interface TelemetrySource {
    val id: SourceId
    val capabilities: StateFlow<MetricCapabilities>
    suspend fun connect(profile: VehicleProfile): Result<Unit>
    fun snapshots(): Flow<VehicleSnapshot>       // conflated
    suspend fun readDtcs(): Result<List<DtcRecord>>
    suspend fun close()
}
```

Implementations: `Elm327TelemetrySource`, `Esp32SensorTelemetrySource`, `SimulatedTelemetrySource`. The engine picks one from the profile and product-line config; no surface constructs a source directly.

### 5.6 `VehicleConnection`

```kotlin
interface VehicleConnection {
    val status: StateFlow<ConnectionStatus>
    val snapshot: StateFlow<VehicleSnapshot>
    val capabilities: StateFlow<MetricCapabilities>
    val alerts: SharedFlow<Alert>
    val health: StateFlow<HealthAssessment>
    val preDrive: StateFlow<PreDriveCheck?>
    val lastTrip: StateFlow<TripReceipt?>
    val history: StateFlow<HealthTimeline>
    val dtcs: StateFlow<List<DtcRecord>>

    suspend fun connect(profile: VehicleProfile)
    suspend fun disconnect()
    suspend fun refresh()
    fun acknowledge(alertId: String)
}
```

`VehicleConnection` is the app-facing aggregate named in the product brief. It has no Android View, no Compose state and no navigation knowledge.

### 5.7 `ObdUiState`

```kotlin
data class ObdUiState(
    val line: ProductLine,               // Auto | Rider
    val status: ConnectionStatus,
    val snapshot: VehicleSnapshot,
    val health: HealthAssessment,
    val activeAlerts: List<Alert>,
    val preDrive: PreDriveCheck?,
    val lastTrip: TripReceipt?,
    val capabilities: MetricCapabilities,
    val demo: Boolean,
    val readOnly: Boolean = true,        // always true in v1
)
```

One state object per surface, produced by a surface view model from `VehicleConnection` plus `ProductLineConfig`. Phone may add screen-local state (selected tab, DTC detail), never a second connection.

### 5.8 Domain contracts

| Contract | Shape (summary) | Invariants |
|---|---|---|
| `VehicleProfile` | id, `VehicleKind`, `ProductLine`, make/model/year, fuel type, tank litres, units, adapter preference, sensor-kit flag | Persisted locally; one active profile in MVP; switching stops the session |
| `PreDriveCheck` | at, verdict (`ALL_CLEAR`/`WATCH`/`SERVICE`), items, battery V, coolant °C, DTC summary, readiness | Verdict always has ≥ 0 reasons; unknown data lowers confidence, never fabricates |
| `TripReceipt` | id, start/end, distance, duration, moving/idle, avg/max speed, fuel/economy?, max coolant/engine temp, start/end voltage, new DTCs, quality | Immutable once written; partial flag if data was stale/lost |
| `HealthAssessment` | level (`GOOD`/`WATCH`/`SERVICE`), reasons[ ], updatedAt, confidence | Reasons must be non-empty for WATCH/SERVICE; no "unknown" level |
| `HealthTimeline` | window (last 30 trips or 30 days), points: battery start/end, warm-up seconds, coolant/engine-temp peak, DTC events | Local only; bounded size; points survive restart |
| `FuelEconomy` | instant L/100 km?, trip average?, source (`FUEL_RATE`/`MAF`/`UNSUPPORTED`) | Unsupported is explicit; no estimate from speed alone |
| `DtcCatalog` | code → meaning, severity, likely causes, urgency, system | Curated/open data; unknown code renders raw + "no entry" |
| `TripStore` | append(journal), finalize, last, history(limit), deleteAll | Atomic finalize; bounded retention; no cloud |

`Alert` carries id, severity (`INFO`/`WATCH`/`WARNING`/`CRITICAL`), metric, title key, detail, dedup key and cooldown. Severity vocabulary follows the recon's alert model (`docs/recon/reuse.md` §9) but is reimplemented.

---

## 6. Transport abstraction

### 6.1 Kinds and selection

```text
VehicleProfile.adapter
        │
        ├── Mock ────────────────► SimulatedTelemetrySource        (always available)
        ├── Ble(adapter) ────────► Elm327TelemetrySource(BleTransport)
        ├── Tcp(host, port) ─────► Elm327TelemetrySource(TcpTransport)
        ├── Spp(adapter) ────────► Elm327TelemetrySource(SppTransport)   [PROVISIONAL]
        └── Esp32Uart(name) ─────► Esp32SensorTelemetrySource(Vk1Transport)
```

Selection is explicit in the profile; auto-connect retries the last successful endpoint once at startup, then idles. There is no silent fallback from BLE to SPP: the user chose the adapter, and a wrong fallback can hide a permissions problem.

| Kind | Android API | Notes |
|---|---|---|
| BLE | 26+ | GATT central; adapter-specific service/characteristic; serialize writes; request MTU 247 opportunistically. |
| TCP | 26+ | Wi-Fi ELM327, default port 35000 in the recon's sibling design (`docs/recon/reuse.md` H6); plain socket, no TLS. Android 16 local-network permission must be verified. |
| SPP | 26+ | Classic Bluetooth fallback for phones/adapters that expose it; ESP32-S3 is BLE-only and cannot be assumed to be an SPP endpoint (`docs/recon/idea.md` §10.1/U1). `[PROVISIONAL]` |
| ESP32 UART | 26+ | BLE UART (VK1); see §6.3. |
| Mock | all | Deterministic simulation; no permissions. |

### 6.2 ELM327 adapter variance

- Adapters differ in BLE service/characteristic UUIDs, write-with-response behaviour, echo defaults and clone firmware quirks. The engine discovers characteristics by scanning for a writable/notifying pair and keeps a small local table of known adapters; it does not assume one UUID.
- Request/response is strictly serialized. A timeout cancels the pending query, drains stale input, and counts toward re-init.
- Errors are typed: `NO DATA`, `?`, `UNABLE TO CONNECT`, `BUS INIT: ...ERROR`, `BUFFER FULL`, `STOPPED`, silence and garbage map to `ObdError` values.
- SPP exists because cheap adapters are often Classic-only (`docs/recon/reuse.md` §7); it is a phone-side transport, never an ESP32 transport.

### 6.3 ESP32 BLE UART bridge and VK1

The ESP32-S3 is documented as BLE 5.0, not Classic (`kitchen/raw/esp32-1.md:21`). The bridge exposes a **Nordic-UART-style GATT service** and emits newline-delimited ASCII frames. UUIDs are `[PROVISIONAL]` and deliberately not the HUR Android-Auto relay UUIDs (`docs/recon/reuse.md` §6.2, §10):

| Role | UUID (provisional) |
|---|---|
| Service | `6E400001-B5A3-F393-E0A9-E50E24DCCA9E` |
| Phone → ESP32 (write) | `6E400002-B5A3-F393-E0A9-E50E24DCCA9E` |
| ESP32 → phone (notify) | `6E400003-B5A3-F393-E0A9-E50E24DCCA9E` |

**VK1 line format**

```text
VK1,ver=1,seq=1234,t=456789,spd=42.5,rpm=2100,tmp=88,bat=12.4,lean=-12.3,odo=12345.6*12\n
```

- ASCII, comma-separated `key=value`, fixed units (km/h, rpm, °C, V, degrees, km), `\n` terminator, `*` + two hex digits XOR checksum over the preceding bytes.
- `ver` is mandatory in `HELLO`; unknown keys are ignored (forward compatibility); missing keys mean unsupported, not zero.
- Parser limits: 256-byte line, 20 fields, numeric range validation, reject on bad checksum/version, discard partial lines, tolerate CRLF and packet splits.
- Rates: Auto bridge 5 Hz; Rider kit 2 Hz (Rider never exceeds 2 Hz snapshots/UI).
- Reconnect: exponential backoff 1 s → 30 s, resubscribe on `onCharacteristicChanged` registration loss; `HELLO`/version renegotiation on every reconnect.

Detailed hardware assumptions: [esp32-bridge](../runbooks/esp32-bridge.md), [esp32-sensor-kit](../runbooks/esp32-sensor-kit.md).

### 6.4 Direct CAN (phase 2, not v1)

The source note's "₹150 CAN transceiver" is not a protocol stack (`kitchen/raw/esp32-1.md:2`; `docs/recon/idea.md` §10.1/U2). The phase-2 design is:

```text
OBD-II pins 6/14 (CAN-H/L) ── transceiver ── ESP32-S3 TWAI (listen-only, no ACK)
        │                                              │
        └── pins 4/16 (GND/+12 V) protected, fused      └── ISO-TP → VK1 or direct BLE
```

Constraints: verify pinout and protocol on the actual car, listen-only/ACK-disabled, never transmit, fused and protected, bench with a simulator before the vehicle (`docs/recon/idea.md` §10.3). Direct CAN is a different harness and safety case; ADR-0002 keeps it behind the same `TelemetrySource` contract.

---

## 7. ELM327 initialization and PID scheduling

### 7.1 Initialization sequence

Sequence (public ELM327 behaviour; the recon records the same shape in HUR, treated as clean-room reference — `docs/recon/reuse.md` H3):

| Step | Command | Purpose | Failure handling |
|---|---|---|---|
| 1 | `ATZ` | Reset adapter | Timeout → re-open transport once, then `InitFailed` |
| 2 | `ATE0` | Echo off | Ignore "OK" variants; a missing OK after retry is fatal |
| 3 | `ATL0` | Linefeeds off | Fatal only if subsequent parsing fails |
| 4 | `ATS0` | Spaces off | Non-fatal |
| 5 | `ATSP0` | Protocol auto | Non-fatal; record chosen protocol via `ATDPN` |
| 6 | `ATST FF` | Max timeout | Non-fatal |
| 7 | `ATI` | Adapter identity | Record for diagnostics; missing is non-fatal |
| 8 | `0100`, `0120`, `0140` | Supported-PID bitmaps | Missing bitmap → capabilities `Unknown`; probe individual PIDs |
| 9 | `0101` | MIL + readiness | Pre-drive input |
| 10 | `03`, `07`, `0A` | Stored/pending/permanent DTCs | Empty is a valid answer |

Rules: every AT command gets a bounded timeout (default 2 s, init 5 s); a clone that needs a longer settle time gets one retry per step; the whole init budget is 15 s before `InitFailed`. Initialization is idempotent and re-runs after 3 consecutive transport timeouts or a protocol mismatch.

### 7.2 Capability discovery

- Decode the 32-bit masks from `0100/0120/0140` into `MetricCapabilities`.
- Map metrics to PIDs: RPM `0C`, speed `0D`, coolant `05`, intake `0F`, throttle `11`, load `04`, MAF `10`, fuel rate `5E`, fuel level `2F`, voltage `42`, trims `06/07`.
- A bit set does not guarantee a value on this ECU: an individual `NO DATA` demotes that metric to `Unsupported` for the session and is logged.
- Capabilities are cached per adapter + profile and re-probed on connect; the UI reacts by hiding metrics.

### 7.3 Scheduling tiers

| Tier | Metrics | Auto cadence | Rider cadence |
|---|---|---|---|
| Urgent | RPM, speed, throttle | 500 ms | 1 s (speed); RPM 1 s if present |
| Normal | coolant, load, intake, voltage | 2 s | engine temp 2 s |
| Slow | fuel level/rate, trims, MAF | 5 s | battery 4 s |
| Discovery/DTC | capability bitmaps, `03/07/0A` | on connect + every 5 min | on connect only |

- Only one query is in flight; tiers are a priority queue, not parallel coroutines.
- Adaptive failure backoff: 1 s, 2 s, 4 s, 8 s, 16 s, 30 s cap; success resets to base.
- While the screen is off on phone, RPM/speed drop to the normal tier unless a trip is active; the guardian keeps the urgent tier for its rules.
- Rider is capped at 2 Hz publication regardless of source cadence; the UI coalesces.
- The scheduler never queries unsupported PIDs, and never runs a DTC sweep while the rider is moving.

### 7.4 Parsing pipeline

```text
bytes → line assembler (\r, \n, ">") → echo/blank/SEARCHING removal
      → CAN header strip (7E8, 18DAF110) → hex tokenizer
      → service/PID match → decoder → MetricValue(quality)
```

Multi-frame and multi-ECU responses are split on the ELM327 prompt; only the first complete response for the requested service/PID is used, extras are logged at debug. Parser edge cases and vectors: [TEST_PLAN](../sdlc/TEST_PLAN.md).

---

## 8. BLE permissions and platform constraints

### 8.1 Permission matrix

| Android | Required | Notes |
|---|---|---|
| 26–30 | `BLUETOOTH`, `BLUETOOTH_ADMIN`, `ACCESS_FINE_LOCATION` | Location is required for BLE scanning on the Honor Pad 5 (API 26). Explain why; never request background location. |
| 31+ | `BLUETOOTH_SCAN` (`neverForLocation`), `BLUETOOTH_CONNECT` | No location permission for scanning; `neverForLocation` filters beacon-like results. |
| 33+ | `POST_NOTIFICATIONS` | Guardian alerts on phone; request in context, not at first launch. |
| 34+ | `FOREGROUND_SERVICE_CONNECTED_DEVICE` + service type | Phone session service. |
| All | No `ACCESS_BACKGROUND_LOCATION`, no `BODY_SENSORS` | Not needed; lean comes from the bike kit, not the watch. |

Flow: onboarding explains the read-only link, then requests only the permissions for the chosen transport. Denial is a first-class state (`PermissionDenied`) with a settings deep link, not a crash. Android 8.0's location gate and Android 12+'s nearby-devices split must both be exercised (TEST_PLAN device matrix).

### 8.2 Local network (TCP) — verify

Android 16 introduces a local-network permission/behaviour change for apps that connect to LAN devices. The Wi-Fi/TCP ELM327 path is exactly such a connection. This is a **risk to verify on API 36**, not a settled behaviour: the app must handle a denied/absent local-network grant as `LocalNetworkBlocked`, explain it, and keep BLE/demo working (RISKS R-14).

### 8.3 Watch and head-unit platform notes

- Galaxy Watch 4 (Wear OS, API 30+) satisfies Wear Compose's minSdk 25; the project minSdk is 26.
- Watch BLE scanning uses the same permission split; pairing/companion APIs are not assumed.
- The head unit is assumed API 26+ with no Play-services guarantee; no GMS-dependent APIs, no dynamic colour (API 31+), no blur/expensive effects.
- No low-RAM/Android Go flags anywhere; Rider lightness is UX/polling/dependency discipline, not a device class.

---

## 9. Threading, lifecycle and ownership

### 9.1 Threading model

```text
BLE/GATT callback thread ──offer──► Channel<ByteArray>(capacity 64, DROP_OLDEST)
                                            │
Dispatcher.IO.limitedParallelism(1) ──► session actor: write → await response → parse
                                            │
                                   MutableStateFlow<VehicleSnapshot> (conflated)
                                            │
                     ┌──────────────────────┼──────────────────────┐
                     ▼                      ▼                      ▼
                RuleEngine             TripRecorder           HealthEngine
              (same actor, or a      (collects snapshots)    (collects snapshots)
               child coroutine)
```

- **One owner per connection.** The phone foreground service, the watch app and the head-unit activity each own at most one session. A watch does not relay through the phone in v1.
- **Serialized I/O.** All transport reads/writes run on a single-permit dispatcher; no `GlobalScope`, no unbounded `launch`.
- **Structured concurrency.** A `SupervisorJob` per session; `close()` cancels children and closes the transport in `finally`.
- **Backpressure.** Snapshots are conflated; alerts use a bounded `SharedFlow` (16, `DROP_OLDEST`) because a missed intermediate alert is acceptable, a blocked BLE callback is not.
- **Storage.** Writes on `Dispatchers.IO`; trip journal appended per sample batch (≥ 1 s), finalised atomically on ignition-off/stop.
- **No main-thread parsing.** Decoding and rule evaluation stay off the main dispatcher; Compose only renders state.

### 9.2 Lifecycle

| Surface | Owner | Start/stop | Process death |
|---|---|---|---|
| Phone | Foreground service (`connectedDevice`) | Starts on user connect or auto-connect; stops after 5 min idle with no trip; notification shows read-only status | Trip journal replays; status returns to Idle |
| Watch | App + foreground service while riding/driving | On-demand; ambient mode pauses rendering, session continues briefly; stops on app exit | Last trip from local cache; no auto-reconnect storm |
| Head unit | Activity, `keepScreenOn` | Starts on launch/resume; stops on pause/ignition off | No background work; reconnect on resume |
| Demo | Same owner as the surface | Runs without permissions or hardware | Scenario restarts deterministically |

Ignition-off detection is source-derived (voltage drop / no RPM + no speed for N seconds), not an Android lifecycle event. The engine must not end a trip merely because the screen turned off.

---

## 10. Demo mode

`SimulatedTelemetrySource` is part of `:core`, not a debug-only module. It provides:

- A virtual clock and seeded generator for reproducible snapshots.
- Scenarios: `idle`, `warmup`, `commute`, `overheat`, `lowVoltage`, `dtcStored`, `riderRide`, `sensorLoss`.
- Fault injection: raise coolant, drop voltage, add a DTC, stop the sensor stream, corrupt a VK1 frame.
- Capability profiles per line, so "unsupported" states are demoable.
- The same `TelemetrySource` and `VehicleConnection` contracts as hardware; no UI branches except the demo badge.

No AGPL simulator code is bundled. pad5's `tools/obd_sim.py` is an internal, AGPL-licensed bench aid only (`docs/recon/reuse.md` P10); it is not copied, modified for distribution, or shipped.

Demo is the default CI path and the first-run experience when no adapter is configured (PRD PH-12, CORE-06).

---

## 11. Watch standalone model

```text
        ┌──────────────┐        BLE         ┌──────────────────┐
        │ Galaxy Watch │◄──────────────────►│ ELM327 / ESP32   │
        │ 4 (Wear OS)  │                    │ bridge / kit     │
        └──────┬───────┘                    └──────────────────┘
               │ local cache (last trip, verdict, alert)
               │ optional Data Layer sync (phase 2, phone present)
               ▼
        ┌──────────────┐
        │ Phone (opt.) │
        └──────────────┘
```

- v1 is **standalone**: the watch connects directly to the last adapter/kit; it works with the phone absent (PRD W-02).
- The watch runs the same `:core` engine with a reduced `ProductLineConfig` (fewer metrics, 2 Hz cap, short history).
- **Dial-first navigation:** rotation pages through Status / Live / Trip (and Codes when present) with haptic detents and a visible indicator; swipe/tap reach the same destinations. No critical action is bezel-only, and devices without a bezel ignore rotary events. See [ADR-0005](../adr/0005-rotary-first-watch.md).
- It stores only the last verdict/trip and active alert; full history and DTC catalog stay on the phone.
- Trade-offs: duplicated BLE pairing/provisioning, battery cost, two connections if both surfaces are active. The adapter may accept only one central; the watch then shows `Degraded` rather than fighting for the link.
- Phase 2 may add a phone relay/tile; that would supersede this section via a new ADR, not a silent change.

---

## 12. Head-unit constraints

| Constraint | Design response |
|---|---|
| Unknown aftermarket unit, API 26+, no GMS guarantee | No Play-services APIs; minSdk 26; test on Honor Pad 5 and the unit. |
| Landscape, 1920×1200-class, glance distance | Large type, 3 primary fields, safe-area padding, no dense tables. |
| Moving vehicle | No text entry, no settings, no scrolling; speed > 5 km/h or drive mode locks navigation. |
| Night driving | Night palette, no white flash, max luminance cap, 30 fps acceptable. |
| Modest GPU/RAM | No blur, no video, no dynamic colour, no heavy charts; static layout + value updates. |
| Always powered but ignition-switched | Activity-scoped session; no boot receiver; stop on pause. |
| Burn-in (panel unknown) | Avoid static bright blocks; subtle pixel shift/dim after idle `[PROVISIONAL]`. |
| Single-purpose | Ambient dashboard only; no DTC catalog, no timeline, no setup. |
| No rider build | `:app-headunit` declares only the `driver` flavor. |

---

## 13. Storage and privacy

- **Local only.** Profiles, trips, timeline points and alert log live in app-private storage. No account, no upload, no ads SDK, no analytics SDK.
- **Schema versioned** with a migration path; export is phase 2.
- **Retention:** 30 trips or 30 days for the timeline, configurable later; raw journals are deleted after finalisation.
- **Atomicity:** append-only journal + atomic rename/transaction; a crash leaves a recoverable partial.
- **Sensitive data:** trips reveal location/time patterns; the app does not request location for storage, and any future export is user-initiated with a share sheet.
- **DTC catalog** is a bundled curated table; no proprietary database is redistributed.

---

## 14. Build and CI topology

```text
GitHub PR / push
      │
      ▼
GitHub-hosted ubuntu-latest (JDK 17, Android SDK preinstalled)
      │
      ├── job: core-test    ./gradlew --no-daemon :core:testDebugUnitTest
      ├── job: core-lint    ./gradlew --no-daemon :core:lintDebug
      ├── job: assemble     ./gradlew --no-daemon \
      │                       :app-phone:assembleDriverDebug :app-phone:assembleRiderDebug \
      │                       :app-wear:assembleDriverDebug  :app-wear:assembleRiderDebug \
      │                       :app-headunit:assembleDriverDebug
      ├── job: app-lint     ./gradlew --no-daemon \
      │                       :app-phone:lintDriverDebug :app-wear:lintDriverDebug \
      │                       :app-headunit:lintDriverDebug
      └── artifacts: debug APKs (paths below matrix)
```

| Variant | Task | APK path (planned) | App ID |
|---|---|---|---|
| Auto phone | `:app-phone:assembleDriverDebug` | `app-phone/build/outputs/apk/driver/debug/app-phone-driver-debug.apk` | `dev.headunits.obd.driver` |
| Rider phone | `:app-phone:assembleRiderDebug` | `app-phone/build/outputs/apk/rider/debug/app-phone-rider-debug.apk` | `dev.headunits.obd.rider` |
| Auto watch | `:app-wear:assembleDriverDebug` | `app-wear/build/outputs/apk/driver/debug/app-wear-driver-debug.apk` | `dev.headunits.obd.driver` |
| Rider watch | `:app-wear:assembleRiderDebug` | `app-wear/build/outputs/apk/rider/debug/app-wear-rider-debug.apk` | `dev.headunits.obd.rider` |
| Auto head unit | `:app-headunit:assembleDriverDebug` | `app-headunit/build/outputs/apk/driver/debug/app-headunit-driver-debug.apk` | `dev.headunits.obd.driver.headunit` |

Rules:

- No emulator, instrumentation, screenshot or device test in CI; those are bench/manual (TEST_PLAN §8).
- No signing secrets in PR builds; debug artifacts only. Release signing is not configured (recon: the sibling keystore is 0 bytes).
- Gradle wrapper 8.14.4 and JDK 17; dependency and wrapper caches via `actions/cache`/`setup-gradle` when the workflow is written.
- The workflow is `.github/workflows/ci.yml` and is **not yet present**. The badge in README is a placeholder.
- No local build requirement: contributors rely on CI artifacts ([ADR-0004](../adr/0004-simulation-first-github-actions.md)); local builds are allowed but not an acceptance step.

---

## 15. Diagnostics and observability

- A local diagnostics screen (phone; optional watch) shows adapter identity, protocol, last init steps, poll cadence, error counts, dropped frames, snapshot age, demo flag and read-only status.
- A bounded in-memory ring log (e.g., 500 lines) can be copied by the user; it is never uploaded.
- No crash-reporting SDK in MVP; a crash leaves a local file the user may export in phase 2.
- Metrics M1–M9 (PRD §10) are computed from local counters.

---

## 16. Provisional hardware decisions

| Item | Current design | Status | Validation |
|---|---|---|---|
| ELM327 transport set | BLE + TCP now; SPP fallback; mock always | `[PROVISIONAL]` | Bench with real adapters; SPP device variance |
| ESP32 bridge | ESP32-S3-N16R8, BLE UART VK1, NUS UUIDs | `[PROVISIONAL]` | Runbook bench checks; UUID collision scan |
| ESP32 sensor kit | Wheel hall sensor, NTC head temp, battery divider, MPU6050, optional GPS | `[PROVISIONAL]` | Sensor-kit runbook; calibration |
| Direct CAN | TWAI listen-only, ISO 15765-4 11-bit/500k | Phase 2, `[PROVISIONAL]` | Pinout + scope + simulator |
| HUD | BLE display, ambient dim | Phase 2, `[PROVISIONAL]` | Optical/legal bench |
| Bike RPM | Ignition pickup or none | `[PROVISIONAL]` | Sensor-kit prototype |
| Head unit | API 26+, no GMS | Assumption | Honor Pad 5 + actual unit |

Any change to these requires updating the runbook and, if architectural, an ADR.

---

## 17. Contract change policy

1. `VehicleSnapshot`, `ConnectionStatus`, `ElmTransport`, `ObdConnection`, `TelemetrySource`, `VehicleConnection` and `ObdUiState` are public within the repo. Changes require a PR note and a TEST_PLAN update.
2. A change that alters a product-level decision (transport, UI strategy, KMP, CI) adds a new ADR or supersedes an existing one; ADRs are never rewritten to hide history.
3. New metrics are additive: add to `Metric`, map to a source, gate by capability, then render per line.
4. New surfaces consume `ObdUiState`; they do not add a connection path.

---

## 18. ADR index

| ADR | Decision |
|---|---|
| [0001](../adr/0001-android-first-compose.md) | Android-first Kotlin/Compose modules, not KMP, for v1 |
| [0002](../adr/0002-transport-abstraction.md) | Transport abstraction: ELM327 BLE/TCP/SPP + mock now; direct CAN later; ESP32 BLE UART bridge |
| [0003](../adr/0003-shared-core-surface-ui.md) | Shared engine + product-line configuration, per-surface UI; no fork |
| [0004](../adr/0004-simulation-first-github-actions.md) | Simulation-first development, GitHub-hosted CI only |
| [0005](../adr/0005-rotary-first-watch.md) | Rotary-first watch navigation with touch fallback |

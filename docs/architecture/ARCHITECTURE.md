# VKitchen — Architecture

**Status:** pre-alpha vertical slice. The shared engine, data layer, adaptive UI, and three app shells are implemented. GitHub Actions is green on `main`: tests, lint, and all five flavor APKs build successfully. Hardware/bench validation is still pending.
**Scope:** VKitchen Core engine, VKitchen Auto (four-wheeler), VKitchen Rider (two-wheeler).
**Authoritative contract:** [`docs/architecture/CORE_API.md`](CORE_API.md) (frozen for v0.1). If this document and CORE_API disagree, CORE_API wins.
**Sources:** `docs/recon/idea.md`, `docs/recon/reuse.md`, `docs/recon/toolchain.md`, `kitchen/raw/esp32-1.md` (local-only).
**Decisions:** [ADR-0001](../adr/0001-android-first-compose.md), [ADR-0002](../adr/0002-transport-abstraction.md), [ADR-0003](../adr/0003-shared-core-surface-ui.md), [ADR-0004](../adr/0004-simulation-first-github-actions.md), [ADR-0005](../adr/0005-rotary-first-watch.md), [ADR-0006](../adr/0006-vk1-wire-format.md).

Claims about the vehicle idea cite recon paths; hardware marked `[PROVISIONAL]` is an engineering assumption, not a recon fact. The recon warns that the OBD path, phone link and watch were undecided (`docs/recon/idea.md` §10.1/U1–U3).

---

## 1. Architectural goals

| Goal | Consequence |
|---|---|
| One engine, two lines | Telemetry, health, trip and alert logic lives once in `:core`; lines supply configuration and UI. |
| Transport-agnostic | The engine knows `TelemetrySource`; BLE/TCP/SPP/CAN details stay behind adapters. |
| Read-only by construction | The command surface contains no clear/actuation. |
| Surface-appropriate | Watch, phone and head unit share state, not layouts. |
| Hardware-free development | `SimulatedTelemetrySource` and `DemoVehicleConnection` make every flow testable without hardware. |
| Graceful old-car behaviour | Capabilities and nullable snapshot fields represent "not supported" honestly. |
| Local-first | No network dependency except a user-configured TCP adapter on the local link. |

Non-goals: engine tuning, code clearing (MVP), relay/actuator control, ADAS, cloud sync, multi-user accounts.

---

## 2. Platform and product lines

Two product lines share one engine. `ProductLine` is configuration, not a code fork ([ADR-0003](../adr/0003-shared-core-surface-ui.md)).

```text
                    ┌─────────────────────────────────────────────┐
                    │              VKitchen Core                  │
                    │  ProductLineConfig · sources · snapshot     │
                    │  capabilities · rules · trips · storage     │
                    │  interfaces · demo · diagnostics            │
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
| Contracts | all (`CORE_API`) | uses | uses |
| Sources | ELM327, ESP32 sensor, demo | ELM327 primary; bridge optional; direct CAN later | sensor kit primary; ELM327 optional |
| Metrics | `Metric` + `MetricCapabilities` | Speed, Rpm, CoolantC, IntakeC, ThrottlePct, BatteryVolts, FuelRateLph, FuelLevelPct, EngineLoadPct, MafGps, trims, DTCs | Speed, Rpm (if available), EngineTempC, BatteryVolts, LeanAngleDeg, OdometerKm |
| Thresholds | rule engine | coolant/voltage/DTC/trim/redline | engine-temp/voltage/link; lean is post-ride only |
| Poll profile | `PollingProfile` | full cadence | slower cadence (must be no faster than Auto) |
| Screens | state + shared components | pre-drive, vitals, receipt, history, DTC catalog | pre-ride, glance, receipt, calibration |
| Features | `Feature` flags | FuelEconomy, FuelTrims, DtcCatalog, HealthTimeline, DtcRead, HeadUnit | LeanAngle, SensorKit, DtcRead |
| Surfaces | primitives | phone + watch + head unit | phone + watch |
| Quality gates | unit/lint | full matrix | APK size, startup, battery, poll rate |

`VehicleKind { TwoWheeler, FourWheeler }` is separate from `ProductLine { Auto, Rider }`: a four-wheeler could use the Rider build, and a bike with OBD could use Auto-like metrics. The `driver` flavor sets Auto/FourWheeler and the `rider` flavor sets Rider/TwoWheeler, but the engine does not assume the pairing.

Gradle's flavor dimension is **`vehicle`**, with flavors `driver` and `rider` (actual build files). It is not named `productLine`.

---

## 3. Module graph (actual implementation)

```text
                         ┌─────────────────────────────────────────┐
                         │  :core  (Kotlin/JVM, java-library)      │
                         │  dev.headunits.obd.core                 │
                         │  CORE_API: ProductLineConfig, Metric,   │
                         │  VehicleSnapshot, TelemetrySource,      │
                         │  ElmTransport, Elm327Client, decoders,  │
                         │  VK1 parser, demo, VehicleConnection,   │
                         │  SettingsRepository/TripStore interfaces│
                         └───────────────┬───────────────┬─────────┘
                                         │               │
                  ┌──────────────────────▼───┐      ┌────▼──────────────────┐
                  │ :data (Android library)  │      │ :ui (Android Compose) │
                  │ DataStore settings,      │      │ VehicleUiState,       │
                  │ trip store, platform I/O │      │ VehicleAction, shared │
                  │ (planned)                │      │ screens/components    │
                  └──────────────┬───────────┘      └────┬──────────────────┘
                                 │                       │
          ┌──────────────────────┴───────────┬───────────┴──────────┐
          │                                  │                      │
 ┌────────▼────────┐              ┌──────────▼────────┐   ┌─────────▼─────────┐
 │ :app-phone      │              │ :app-wear         │   │ :app-headunit     │
 │ apps/phone      │              │ apps/wear         │   │ apps/headunit     │
 │ driver + rider  │              │ driver + rider    │   │ driver only       │
 │ minSdk 26       │              │ minSdk 30         │   │ minSdk 26         │
 └─────────────────┘              └───────────────────┘   └───────────────────┘
```

| Module | Project dir | Type | minSdk | Responsibility |
|---|---|---|---|---|
| `:core` | `core/` | Kotlin/JVM `java-library` | JVM 17 | Frozen contracts, ELM327 protocol/client, PID decoders, VK1 parser, simulator/demo, rule/health/trip interfaces |
| `:data` | `data/` | Android library | 26 | DataStore Preferences `SettingsRepository`, JSONL `TripStore` implementation (Room phase 2), platform I/O adapters (planned) |
| `:ui` | `ui/` | Android Compose library | 26 | `VehicleUiState`, `VehicleAction`, shared surfaces/components; depends only on `:core` |
| `:app-phone` | `apps/phone` | Application | 26 | Phone UI, `driver`/`rider` flavors, app IDs `dev.headunits.obd.driver` / `.rider` |
| `:app-wear` | `apps/wear` | Application | 30 | Wear Compose UI, `driver`/`rider` flavors, same app IDs as the phone line |
| `:app-headunit` | `apps/headunit` | Application | 26 | Ambient Auto UI, `driver` only, app ID `dev.headunits.obd.driver.headunit` |

Rules:

- `:core` is Android-free; it may not import `android.*` or Compose. Platform implementations belong in `:data` or an app module.
- `:ui` depends only on `:core`; app modules depend on `:core`, `:data`, `:ui`.
- No module other than `:app-*` declares an Activity or launcher theme.
- App modules have **no debug application-ID suffix**.
- `:app-headunit` declares only the `driver` flavor; it has no rider artifact.

### 3.1 Rider build composition

The shared engine is intentional, but Rider's size/startup gates still need enforcement:

- Auto-only depth (fuel/trim panels, DTC catalog, head-unit UI) lives in `driver` flavor source sets and `:ui` composables, not in Rider navigation.
- Rider gate builds use R8 full mode + resource shrinking for the size measurement; debug builds are measured separately for regressions.
- `ProductLines.Rider` disables Auto-only features and metrics at runtime; composables check `Feature` flags before rendering.
- If Rider still misses its gate, extract an optional `:feature-obd-depth` module rather than forking the engine. Record that as a new ADR.
- Manual DI (constructors/factories) keeps optional dependencies out of Rider; no DI framework.

Pins (actual catalog): Gradle wrapper 8.14.4, JDK 17, AGP 8.13.2, Kotlin 2.4.20, Compose BOM 2026.06.01 (Material3 1.4.0, Compose UI 1.11.4), Wear Compose 1.6.2, compile/target 36, build-tools 36.0.0. They are verified together by the green GitHub Actions run on `main` (`docs/recon/toolchain.md` §7).

---

## 4. Data flow

```text
 ELM327 adapter (BLE/TCP/SPP)      ESP32 sensor kit / bridge (VK1)        Demo
            │                                  │                          │
            ▼                                  ▼                          ▼
   ┌─────────────────┐               ┌──────────────────┐        ┌──────────────────┐
   │ ElmTransport    │               │ SensorFrameParser│        │ SimulatedTelemetry│
   │ exchange(cmd)   │               │ SensorLineCodec  │        │ Source            │
   └────────┬────────┘               └────────┬─────────┘        └────────┬─────────┘
            ▼                                 │                           │
   ┌─────────────────┐                        │                           │
   │ Elm327Client    │  init, query PID,      │                           │
   │ (ObdConnection) │  read DTCs, voltage    │                           │
   └────────┬────────┘                        │                           │
            └───────────────┬─────────────────┴───────────────┬───────────┘
                            ▼                                 ▼
                 ┌─────────────────────┐            ┌─────────────────────┐
                 │ TelemetrySource     │            │ DemoVehicleConnection│
                 │ status/samples/caps │            │ (demo facade)        │
                 └──────────┬──────────┘            └──────────┬──────────┘
                            ▼                                  │
              VehicleSnapshot (nullable fields + Instant)       │
                            │                                  │
          ┌─────────────────┼──────────────────┐               │
          ▼                 ▼                  ▼               │
   ┌─────────────┐   ┌─────────────┐   ┌──────────────┐       │
   │ rules/alerts│   │ TripStore / │   │ health /     │       │
   │ (planned)   │   │ TripReceipt │   │ PreDriveCheck│       │
   └──────┬──────┘   └──────┬──────┘   └──────┬───────┘       │
          └────────────┬────┴─────────────────┘               │
                       ▼                                      │
              ┌─────────────────────┐                         │
              │ VehicleConnection   │◄────────────────────────┘
              │ status/snapshot/... │
              └──────────┬──────────┘
                         ▼
              ┌─────────────────────┐
              │ VehicleUiState (:ui)│  filtered by ProductLineConfig + capabilities
              └──┬────────┬─────────┴──────────┬──────────────┐
                 ▼        ▼                    ▼              ▼
              watch    phone              head unit       previews/demo
```

### 4.1 Invariants

1. **Single in-flight ELM327 exchange.** The adapter is a serial command/response device; concurrency corrupts responses. `ElmTransport.exchange` is suspend and serialized by the client.
2. **Snapshots are immutable values.** UI observes the latest state; slow collectors skip intermediate values.
3. **No UI reads a transport.** Only `VehicleConnection`/`VehicleUiState` cross into app modules.
4. **Failures are values.** A failed query/parse produces `Result.failure`/`ElmResponse.Error`; exceptions do not escape the engine.
5. **Capabilities precede rendering.** A metric absent from `MetricCapabilities.supported` is hidden, never zero.
6. **Read-only.** No `04`/actuation command exists in the client.

---

## 5. Public contracts (frozen in CORE_API)

`docs/architecture/CORE_API.md` is the source of truth. The table maps the brief's working names to the frozen names; no duplicate types may be introduced.

| Brief / earlier docs | Frozen in CORE_API | Notes |
|---|---|---|
| `VehicleSnapshot` | `VehicleSnapshot` | Flat nullable fields (`speedKph`, `rpm`, `coolantC`, …) plus `timestamp: Instant` |
| `ConnectionStatus` | `ConnectionStatus` | `state: ConnectionState`, `targetLabel`, `message` (not a sealed hierarchy) |
| `ObdConnection` | `Elm327Client` | Adapter-facing session: `initialize`, `query(Pid)`, `readDtcs`, `batteryVoltage` |
| `ElmTransport` | `ElmTransport` | `exchange(command, timeout): String` + `close()` (command-level, not raw bytes) |
| `ObdUiState` | `VehicleUiState` (in `:ui`) | One UI state per surface; actions are `VehicleAction` |
| `TelemetrySource` | `TelemetrySource` | `status`, `samples`, `capabilities`, `connect(target)`, `disconnect()` |
| `VehicleConnection` | `VehicleConnection` | `line`, state flows, `connect`, `runPreDriveCheck`, `refreshDtcs` |
| `HealthTimeline` | derived from `history: List<TripReceipt>` | No separate frozen type in v0.1 |
| `FuelEconomy` | `VehicleSnapshot.fuelRateLph` + `TripReceipt.fuelEconomyLp100km` | No separate frozen type |
| `DtcCatalog` | `DiagnosticTroubleCode` + description data | No separate frozen catalog interface |

### 5.1 Naming note

This is a **rename**, not a second type: the brief's `ObdConnection` is the adapter-facing session now frozen as `Elm327Client`; the brief's `ObdUiState` is the UI projection frozen as `VehicleUiState` in `:ui`. `VehicleConnection` is the app-facing aggregate that replaces the old top-level `ObdConnection` name. See the mapping table above.

### 5.2 Product configuration

```kotlin
enum class ProductLine { Auto, Rider }
enum class VehicleKind { TwoWheeler, FourWheeler }
enum class FuelType { Petrol, Diesel, Hybrid, Electric, Other }
enum class UnitSystem { Metric, Imperial }

data class VehicleProfile(
    val line: ProductLine = ProductLine.Auto,
    val kind: VehicleKind = VehicleKind.FourWheeler,
    val displayName: String = "My vehicle",
    val make: String = "",
    val model: String = "",
    val year: Int? = null,
    val fuelType: FuelType = FuelType.Petrol,
    val tankCapacityLiters: Double? = null,
    val units: UnitSystem = UnitSystem.Metric,
)

enum class Feature {
    FuelEconomy, FuelTrims, DtcCatalog, HealthTimeline,
    LeanAngle, HeadUnit, WatchTile, SensorKit, DtcRead,
}

data class ProductLineConfig(
    val line: ProductLine,
    val kind: VehicleKind,
    val metrics: Set<Metric>,
    val features: Set<Feature>,
    val pollProfile: PollingProfile,
)

object ProductLines { val Auto: ProductLineConfig; val Rider: ProductLineConfig }
```

### 5.3 Metrics and snapshots

```kotlin
enum class Metric {
    Speed, Rpm, CoolantC, EngineTempC, IntakeC, ThrottlePct,
    BatteryVolts, FuelRateLph, FuelLevelPct, EngineLoadPct,
    MafGps, ShortFuelTrimPct, LongFuelTrimPct, LeanAngleDeg, OdometerKm,
}

enum class SourceKind { Elm327Ble, Elm327Tcp, Elm327Spp, Esp32Sensor, Demo }

data class MetricCapabilities(val supported: Set<Metric>, val source: SourceKind)

data class VehicleSnapshot(
    val timestamp: Instant = Instant.now(),
    val speedKph: Int? = null,
    val rpm: Int? = null,
    val coolantC: Int? = null,
    val engineTempC: Int? = null,
    val intakeC: Int? = null,
    val throttlePct: Double? = null,
    val batteryVolts: Double? = null,
    val fuelRateLph: Double? = null,
    val fuelLevelPct: Double? = null,
    val engineLoadPct: Double? = null,
    val mafGps: Double? = null,
    val shortFuelTrimPct: Double? = null,
    val longFuelTrimPct: Double? = null,
    val leanAngleDeg: Double? = null,
    val odometerKm: Double? = null,
)
```

There is no per-metric quality flag in v0.1. Staleness is derived from `timestamp` at the UI/engine layer (budget per metric, e.g. 3 s fast / 10 s slow). `null` means unsupported or not yet sampled; the capability set disambiguates. This is a known v0.1 limitation: a stale value still shows its last number unless the UI dims it by age. PRD CORE-03 tracks the UI behavior.

### 5.4 Connection

```kotlin
enum class ConnectionState { Disconnected, Scanning, Connecting, Initializing, Connected, Error }

data class ConnectionStatus(
    val state: ConnectionState = ConnectionState.Disconnected,
    val targetLabel: String? = null,
    val message: String? = null,
)

sealed interface ConnectionTarget {
    data class Ble(val address: String, val name: String = "", val source: SourceKind = SourceKind.Elm327Ble) : ConnectionTarget
    data class Tcp(val host: String, val port: Int = 35000) : ConnectionTarget
    data class Spp(val address: String, val name: String = "") : ConnectionTarget   // provisional
    data class SensorBle(val address: String, val name: String = "") : ConnectionTarget
    data object Demo : ConnectionTarget
}

interface TelemetrySource {
    val status: StateFlow<ConnectionStatus>
    val samples: Flow<VehicleSnapshot>
    val capabilities: StateFlow<MetricCapabilities>
    suspend fun connect(target: ConnectionTarget): Result<Unit>
    suspend fun disconnect()
}
```

`ConnectionState.Error` carries `message`; user-facing strings map from it. A recoverable drop is `Error` with a retry message, not a new state.

### 5.5 ObdConnection (brief) / Elm327Client (frozen)

```kotlin
interface ElmTransport {
    suspend fun exchange(command: String, timeout: Duration = 3.seconds): String
    suspend fun close()
}

data class Pid(val mode: Int, val code: Int, val name: String, val responseBytes: Int, val minInterval: Duration)

object Pids {
    val RPM, Speed, Coolant, Intake, Throttle, ControlModuleVolts,
        FuelRate, FuelLevel, EngineLoad, Maf, ShortFuelTrim, LongFuelTrim,
        SupportedPids01, SupportedPids21, SupportedPids41: Pid
}

sealed interface ElmResponse {
    data class Data(val bytes: List<ByteArray>) : ElmResponse
    data object NoData : ElmResponse
    data object Ok : ElmResponse
    data class Error(val message: String) : ElmResponse
}

object Elm327Protocol { fun parse(raw: String): ElmResponse }

class Elm327Client(transport: ElmTransport, sleep: suspend (Duration) -> Unit = { delay(it) }) {
    suspend fun initialize(): Result<String>
    suspend fun query(pid: Pid): Result<ByteArray>
    suspend fun readDtcs(): Result<List<String>>
    suspend fun batteryVoltage(): Result<Double>
}

object PidDecoders {
    fun rpm(bytes: ByteArray): Int?
    fun speedKph(bytes: ByteArray): Int?
    fun coolantC(bytes: ByteArray): Int?
    fun intakeC(bytes: ByteArray): Int?
    fun throttlePct(bytes: ByteArray): Double?
    fun controlModuleVolts(bytes: ByteArray): Double?
    fun fuelRateLph(bytes: ByteArray): Double?
    fun fuelLevelPct(bytes: ByteArray): Double?
    fun engineLoadPct(bytes: ByteArray): Double?
    fun mafGps(bytes: ByteArray): Double?
    fun shortFuelTrimPct(bytes: ByteArray): Double?
    fun longFuelTrimPct(bytes: ByteArray): Double?
}
```

`Elm327Client` is the contract the brief called `ObdConnection`. It is the only type that may send AT/PID commands. The v0.1 command surface is init + Mode 01/03/07/0A; no clear.

### 5.6 ObdUiState (brief) / VehicleUiState (frozen)

```kotlin
interface VehicleConnection {
    val line: ProductLine
    val status: StateFlow<ConnectionStatus>
    val snapshot: StateFlow<VehicleSnapshot>
    val capabilities: StateFlow<MetricCapabilities>
    val alerts: StateFlow<List<Alert>>
    val health: StateFlow<HealthAssessment>
    val preDrive: StateFlow<PreDriveCheck?>
    val lastTrip: StateFlow<TripReceipt?>
    val history: StateFlow<List<TripReceipt>>
    val dtcs: StateFlow<List<DiagnosticTroubleCode>>

    suspend fun connect(target: ConnectionTarget): Result<Unit>
    suspend fun disconnect()
    suspend fun runPreDriveCheck(): Result<PreDriveCheck>
    suspend fun refreshDtcs(): Result<List<DiagnosticTroubleCode>>
}

// :ui
data class VehicleUiState(
    val profile: VehicleProfile,
    val connection: ConnectionStatus,
    val snapshot: VehicleSnapshot,
    val capabilities: MetricCapabilities,
    val health: HealthAssessment,
    val preDrive: PreDriveCheck?,
    val lastTrip: TripReceipt?,
    val history: List<TripReceipt>,
    val alerts: List<Alert>,
    val dtcs: List<DiagnosticTroubleCode>,
    val demoMode: Boolean,
    val busy: Boolean = false,
)

sealed interface VehicleAction {
    data class Connect(val target: ConnectionTarget) : VehicleAction
    data object Disconnect : VehicleAction
    data object RunPreDrive : VehicleAction
    data object RefreshDtcs : VehicleAction
    data object StartDemo : VehicleAction
    data class SaveProfile(val profile: VehicleProfile) : VehicleAction
    data object ClearTrips : VehicleAction
}
```

`VehicleUiState` is the frozen name for the brief's `ObdUiState`. Surfaces compose their own layout from it; no surface owns a second connection.

### 5.7 Domain records

| Record | Frozen fields (summary) |
|---|---|
| `DiagnosticTroubleCode` | `code`, `description`, `severity`, `likelyCauses` |
| `Alert` | `id`, `severity`, `title`, `detail` |
| `HealthReason` | `label`, `detail`, `severity` |
| `HealthAssessment` | `state` (`Good`/`Watch`/`Service`), `headline`, `reasons` |
| `CheckItem` | `label`, `value`, `state`, `detail` |
| `PreDriveCheck` | `kind`, `checkedAt`, `overall`, `items` |
| `TripReceipt` | id, line, kind, start/end, distance, duration, idle, avg/max speed, fuel/economy, max coolant/engine temp, start/end volts, max lean, new DTCs |
| `SettingsRepository` | `profile`, `lastTarget`, `demoMode` flows; save methods |
| `TripStore` | `append`, `recent(limit=30)`, `clear` |

There is no `quality`/`confidence`/`urgency` field in v0.1. Severity (`Info`/`Warning`/`Critical`) and health reasons carry the actionable meaning; richer catalog fields are a backlog item.

---

## 6. Transport abstraction

### 6.1 Kinds and selection

```text
VehicleProfile + ConnectionTarget
        │
        ├── Demo ───────────────► SimulatedTelemetrySource / DemoVehicleConnection
        ├── Ble(adapter) ───────► Elm327Client(BleElmTransport)
        ├── Tcp(host, port) ────► Elm327Client(TcpElmTransport)
        ├── SensorBle(name) ────► sensor TelemetrySource (VK1)
        └── Spp(adapter) ───────► Elm327Client(SppElmTransport)   [PROVISIONAL]
```

- `ConnectionTarget` is the selection; the app does not silently fall back between transports. `Demo` is always available.
- `lastTarget` is persisted via `SettingsRepository`; startup retries it once, then shows `Disconnected`/`Error` without a modal loop.
- `ElmTransport` is command-level: it owns link framing/notification assembly and returns one textual response. This keeps the frozen `Elm327Client` Android-free and makes fakes trivial.

| Kind | Android API | Notes |
|---|---|---|
| BLE | 26+ (wear 30+) | GATT central; adapter-specific service/characteristic; serialized exchanges; MTU opportunistic |
| TCP | 26+ | Wi-Fi ELM327, default port 35000 (`CORE_API`); plain socket, no TLS; at target 36 `INTERNET` is sufficient, target 37 adds `ACCESS_LOCAL_NETWORK` |
| SPP | 26+ | Classic fallback only; ESP32-S3 is BLE-only (`kitchen/raw/esp32-1.md:21`) `[PROVISIONAL]` |
| Sensor BLE | 26+ / 30+ | VK1 lines over a BLE UART service; no ELM327 |
| Demo | all | No permissions, deterministic |

### 6.2 ELM327 variance

- Adapters differ in BLE UUIDs, echo defaults, timing and clone firmware. Discovery scans for a writable/notifying pair and keeps a small local table; no single UUID is assumed.
- **Library choice:** use `no.nordicsemi.android:ble-ktx:2.11.0` (BSD-3) for GATT operations and the platform `BluetoothLeScanner` for discovery. Do not wrap discovery in the Nordic library. The dependency is planned, not yet in the catalog.
- **OBD parsing:** keep a thin clean-room parser. `obd-java-api` 1.0 is Apache-2.0 but archived/2017 and blocking-stream shaped, so it is reference-only; do not use AndroidOBD 1.9.0 (minSdk 28, license ambiguity).
- `Elm327Client` serializes exchanges. Timeouts cancel the pending command, drain stale input and count toward re-init.
- `Elm327Protocol.parse` maps `NO DATA`, `?`, `UNABLE TO CONNECT`, `BUS INIT: ...ERROR`, `BUFFER FULL`, `STOPPED`, silence and garbage to `ElmResponse` values; no exception escapes.
- SPP is a phone-side transport; the ESP32 cannot be assumed to expose Classic.

### 6.3 ESP32 sensor line protocol (VK1, frozen)

The format is comma/equals, versioned and checksummed (ADR-0006; CORE_API was amended from its initial pipe sketch, which was never implemented):

```text
VK1,ver=1,seq=1234,t=1700000000000,spd=42,rpm=3200,tmp=78,bat=12.4,lean=18,odo=12345.6*09\n
```

- Keys map to `Metric`: `spd`, `rpm`, `cool`, `tmp`, `intake`, `thr`, `bat`, `frate`, `flevel`, `load`, `maf`, `stft`, `ltft`, `lean`, `odo`. Fixed units (km/h, rpm, °C, %, V, L/h, g/s, degrees, km).
- `ver` is mandatory (currently 1), `seq` monotonic, `t` epoch millis; `*` + two hex digits is XOR of the preceding bytes; a trailing `\n` is allowed.
- Unknown keys are ignored; a missing key means unsupported, never zero; bad checksum/version/malformed field returns failure. Max 256 bytes / 20 fields.
- `SensorFrame(timestamp, sequence, values)` and `SensorFrameParser.parse(line, receivedAt)` are in `:core`; `SensorLineCodec.encode` round-trips.
- The bridge/kit emits lines at its configured rate. App-side policy: Auto may consume up to 5 Hz; **Rider caps publication at 2 Hz**. These caps are product policy, not frozen in the parser.
- BLE service UUIDs are `[PROVISIONAL]` and deliberately not the HUR Android-Auto relay UUIDs (`docs/recon/reuse.md` §6.2). Proposal: service `6E400001-B5A3-F393-E0A9-E50E24DCCA9E`, write `6E400002-…`, notify `6E400003-…`. Verify for collisions before flashing.
- Reconnect/backoff and "one central at a time" are bridge policies to be implemented; the app surfaces `ConnectionState.Error` with a message rather than corrupting frames.

### 6.4 Direct CAN (phase 2, not v1)

The source note's "₹150 CAN transceiver" is not a protocol stack (`kitchen/raw/esp32-1.md:2`; `docs/recon/idea.md` §10.1/U2). Phase 2 uses an ESP32 TWAI listen-only tap behind the same `TelemetrySource`/VK1 shape:

```text
OBD pins 6/14 ── transceiver ── ESP32-S3 TWAI (listen-only, ACK disabled)
        │                              │
        └── pins 4/16 protected, fused └── ISO-TP → VK1 → app
```

No transmit path, fused/protected supply, verified pinout and a bench simulator first (`docs/recon/idea.md` §10.3). Same `TelemetrySource` contract; no app rewrite.

---

## 7. ELM327 initialization and polling

### 7.1 Initialization

`Elm327Client.initialize()` performs (public ELM327 behavior; the recon records the same shape in HUR as a clean-room reference, `docs/recon/reuse.md` H3):

| Step | Command | Purpose |
|---|---|---|
| 1 | `ATZ` | Reset adapter |
| 2 | `ATE0` | Echo off |
| 3 | `ATL0` | Linefeeds off |
| 4 | `ATS0` | Spaces off |
| 5 | `ATSP0` | Protocol auto |
| 6 | `ATST FF` | Max timeout |
| 7 | `ATI` / `ATDPN` | Identity/protocol (diagnostics) |
| 8 | `0100`, `0120`, `0140` | Supported-PID bitmaps → capabilities |

Rules: bounded timeout per exchange (default 3 s, init may use longer); one retry per step for clone settle time; init budget ~15 s; idempotent re-init after repeated timeouts; `Result.failure` carries a typed message, never a raw exception.

### 7.2 Capability discovery

- Decode the 32-bit masks into `MetricCapabilities.supported` with `SourceKind`.
- Map metrics to `Pids`: RPM `0C`, speed `0D`, coolant `05`, intake `0F`, throttle `11`, load `04`, MAF `10`, fuel rate `5E`, fuel level `2F`, voltage `42`, trims `06/07`.
- A set bit does not guarantee a value: an individual `NoData` removes that metric from the session's supported set.
- Capabilities are cached per adapter/profile and re-probed on connect. The UI hides unsupported metrics (PRD CORE-02).

### 7.3 Polling profile (frozen defaults)

`PollingProfile` defaults in `CORE_API`:

| Field | Default |
|---|---|
| `rpm` | 100 ms |
| `speed` | 200 ms |
| `temperature` | 1 s |
| `battery` | 2 s |
| `fuel` | 1 s |
| `trims` | 1 s |

- Only one query is in flight; the scheduler is a priority queue, not parallel coroutines.
- `Pid.minInterval` is a floor; the active profile can be slower but not faster.
- `ProductLines.Rider` supplies a slower profile; its exact values must be recorded in CORE_API when fixed, and must be no faster than Auto.
- Failure backoff (implementation policy): 1 s → 30 s cap; success resets. Re-init after 3 consecutive timeouts.
- DTC reads: on connect and periodically (Auto); on connect only for Rider (no sweep while moving).
- While the phone screen is off with an active trip, keep the guardian-critical cadence; otherwise degrade to slower tiers.
- The Rider UI/publication cap is 2 Hz even if the kit emits faster (PRD R-05).

### 7.4 Parsing pipeline

```text
raw response → Elm327Protocol.parse → ElmResponse
   Data(bytes) → PidDecoders.<metric> → nullable value → VehicleSnapshot
   NoData → capability removal / unchanged snapshot
   Error → typed failure, backoff
```

Multi-frame/multi-ECU assembly is the transport's job where needed; the parser accepts the frozen `List<ByteArray>` shape. Parser vectors: TEST_PLAN §2–§5.

---

## 8. Permissions and platform constraints

### 8.1 Actual manifests

The phone and wear manifests already declare:

- `INTERNET`
- `BLUETOOTH_SCAN` with `neverForLocation`
- `BLUETOOTH_CONNECT`
- `ACCESS_FINE_LOCATION` with `maxSdkVersion="30"`
- phone: `POST_NOTIFICATIONS`
- `uses-feature bluetooth_le` required=false
- wear: `uses-feature android.hardware.type.watch` required=true, and `com.google.android.wearable.standalone=true`
- `allowBackup=false`

Missing/verify:

- API 34+ foreground-service type/permission is **not** declared yet; add it when the phone session service exists.
- The wear manifest has no `POST_NOTIFICATIONS`; add it if watch notifications (not just in-app cards/haptics) are used.
- At target 36, Wi-Fi/TCP works with `INTERNET`; `ACCESS_LOCAL_NETWORK` becomes relevant only when the project raises `targetSdk` to 37. Keep this as a target-37 migration item, not a current blocker (RISK R-10).
- No `ACCESS_BACKGROUND_LOCATION`, no `BODY_SENSORS`; keep it that way.

Flow: request only what the chosen transport needs, in context. On API 26 (Honor Pad 5), scanning needs `ACCESS_FINE_LOCATION`; on API 31+ it uses `BLUETOOTH_SCAN`/`CONNECT`; notifications are API 33+. Denial is an `Error` state with a settings action, not a crash.

### 8.2 Devices

| Device | API | Role |
|---|---|---|
| Honor Pad 5 (3/4 GB, 1920×1200) | 26 | Oldest target; large-screen phone/tablet and head-unit-like test |
| Companion phone | 36 | Newest target; BLE + local-network behavior |
| Galaxy Watch 4 Classic | Wear OS 4 / API 30+ | Watch target; rotary bezel |
| Galaxy Watch 4 non-Classic / Wear emulator | 30+ | No-bezel fallback |
| Aftermarket Android head unit | 26+ (assumed) | Auto ambient surface; no GMS guarantee |

Wear minSdk is **30** (actual build), phone/head-unit/data/ui minSdk **26**. The Rider line is not an Android Go/low-RAM variant; "Go-like" is product strategy only.

---

## 9. Threading, lifecycle and ownership

### 9.1 Threading (planned implementation)

```text
BLE/GATT callback ──► transport assembles one response ──► ElmTransport.exchange (suspend)
                                                              │
                                       Dispatchers.IO.limitedParallelism(1) serializes
                                                              ▼
                                                    Elm327Client (AT/PID)
                                                              ▼
                                            MutableStateFlow<VehicleSnapshot>
                                                              │
                                   ┌──────────────────────────┼───────────────────┐
                                   ▼                          ▼                   ▼
                              rules/alerts               TripStore            health/pre-drive
```

- **One owner per connection.** Phone service, watch app and head-unit activity each own at most one session; a watch does not relay through the phone in v1.
- **Serialized I/O.** All exchange calls run on a single-permit dispatcher; no `GlobalScope`.
- **Structured concurrency.** A `SupervisorJob` per session; `disconnect()` cancels children and closes the transport in `finally`.
- **Backpressure.** `StateFlow` conflates; alert lists are bounded (last N) rather than unbounded queues.
- **Storage.** DataStore/trip-store writes on IO; finalisation is atomic.
- **No main-thread parsing.** Decoding and rules stay off the main dispatcher; Compose only renders state.

### 9.2 Lifecycle

| Surface | Owner | Start/stop | Process death |
|---|---|---|---|
| Phone | Foreground service (planned, `connectedDevice`) | Starts on connect/auto-connect; stops after idle with no trip; notification shows read-only status | Trip/state recovers from `TripStore`; status returns to disconnected |
| Watch | App + foreground session while active | On-demand; ambient pauses rendering/polling; stops on exit | Last trip from local cache; no reconnect storm |
| Head unit | Activity, `keepScreenOn` | Starts on launch/resume; stops on pause | No background work; reconnect on resume |
| Demo | Same owner as surface | No permissions/hardware | Deterministic restart |

Ignition-off is source-derived (no RPM/speed + voltage), not an Android lifecycle event. A screen-off must not end a trip.

---

## 10. Demo mode

`SimulatedTelemetrySource` and `DemoVehicleConnection` are in `:core` (CORE_API):

- Scenarios: `Normal`, `Overheat`, `LowBattery`, `Dtc`, `Riding`.
- Deterministic tick (default 100 ms), plausible values, seeded trips in `history`, `lastTrip` available.
- Offline, no permissions; the default for previews and "Explore demo" onboarding.
- Fault injection is scenario-based in v0.1; richer injection is a backlog item.
- No AGPL simulator code is bundled. pad5's `tools/obd_sim.py` is an internal, AGPL bench aid only (`docs/recon/reuse.md` P10).

---

## 11. Watch standalone model

```text
        ┌──────────────┐        BLE         ┌──────────────────┐
        │ Galaxy Watch │◄──────────────────►│ ELM327 / ESP32   │
        │ 4 (Wear 30+) │                    │ bridge / kit     │
        └──────┬───────┘                    └──────────────────┘
               │ local cache (last trip, verdict, alert)
               │ optional Data Layer sync (phase 2姠 phone present)
               ▼
        ┌──────────────┐
        │ Phone (opt.) │
        └──────────────┘
```

- v1 is **standalone**: the watch connects directly to the last target; it works with the phone absent (PRD W-02). `wearable.standalone=true` is already in the manifest.
- It runs the same `:core` engine with the Rider/Auto config, a slower poll profile and short history.
- **Dial-first navigation:** rotation pages through Status / Live / Trip (and Codes when present) with haptic detents and a visible indicator; swipe/tap reach the same destinations. No critical action is bezel-only; devices without a bezel ignore rotary events ([ADR-0005](../adr/0005-rotary-first-watch.md)).
- It stores only the last verdict/trip and active alerts; full history and DTC detail stay on the phone.
- Trade-offs: duplicated pairing/provisioning, battery cost, and adapter single-central conflicts. The second central shows `Error`/busy rather than fighting.

---

## 12. Head-unit constraints

| Constraint | Design response |
|---|---|
| Unknown aftermarket unit, API 26+, no GMS guarantee | No Play-services APIs; minSdk 26; test on Honor Pad 5 and the unit |
| Landscape, 1920×1200-class, glance distance | Large type, ≤ 3 primary fields, safe-area padding, no dense tables |
| Moving vehicle | No text entry/settings/scroll; speed > 5 km/h or drive mode locks navigation |
| Night driving | Night palette, no white flash, luminance cap, 30 fps acceptable |
| Modest GPU/RAM | No blur/video/dynamic colour/heavy charts |
| Ignition-switched | Activity-scoped session; no boot receiver; stop on pause |
| Burn-in (panel unknown) | Avoid static bright blocks; subtle shift/dim after idle `[PROVISIONAL]` |
| Single purpose | Ambient dashboard only; no catalog/timeline/setup |
| No rider build | `:app-headunit` has only the `driver` flavor |

---

## 13. Storage and privacy

- **Local only.** `SettingsRepository` stores DataStore Preferences; `TripStore` writes JSONL trip receipts in app-private storage (implementation in `:data`). Room is deferred to phase 2. No account, upload, ads or analytics SDK.
- **Schema versioned**; export is phase 2.
- **Retention:** `TripStore.recent(limit = 30)`; raw journals are not a frozen concept.
- **Atomicity:** JSONL append is followed by an atomic finalise/rename; a crash may lose the tail, never corrupt a stored receipt.
- **Sensitive data:** trips reveal location/time patterns; no location permission is used for storage; export is user-initiated later.
- **DTC descriptions** are a curated bundled table; no proprietary database is redistributed.

---

## 14. Build and CI topology (actual)

`.github/workflows/ci.yml` exists and runs one job on a GitHub-hosted `ubuntu-latest` runner:

```yaml
- JDK 17 (temurin)
- android-actions/setup-android: platforms;android-36 build-tools;36.0.0
- gradle/actions/setup-gradle
- ./gradlew --no-daemon test lint assembleDebug
- upload-artifact: name debug-apks, path apps/*/build/outputs/apk/**/*.apk
```

That is the **exact CI command**; docs must not substitute a different command.

| Variant | Gradle task | APK location (CI glob) | App ID |
|---|---|---|---|
| Auto phone | `:app-phone:assembleDriverDebug` | `apps/phone/build/outputs/apk/driver/debug/*.apk` | `dev.headunits.obd.driver` |
| Rider phone | `:app-phone:assembleRiderDebug` | `apps/phone/build/outputs/apk/rider/debug/*.apk` | `dev.headunits.obd.rider` |
| Auto watch | `:app-wear:assembleDriverDebug` | `apps/wear/build/outputs/apk/driver/debug/*.apk` | `dev.headunits.obd.driver` |
| Rider watch | `:app-wear:assembleRiderDebug` | `apps/wear/build/outputs/apk/rider/debug/*.apk` | `dev.headunits.obd.rider` |
| Auto head unit | `:app-headunit:assembleDriverDebug` | `apps/headunit/build/outputs/apk/driver/debug/*.apk` | `dev.headunits.obd.driver.headunit` |

Rules:

- No emulator, instrumentation, screenshot or device tests in CI; those are bench/manual (TEST_PLAN §8).
- No signing secrets; debug artifacts only. Release signing is not configured.
- The first CI run failed on the original Compose/Wear pins; the corrected pins (Compose BOM 2026.06.01, Wear Compose 1.6.2) have a recorded green run on `main`. The README badge reflects live status.
- `:core` is pure JVM, so its tests run without an Android emulator; `:data`/`:ui`/apps use Android unit tests where applicable.

---

## 15. Diagnostics and observability

- A local diagnostics screen (planned) shows adapter identity/protocol, init steps, poll cadence, error counts, snapshot age, demo flag and read-only status.
- A bounded in-memory ring log (e.g., 500 lines) can be copied by the user; never uploaded.
- No crash-reporting SDK in MVP.
- Metrics M1–M9 (PRD §10) come from local counters.

---

## 16. Provisional hardware decisions

| Item | Current design | Status | Validation |
|---|---|---|---|
| ELM327 transports | BLE + TCP; SPP fallback; demo always | `[PROVISIONAL]` | Real adapters; SPP variance |
| ESP32 bridge | ESP32-S3-N16R8, BLE UART, VK1 | `[PROVISIONAL]` | Bridge runbook; UUID collision scan |
| ESP32 sensor kit | Hall speed, NTC temp, divider, MPU6050 | `[PROVISIONAL]` | Sensor-kit runbook; calibration |
| Direct CAN | TWAI listen-only, ISO 15765-4 | Phase 2, `[PROVISIONAL]` | Pinout + scope + simulator |
| HUD | BLE display, ambient dim | Phase 2, `[PROVISIONAL]` | Optical/legal bench |
| Bike RPM | Ignition pickup or none | `[PROVISIONAL]` | Kit prototype |
| Head unit | API 26+, no GMS | Assumption | Honor Pad 5 + actual unit |

Any change updates the runbook and, if architectural, an ADR.

---

## 17. Contract change policy

1. `CORE_API.md` is frozen for v0.1. Its names/signatures change only with an ADR and a coordinated update across `:core`, `:data`, `:ui` and apps.
2. This document must not invent fields or alternate types; it describes the frozen surface and marks planned behavior separately.
3. New metrics are additive: add to `Metric`, map to a source, gate by capability, then render per line.
4. A change to transport/UI/KMP/CI strategy adds or supersedes an ADR; ADRs are not rewritten to hide history.
5. New surfaces consume `VehicleUiState`; they do not add a connection path.

---

## 18. ADR index

| ADR | Decision |
|---|---|
| [0001](../adr/0001-android-first-compose.md) | Android-first Kotlin/Compose modules, not KMP, for v1 |
| [0002](../adr/0002-transport-abstraction.md) | Transport abstraction: ELM327 BLE/TCP/SPP + demo now; direct CAN later; ESP32 BLE UART |
| [0003](../adr/0003-shared-core-surface-ui.md) | Shared engine + product-line configuration, per-surface UI; no fork |
| [0004](../adr/0004-simulation-first-github-actions.md) | Simulation-first development, GitHub-hosted CI only |
| [0005](../adr/0005-rotary-first-watch.md) | Rotary-first watch navigation with touch fallback |
| [0006](../adr/0006-vk1-wire-format.md) | VK1 comma/equals, versioned, checksummed wire format |

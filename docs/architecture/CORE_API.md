# VKitchen Core API (frozen for v0.1)

Package root: `dev.headunits.obd.core`.

This is the contract shared by `:core`, `:data`, `:ui`, and the app modules. Implementations may add helpers, but must not rename or change these signatures without an ADR. The VK1 wire format was amended by [ADR-0006](../adr/0006-vk1-wire-format.md) before implementation; the rest is frozen for v0.1.

## Product lines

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

object ProductLines {
    val Auto: ProductLineConfig
    val Rider: ProductLineConfig
}
```

## Metrics and snapshots

```kotlin
enum class Metric {
    Speed, Rpm, CoolantC, EngineTempC, IntakeC, ThrottlePct,
    BatteryVolts, FuelRateLph, FuelLevelPct, EngineLoadPct,
    MafGps, ShortFuelTrimPct, LongFuelTrimPct, LeanAngleDeg, OdometerKm,
}

enum class SourceKind { Elm327Ble, Elm327Tcp, Elm327Spp, Esp32Sensor, Demo }

data class MetricCapabilities(
    val supported: Set<Metric>,
    val source: SourceKind,
)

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

## Connection

```kotlin
enum class ConnectionState { Disconnected, Scanning, Connecting, Initializing, Connected, Error }

data class ConnectionStatus(
    val state: ConnectionState = ConnectionState.Disconnected,
    val targetLabel: String? = null,
    val message: String? = null,
)

// SPP is a provisional phone-side fallback (ADR-0002).
sealed interface ConnectionTarget {
    data class Ble(
        val address: String,
        val name: String = "",
        val source: SourceKind = SourceKind.Elm327Ble,
    ) : ConnectionTarget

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

## Diagnostics, health, trips

```kotlin
enum class Severity { Info, Warning, Critical }
enum class HealthState { Good, Watch, Service }

data class DiagnosticTroubleCode(
    val code: String,
    val description: String,
    val severity: Severity = Severity.Warning,
    val likelyCauses: List<String> = emptyList(),
)

data class Alert(
    val id: String,
    val severity: Severity,
    val title: String,
    val detail: String,
)

data class HealthReason(
    val label: String,
    val detail: String,
    val severity: Severity,
)

data class HealthAssessment(
    val state: HealthState,
    val headline: String,
    val reasons: List<HealthReason> = emptyList(),
)

data class CheckItem(
    val label: String,
    val value: String,
    val state: HealthState,
    val detail: String = "",
)

data class PreDriveCheck(
    val kind: VehicleKind,
    val checkedAt: Instant,
    val overall: HealthState,
    val items: List<CheckItem>,
)

data class TripReceipt(
    val id: String,
    val line: ProductLine,
    val kind: VehicleKind,
    val startedAt: Instant,
    val endedAt: Instant,
    val distanceKm: Double,
    val durationSeconds: Long,
    val idleSeconds: Long,
    val avgSpeedKph: Double,
    val maxSpeedKph: Int,
    val fuelUsedLiters: Double? = null,
    val fuelEconomyLp100km: Double? = null,
    val maxCoolantC: Int? = null,
    val maxEngineTempC: Int? = null,
    val startBatteryVolts: Double? = null,
    val endBatteryVolts: Double? = null,
    val maxLeanDeg: Double? = null,
    val newDtcs: List<DiagnosticTroubleCode> = emptyList(),
)
```

## Vehicle connection facade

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
```

## ELM327 / OBD

```kotlin
interface ElmTransport {
    suspend fun exchange(command: String, timeout: Duration = 3.seconds): String
    suspend fun close()
}

data class Pid(
    val mode: Int,
    val code: Int,
    val name: String,
    val responseBytes: Int,
    val minInterval: Duration,
)

object Pids {
    val RPM: Pid
    val Speed: Pid
    val Coolant: Pid
    val Intake: Pid
    val Throttle: Pid
    val ControlModuleVolts: Pid
    val FuelRate: Pid
    val FuelLevel: Pid
    val EngineLoad: Pid
    val Maf: Pid
    val ShortFuelTrim: Pid
    val LongFuelTrim: Pid
    val SupportedPids01: Pid
    val SupportedPids21: Pid
    val SupportedPids41: Pid
}

sealed interface ElmResponse {
    data class Data(val bytes: List<ByteArray>) : ElmResponse
    data object NoData : ElmResponse
    data object Ok : ElmResponse
    data class Error(val message: String) : ElmResponse
}

object Elm327Protocol {
    fun parse(raw: String): ElmResponse
}

class Elm327Client(
    private val transport: ElmTransport,
    private val sleep: suspend (Duration) -> Unit = { delay(it) },
) {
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

data class PollingProfile(
    val rpm: Duration = 100.milliseconds,
    val speed: Duration = 200.milliseconds,
    val temperature: Duration = 1.seconds,
    val battery: Duration = 2.seconds,
    val fuel: Duration = 1.seconds,
    val trims: Duration = 1.seconds,
)
```

## ESP32 sensor line protocol (VK1)

Comma-separated `key=value` fields, explicit version, checksum, newline-terminated:

```
VK1,ver=1,seq=1234,t=1700000000000,spd=42,rpm=3200,tmp=78,bat=12.4,lean=18,odo=12345.6*09
```

- `ver` is mandatory and currently `1`; `seq` is monotonic per session; `t` is epoch milliseconds.
- The payload ends with `*` + two uppercase hex digits: XOR of every byte before the `*`. A trailing `\n` is allowed and is not included in the checksum.
- Fixed units: `spd` km/h, `rpm` rpm, `tmp`/`cool`/`intake` °C, `thr` %, `bat` V, `frate` L/h, `flevel` %, `load` %, `maf` g/s, `stft`/`ltft` %, `lean` degrees, `odo` km.
- Keys map to `Metric`: `spd`→Speed, `rpm`→Rpm, `cool`→CoolantC, `tmp`→EngineTempC, `intake`→IntakeC, `thr`→ThrottlePct, `bat`→BatteryVolts, `frate`→FuelRateLph, `flevel`→FuelLevelPct, `load`→EngineLoadPct, `maf`→MafGps, `stft`→ShortFuelTrimPct, `ltft`→LongFuelTrimPct, `lean`→LeanAngleDeg, `odo`→OdometerKm.
- Unknown keys are ignored (forward compatibility); a missing key means unsupported, never zero.
- Validation: max 256-byte line, max 20 fields, numeric ranges checked by the consumer; a bad checksum, unsupported version, missing `ver`, or malformed field makes `parse` return `Result.failure`. Partial lines are discarded by the transport layer.
- Framing on BLE UART: one line per notification or reassembled across notifications until `\n`; one central at a time in v1.

```kotlin
data class SensorFrame(
    val timestamp: Instant,
    val sequence: Long?,
    val values: Map<Metric, Double>,
)

object SensorFrameParser {
    fun parse(line: String, receivedAt: Instant = Instant.now()): Result<SensorFrame>
}

object SensorLineCodec {
    fun encode(frame: SensorFrame): String
}
```

## Simulator and demo

```kotlin
enum class SimScenario { Normal, Overheat, LowBattery, Dtc, Riding }

class SimulatedTelemetrySource(
    private val config: ProductLineConfig = ProductLines.Auto,
    private val scenario: SimScenario = SimScenario.Normal,
    private val tick: Duration = 100.milliseconds,
) : TelemetrySource

class DemoVehicleConnection(
    config: ProductLineConfig = ProductLines.Auto,
    scenario: SimScenario = SimScenario.Normal,
) : VehicleConnection
```

`DemoVehicleConnection` must work offline, emit plausible values, include 2–3 seeded trips in `history`, and expose `lastTrip`. It is the default for previews and "Explore demo" onboarding.

## Settings and storage interfaces

```kotlin
interface SettingsRepository {
    val profile: Flow<VehicleProfile>
    val lastTarget: Flow<ConnectionTarget?>
    val demoMode: Flow<Boolean>
    suspend fun saveProfile(profile: VehicleProfile)
    suspend fun saveTarget(target: ConnectionTarget?)
    suspend fun setDemoMode(enabled: Boolean)
}

interface TripStore {
    suspend fun append(receipt: TripReceipt)
    suspend fun recent(limit: Int = 30): List<TripReceipt>
    suspend fun clear()
}
```

## UI state (in `:ui`, depends only on core)

```kotlin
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

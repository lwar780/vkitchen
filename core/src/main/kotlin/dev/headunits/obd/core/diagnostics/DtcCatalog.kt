package dev.headunits.obd.core.diagnostics

import dev.headunits.obd.core.model.DiagnosticTroubleCode
import dev.headunits.obd.core.model.Severity

/**
 * Small curated DTC catalog for v0.1. It covers the codes an older petrol car is most
 * likely to show. The OBDex CC0 subset is the planned phase-2 expansion.
 */
object DtcCatalog {
    private val entries: Map<String, DiagnosticTroubleCode> = listOf(
        DiagnosticTroubleCode(
            "P0100", "Mass or volume air flow circuit malfunction", Severity.Warning,
            listOf("MAF sensor dirty or failing", "Intake leak after the MAF", "Wiring or connector fault"),
        ),
        DiagnosticTroubleCode(
            "P0113", "Intake air temperature sensor circuit high", Severity.Info,
            listOf("IAT sensor disconnected", "Open circuit", "Sensor fault"),
        ),
        DiagnosticTroubleCode(
            "P0117", "Engine coolant temperature circuit low", Severity.Warning,
            listOf("Coolant sensor fault", "Short to ground", "Thermostat stuck open"),
        ),
        DiagnosticTroubleCode(
            "P0128", "Coolant thermostat below regulating temperature", Severity.Warning,
            listOf("Thermostat stuck open", "Coolant temperature sensor drift", "Low coolant"),
        ),
        DiagnosticTroubleCode(
            "P0133", "Oxygen sensor circuit slow response (bank 1, sensor 1)", Severity.Warning,
            listOf("Aging upstream O2 sensor", "Exhaust leak", "Vacuum leak"),
        ),
        DiagnosticTroubleCode(
            "P0171", "System too lean (bank 1)", Severity.Warning,
            listOf("Vacuum leak", "Dirty MAF", "Weak fuel pump", "Leaking intake gasket"),
        ),
        DiagnosticTroubleCode(
            "P0172", "System too rich (bank 1)", Severity.Warning,
            listOf("Leaking injector", "High fuel pressure", "Dirty MAF", "Stuck purge valve"),
        ),
        DiagnosticTroubleCode(
            "P0300", "Random/multiple cylinder misfire detected", Severity.Critical,
            listOf("Worn plugs or coils", "Vacuum leak", "Low fuel pressure", "Valve issue"),
        ),
        DiagnosticTroubleCode(
            "P0301", "Cylinder 1 misfire detected", Severity.Critical,
            listOf("Plug or coil", "Injector", "Compression issue"),
        ),
        DiagnosticTroubleCode(
            "P0302", "Cylinder 2 misfire detected", Severity.Critical,
            listOf("Plug or coil", "Injector", "Compression issue"),
        ),
        DiagnosticTroubleCode(
            "P0303", "Cylinder 3 misfire detected", Severity.Critical,
            listOf("Plug or coil", "Injector", "Compression issue"),
        ),
        DiagnosticTroubleCode(
            "P0304", "Cylinder 4 misfire detected", Severity.Critical,
            listOf("Plug or coil", "Injector", "Compression issue"),
        ),
        DiagnosticTroubleCode(
            "P0420", "Catalyst efficiency below threshold (bank 1)", Severity.Warning,
            listOf("Aging catalytic converter", "Exhaust leak", "O2 sensor drift"),
        ),
        DiagnosticTroubleCode(
            "P0442", "Evaporative emission leak detected (small)", Severity.Info,
            listOf("Loose fuel cap", "EVAP hose", "Purge valve"),
        ),
        DiagnosticTroubleCode(
            "P0455", "Evaporative emission leak detected (large)", Severity.Warning,
            listOf("Missing or loose fuel cap", "EVAP hose disconnected", "Purge valve stuck"),
        ),
        DiagnosticTroubleCode(
            "P0500", "Vehicle speed sensor malfunction", Severity.Warning,
            listOf("Speed sensor", "Wiring", "Instrument cluster"),
        ),
        DiagnosticTroubleCode(
            "P0562", "System voltage low", Severity.Warning,
            listOf("Weak battery", "Alternator", "Belt", "Corroded ground"),
        ),
        DiagnosticTroubleCode(
            "U0100", "Lost communication with engine control module", Severity.Critical,
            listOf("CAN wiring", "ECU power/ground", "Failed ECU"),
        ),
    ).associateBy { it.code }

    fun describe(code: String): DiagnosticTroubleCode =
        entries[code.uppercase()] ?: DiagnosticTroubleCode(
            code = code.uppercase(),
            description = "Manufacturer-specific or unknown code",
            severity = Severity.Warning,
            likelyCauses = listOf("Scan with a manufacturer-specific tool for an exact diagnosis"),
        )

    fun allCodes(): List<String> = entries.keys.sorted()
}

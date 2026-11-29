package com.abarth595.obdtelemetry.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import com.abarth595.obdtelemetry.security.ObdSecurityFirewall
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

data class AbarthTelemetryData(
    val isConnected: Boolean = false,
    val statusMessage: String = "Non connesso",
    val rpm: Int = 0,
    val speedKmh: Int = 0,
    val turboBar: Float = 0.0f,
    val coolantTempC: Int = 0,
    val waterTempC: Int = 0,
    val intakeTempC: Int = 0,
    val batteryVoltage: Float = 0.0f,
    val vin: String = "",
    // Livello serbatoio in %, mediato sull'ultimo km (null = non disponibile)
    val fuelPercentAvg: Float? = null
)

class ObdBluetoothManager(context: Context) {

    companion object {
        // UUID standard Serial Port Profile (SPP) per adattatori ELM327 Bluetooth
        private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    }

    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager?.adapter

    private val _telemetryState = MutableStateFlow(AbarthTelemetryData())
    val telemetryState: StateFlow<AbarthTelemetryData> = _telemetryState.asStateFlow()

    private var socket: BluetoothSocket? = null
    private var pollingJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private var barometricKpa: Int = 101 // Default ~1.01 bar a livello del mare

    // Media del livello carburante sull'ultimo km percorso
    private data class FuelSample(val distanceM: Double, val percent: Float)
    private val fuelSamples = ArrayDeque<FuelSample>()
    private var odometerM = 0.0

    private fun updateFuelAverage(pct: Float, speedKmh: Int): Float {
        if (fuelSamples.isNotEmpty()) {
            val avg = fuelSamples.map { it.percent }.average().toFloat()
            if (pct > avg + 10f) fuelSamples.clear() // salto in su = rifornimento: riparte la media
        }
        // Campioni solo in movimento (da fermo non avanza la distanza); il primo vale sempre
        if (speedKmh >= 3 || fuelSamples.isEmpty()) {
            fuelSamples.addLast(FuelSample(odometerM, pct))
        }
        while (fuelSamples.isNotEmpty() && fuelSamples.first().distanceM < odometerM - 1000.0) {
            fuelSamples.removeFirst()
        }
        return fuelSamples.map { it.percent }.average().toFloat()
    }

    @SuppressLint("MissingPermission")
    fun getPairedDevices(): List<BluetoothDevice> {
        return try {
            bluetoothAdapter?.bondedDevices?.toList() ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun setStatus(message: String) {
        _telemetryState.value = _telemetryState.value.copy(statusMessage = message)
    }

    /**
     * Molti ELM327 (soprattutto i cloni) rifiutano la connessione "standard".
     * Proviamo 3 metodi diversi prima di arrenderci.
     */
    @SuppressLint("MissingPermission")
    private suspend fun openSocket(device: BluetoothDevice): BluetoothSocket {
        val methods = listOf<() -> BluetoothSocket>(
            { device.createRfcommSocketToServiceRecord(SPP_UUID) },
            { device.createInsecureRfcommSocketToServiceRecord(SPP_UUID) },
            {
                // Fallback "classico" per cloni ELM327: canale RFCOMM 1 diretto
                val m = device.javaClass.getMethod("createRfcommSocket", Int::class.javaPrimitiveType)
                m.invoke(device, 1) as BluetoothSocket
            }
        )
        var lastError: Exception? = null
        for (create in methods) {
            var s: BluetoothSocket? = null
            try {
                bluetoothAdapter?.cancelDiscovery()
                s = create()
                s.connect()
                return s
            } catch (e: Exception) {
                lastError = e
                try { s?.close() } catch (_: Exception) {}
                delay(500)
            }
        }
        throw IOException(
            "impossibile aprire il Bluetooth (${lastError?.message ?: "sconosciuto"}). " +
                "Controlla che l'adattatore sia associato e non connesso ad altre app"
        )
    }

    @SuppressLint("MissingPermission")
    fun connect(device: BluetoothDevice) {
        disconnect()
        _telemetryState.value = AbarthTelemetryData(
            isConnected = false,
            statusMessage = "Connessione a ${device.name ?: "OBD2"}..."
        )

        pollingJob = scope.launch {
            try {
                val btSocket = openSocket(device)
                socket = btSocket

                val input = btSocket.inputStream
                val output = btSocket.outputStream

                // Inizializzazione ELM327 (solo comandi AT whitelisted).
                // ATZ può richiedere 1-2 secondi: timeout lungo.
                setStatus("Inizializzazione adattatore...")
                sendSafeCommand(output, input, "ATZ", 3000)
                sendSafeCommand(output, input, "ATE0", 1500)
                sendSafeCommand(output, input, "ATL0", 1500)
                sendSafeCommand(output, input, "ATS0", 1500)
                sendSafeCommand(output, input, "ATH0", 1500)
                sendSafeCommand(output, input, "ATSP0", 1500)

                // La prima richiesta OBD fa partire la ricerca del protocollo
                // (fino a ~10 s): serve un timeout lungo, altrimenti sembra "non risponde".
                var ecuOk = false
                for (attempt in 1..3) {
                    setStatus("Ricerca centralina ($attempt/3)... quadro su ON?")
                    val r = sendSafeCommand(output, input, "0100", 12000)
                    if (r.contains("4100")) {
                        ecuOk = true
                        break
                    }
                    delay(1000)
                }
                if (!ecuOk) {
                    throw IOException("adattatore trovato ma la centralina non risponde (gira la chiave su ON)")
                }

                // Pressione barometrica iniziale se supportata
                val baroResp = sendSafeCommand(output, input, "0133", 2000)
                parseSingleBytePid(baroResp, "4133")?.let { baro ->
                    if (baro in 80..110) barometricKpa = baro
                }

                // Lettura VIN (Mode 09 PID 02, sola lettura). Se la centralina
                // non lo fornisce resta vuoto e l'app funziona comunque.
                val vinResp = sendSafeCommand(output, input, "0902", 5000, keepLines = true)
                val vin = parseVin(vinResp) ?: ""

                _telemetryState.value = _telemetryState.value.copy(
                    isConnected = true,
                    statusMessage = device.name ?: "ELM327 OBD2",
                    vin = vin
                )

                fuelSamples.clear()
                odometerM = 0.0
                var lastLoopMs = System.currentTimeMillis()
                var cycleCount = 0
                var failures = 0
                while (isActive) {
                    val mapResp = sendSafeCommand(output, input, "010B")
                    val mapKpa = parseSingleBytePid(mapResp, "410B")
                    val boostBar = if (mapKpa != null) {
                        ((mapKpa - barometricKpa) / 100.0f).coerceIn(0.0f, 2.5f)
                    } else {
                        _telemetryState.value.turboBar
                    }

                    val rpmResp = sendSafeCommand(output, input, "010C")
                    val rpmParsed = parseRpm(rpmResp)
                    val rpm = rpmParsed ?: _telemetryState.value.rpm

                    val speedResp = sendSafeCommand(output, input, "010D")
                    val speed = parseSingleBytePid(speedResp, "410D") ?: _telemetryState.value.speedKmh

                    // Integra la distanza percorsa (metri) dalla velocità
                    val nowMs = System.currentTimeMillis()
                    odometerM += speed / 3.6 * ((nowMs - lastLoopMs) / 1000.0)
                    lastLoopMs = nowMs

                    // Se per molti cicli non arriva nulla, la connessione è morta
                    if (mapKpa == null && rpmParsed == null) failures++ else failures = 0
                    if (failures > 25) throw IOException("nessuna risposta dalla centralina")

                    var coolant = _telemetryState.value.coolantTempC
                    var intake = _telemetryState.value.intakeTempC
                    var voltage = _telemetryState.value.batteryVoltage
                    var fuelAvg = _telemetryState.value.fuelPercentAvg

                    // Lettura lenta ogni 10 cicli: temperature e voltaggio batteria
                    if (cycleCount % 10 == 0) {
                        val coolantResp = sendSafeCommand(output, input, "0105")
                        parseSingleBytePid(coolantResp, "4105")?.let { coolant = it - 40 }

                        val intakeResp = sendSafeCommand(output, input, "010F")
                        parseSingleBytePid(intakeResp, "410F")?.let { intake = it - 40 }

                        val voltResp = sendSafeCommand(output, input, "ATRV")
                        parseVoltage(voltResp)?.let { voltage = it }

                        val fuelResp = sendSafeCommand(output, input, "012F")
                        parseSingleBytePid(fuelResp, "412F")?.let { raw ->
                            fuelAvg = updateFuelAverage(raw * 100f / 255f, speed)
                        }
                    }

                    _telemetryState.value = _telemetryState.value.copy(
                        isConnected = true,
                        rpm = rpm,
                        speedKmh = speed,
                        turboBar = boostBar,
                        coolantTempC = coolant,
                        waterTempC = coolant,
                        intakeTempC = intake,
                        batteryVoltage = voltage,
                        fuelPercentAvg = fuelAvg
                    )

                    cycleCount++
                    delay(40)
                }
            } catch (e: CancellationException) {
                throw e // disconnessione voluta: nessun messaggio di errore
            } catch (e: Exception) {
                try { socket?.close() } catch (_: Exception) {}
                socket = null
                _telemetryState.value = AbarthTelemetryData(
                    isConnected = false,
                    statusMessage = "Errore: ${e.message ?: "disconnesso"}"
                )
            }
        }
    }

    fun disconnect() {
        pollingJob?.cancel()
        pollingJob = null
        try {
            socket?.close()
        } catch (_: Exception) {
        }
        socket = null
        _telemetryState.value = AbarthTelemetryData(
            isConnected = false,
            statusMessage = "Disconnesso"
        )
    }

    private suspend fun sendSafeCommand(
        output: OutputStream,
        input: InputStream,
        command: String,
        timeoutMs: Long = 1500,
        keepLines: Boolean = false
    ): String {
        val safeCmd = ObdSecurityFirewall.sanitizeOrThrow(command)

        // Svuota eventuali risposte in ritardo del comando precedente
        while (input.available() > 0) input.read()

        output.write("$safeCmd\r".toByteArray(Charsets.US_ASCII))
        output.flush()

        val buffer = StringBuilder()
        val startTime = System.currentTimeMillis()
        while (System.currentTimeMillis() - startTime < timeoutMs) {
            if (input.available() > 0) {
                val b = input.read()
                if (b < 0) throw IOException("adattatore disconnesso")
                val ch = b.toChar()
                if (ch == '>') break
                buffer.append(ch)
            } else {
                delay(5)
            }
        }
        if (keepLines) {
            // Mantiene le righe separate (serve per le risposte multi-frame, come il VIN)
            return buffer.toString().replace('\n', '\r').split('\r')
                .map { line -> line.filter { !it.isWhitespace() }.uppercase() }
                .filter { it.isNotEmpty() }
                .joinToString("\n")
        }
        return buffer.toString()
            .filter { !it.isWhitespace() }
            .uppercase()
            .replace("SEARCHING...", "")
    }

    private fun parseSingleBytePid(response: String, header: String): Int? {
        val idx = response.indexOf(header)
        if (idx == -1 || response.length < idx + header.length + 2) return null
        val hex = response.substring(idx + header.length, idx + header.length + 2)
        return hex.toIntOrNull(16)
    }

    private fun parseRpm(response: String): Int? {
        val header = "410C"
        val idx = response.indexOf(header)
        if (idx == -1 || response.length < idx + header.length + 4) return null
        val a = response.substring(idx + 4, idx + 6).toIntOrNull(16) ?: return null
        val b = response.substring(idx + 6, idx + 8).toIntOrNull(16) ?: return null
        return ((a * 256) + b) / 4
    }

    private fun parseVin(response: String): String? {
        val data = StringBuilder()
        for (rawLine in response.split("\n")) {
            // Righe CAN multi-frame: "0:490201...", "1:...", e la riga lunghezza "014"
            var line = rawLine.replace(Regex("^[0-9A-F]:"), "")
            if (Regex("^[0-9A-F]{3}$").matches(line)) continue
            if (line.startsWith("4902")) line = line.drop(6)
            data.append(line)
        }
        val vin = data.chunked(2)
            .mapNotNull { it.toString().toIntOrNull(16)?.toChar() }
            .filter { it in 'A'..'Z' || it in '0'..'9' }
            .filter { it != 'I' && it != 'O' && it != 'Q' }
            .joinToString("")
        return if (vin.length >= 17) vin.take(17) else null
    }

    private fun parseVoltage(response: String): Float? {
        val m = Regex("(\\d+(?:\\.\\d+)?)V").find(response) ?: return null
        return m.groupValues[1].toFloatOrNull()
    }
}

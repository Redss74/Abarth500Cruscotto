package com.abarth595.obdtelemetry.security

/**
 * Firewall strettamente READ-ONLY per adattatori ELM327 OBD-II.
 * Blocca qualsiasi comando di scrittura, reset centralina (Mode 04),
 * programmazione o modifica parametri EEPROM.
 */
object ObdSecurityFirewall {

    private val allowedAtCommands = setOf(
        "ATZ",   // Reset interfaccia ELM327
        "ATE0",  // Echo off
        "ATL0",  // Linefeeds off
        "ATS0",  // Spaces off
        "ATH0",  // Headers off
        "ATSP0", // Auto protocol detection (compatibile sia Abarth 595 che JTD)
        "ATRV",  // Lettura tensione batteria
        "ATDPN"  // Descrizione numero protocollo
    )

    // Whitelist esclusiva Mode 01 (Current Data - sola lettura sensori)
    private val allowedMode01Pids = setOf(
        "0100", // PIDs supportati
        "0105", // Temperatura liquido refrigerante
        "010B", // Pressione assoluta collettore aspirazione (MAP / Turbo)
        "010C", // Giri motore (RPM)
        "010D", // Velocità veicolo (km/h)
        "010F", // Temperatura aria aspirata (IAT)
        "012F", // Livello carburante (%)
        "0133"  // Pressione barometrica assoluta (per calcolo boost relativo)
    )

    // Mode 09 (Vehicle Information - sola lettura)
    private val allowedMode09Pids = setOf(
        "0902"  // VIN (numero di telaio)
    )

    fun isCommandAllowed(rawCommand: String): Boolean {
        val normalized = rawCommand.trim().uppercase().replace(" ", "")
        if (normalized.isEmpty()) return false
        return allowedAtCommands.contains(normalized) ||
            allowedMode01Pids.contains(normalized) ||
            allowedMode09Pids.contains(normalized)
    }

    fun sanitizeOrThrow(rawCommand: String): String {
        val normalized = rawCommand.trim().uppercase().replace(" ", "")
        require(isCommandAllowed(normalized)) {
            "SICUREZZA OBD2: Comando bloccato dal firewall Read-Only ($rawCommand)"
        }
        return normalized
    }
}

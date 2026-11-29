# Abarth 595 Competizione - OBD2 Telemetry App

Applicazione Android (Kotlin + Jetpack Compose) per display auto 7 pollici landscape con collegamento Bluetooth OBD-II ELM327 in modalità strettamente Read-Only.

## Caratteristiche
- Intestazione predefinita **Abarth 595 Competizione**, modificabile a piacimento dal menu.
- Quadranti con numeri sulla scala: giri motore, velocità, pressione turbo (fondo scala **2.5 bar**).
- Dati digitali: temperatura acqua, temperatura aria, voltaggio batteria, livello carburante in litri (media sull'ultimo km).
- Lettura del VIN (numero di telaio), visibile nel menu.
- Capacità serbatoio modificabile dal menu (default 35 L).
- Firewall Read-Only (`ObdSecurityFirewall.kt`) che consente solo comandi `AT` di inizializzazione, `Mode 01` di lettura sensori e `Mode 09` per il VIN.
- Workflow GitHub Actions già incluso in `.github/workflows/android-build.yml` per generare `app-debug.apk` nel cloud.

## Come ottenere l'APK
1. Carica il progetto su GitHub (branch `main`).
2. Vai nella scheda **Actions** > **Build Abarth 595 OBD2 APK** > **Run workflow**.
3. A fine build scarica l'artefatto **Abarth595Telemetry-APK-Debug** dalla pagina del run (contiene `app-debug.apk`).

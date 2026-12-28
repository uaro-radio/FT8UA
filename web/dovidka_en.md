# FT8UA — in short

## Start in 3 steps
1. **Options → Station:** callsign and locator. Without them TX is disabled.
2. **Options → Transceiver:** how the app keys the radio.
   - **VOX** — audio from the phone goes to the radio's DATA input, VOX on the radio is on. The app can't read the radio's frequency: after every band change set the same frequency on the radio and press **Done**.
   - **CAT** — USB or Bluetooth cable. Select the model and port, then press **CAT test** and **PTT**.
3. **Level:** **Tune** in «Calling» (10 s on air) and the 🔊 button. Raise the volume until the ALC barely moves.

The app keeps time by itself (internet, GPS, stations on air). On a phone, allow **Background operation**, otherwise receiving stops when the screen is off.

## Tabs
- **Air** — all stations you hear. A highlighted row means you are being called. “worked” — you already have a QSO with this station on this band. “new on band” — a new country on this band. Green “Received me…” — the station heard you. To call a station, swipe its row to the right on a phone or click it on a PC. Options → Receive and transmit: **Row colour by status** (new country, new on band, new grid, new callsign, calling you, CQ; each colour can be changed — **Colour: …**) and **Show in «Air»** — only new stations, including **New grids on band**. **“Air” filter** — CQ only, or CQ with RR73 and 73 (stations calling or just finishing a QSO); continents are hidden in **Country filter**. **Waterfall in «Air»** — a waterfall strip above the list (on by default on a PC); tap it to move your TX frequency there.
- **Calling** — the current QSO and the TX panel: **CQ**, QSO steps, **TX**. **Tune** — a 10 s carrier at the TX frequency to set the level and the tuner (same as Options → Transceiver → **Tuning tone**). The app completes the QSO and logs it after RR73/73. A station not in the list (seen on PSK Reporter): tap the TX message → **Callsign by hand…**; the call starts as soon as it is heard.
- **Spectrum** — the waterfall. Tap a clear spot to move your TX frequency there.
- **Map** — lines to your QSOs. **Heard me (PSK)** — who received you. Tap a station — the tip has a **Call** button: after confirmation the program calls the station, as a tap on its row in **Air**, and opens **Calling**. If the station is not heard now, the call starts when it appears (waits up to 10 min; **Stop**, **CQ** or another station cancel it).
- **Log** — QSOs, filter, calendar with a daily report. Each QSO has **QRZ**, **QSL**, **Edit**. The **Log file** button shows where the auto-backup is, **Open folder** and **Save a copy** of the whole log.
- **Options** — each item has a note below it. **List view** (Options → Appearance): **Cards** or **Table** — one line per station or QSO without frames, denser (default: PC — table, phone — cards). **Font size** — for all screens.

The band button at the top selects the frequency and shows the propagation forecast. The line with a dot below it is the station status: green — all OK; yellow or red — tap it to see the cause.

## AUTO
**AUTO** on the **Calling** tab — the app looks for CQs, calls and completes QSOs by itself. Turn AUTO off (Esc on a PC) and transmitting stops. Whom to call first and when to stop: Options → Autopilot:
- **Hunt for new** — the autopilot calls and answers only stations new to your log: new countries, new countries on band, or new countries and grids on band. Manual calls are not limited.
- **Pause instead of stopping** (when «Stop if nobody answers» is set) — after that many unanswered CQs the autopilot stays silent for 5–30 min, then calls CQ again. Stations calling you are still answered during the pause.
- **Wait for a station busy with another** — the station started a QSO with someone else: the autopilot waits up to 3 min and calls again.

Two stations answered your CQ — the autopilot works the first, then calls the second (if it answered within the last 3 min). A `<...>` callsign (not decoded) is never called: wait for a message that shows it in full.

Stations from russia and belarus are never shown or called.

## Log, QRZ, QSL
- The log is copied automatically to “Downloads/FT8UA/<callsign>/ft8ua_log.adi”. **Append new QSOs** (Options → Log) — new QSOs go to the end of the file; rename the file and the program starts a new one with new QSOs only.
- ADI from other programs: Options → Log → **Import log (ADI)**. On a PC the app finds a WSJT-X or JTDX log by itself and offers **Import** in «Log» (once per file) — then «Air» shows who you have already worked.
- Loggers (UR5EQF, Log4OM, JTAlert, GridTracker): Options → Log → **Other programs (UDP)**, default address 127.0.0.1:2237. The app sends its status, decodes and logged QSOs; the logger can call a station or stop transmitting. Commands are accepted only from this device or from the given address.
- **QRZ.com** (subscription required): QSOs are uploaded to QRZ Logbook automatically; a QSL card can be e-mailed to the other station. Card design: Options → QSL card.

## From a computer
Options → Remote access. At home, open the address shown there in a browser. From outside, set a password and sign in at ft8ua.uaro.org.ua. Transmitting from there works only if you allowed it. After sign-in, the station page address contains your session: do not share it. A session lasts 4 hours. To close all sessions: Options → Remote access → «Sign out everywhere».

## Transceiver
For every radio: mode USB (or USB-D / U-DIG / DATA), filter not narrower than 2.7 kHz. Turn off noise reduction, NB, compressor and equalizer. FT8 transmits for 13 s continuously: run a QRP radio at no more than half its rated power.

**Control** (Options → Transceiver):
- **VOX** — the app only sends audio; TX is keyed by the VOX of the radio or interface (SignaLink). The app doesn't know the frequency: after a band change press **Done**.
- **CAT** — TX and frequency via cable commands. The radio follows the band selected in the app.
- **RTS / DTR** — TX via a serial port line (Digirig, home-made interfaces). Frequency via CAT if a model is selected.
- **OmniRig** (Windows) — if OmniRig already controls your radio: model **OmniRig (Windows)**, port **OmniRig 1** or **OmniRig 2**. The radio model, port and PTT are set up in the OmniRig window. The option is listed on every OS; if OmniRig is not installed, the app explains what to choose instead.
- **Hamlib rigctld** (Windows, Linux, macOS) — if rigctld controls your radio: model **Hamlib rigctld**, port **rigctld 127.0.0.1:4532**. The radio model, port and baud rate are set when starting rigctld. The option appears when rigctld is running.
- **Do not change the radio mode** — the program only sets the frequency and leaves the mode (USB, DATA, DIGI) as set on the radio. For radios where the program breaks a mode you have set.

**Levels:**
- RX: empty-band noise in the green zone of the meter, not red. Adjust on the radio (USB/DATA output level), not the speaker volume.
- TX: **Tuning tone** (10 s on air) and the 🔊 volume in the app. Raise until power stops rising (ALC barely moves), then back off a little. An overdriven signal splatters onto neighbours and decodes worse.

## Not decoding / not transmitting / nobody hears me
Start with the lamp — the line with a dot under the band button. Tap it to see the cause.

### Not decoding
- Dark waterfall, level at zero — no audio. Check the cable, audio input (Options → Audio), radio output level; on a phone — microphone permission.
- Red waterfall, the lamp reports overload — lower the level on the radio (not in the app).
- Signals visible but no decodes — the radio frequency must match the app, mode USB (not LSB), filter ≥ 2.7 kHz.
- **Δt** beyond ±1 s for all stations — clock: **Sync time** (Options → Station).

### Not transmitting
- TX won't turn on — check callsign and locator (Options → Station); with VOX press **Done**.
- The app transmits but the radio doesn't. With VOX — check VOX on the radio (interface) and the volume. With CAT — **Radio check** (Options → Transceiver); port, model, CI-V and baud rate must match the radio menu.
- The radio switches to transmit but there is no power — in the radio menu select USB (not the microphone) as the transmit audio source; on a PC check the audio output and volume.
- CAT not responding — try another port, put ferrites on the cable; on a PC close other programs using the port. **CAT test** tries other baud rates itself and keeps the one the radio answers on.
- The radio shows two COM ports — only one is needed: the one where **CAT test** shows the frequency. If they are named Enhanced and Standard — Enhanced.
- The radio hangs in TX or power jumps — RF on the cable: ferrites, a shorter USB cable, lower power.

### Nobody hears me
- Open **Heard me (PSK)** on the **Map**. If you are heard, the cause is propagation or a pile-up, not your station.
- Check the level with the tone: ALC near zero. An overdriven signal is audible but not decoded.
- TX frequency — on a clear spot of the waterfall (**Spectrum** → tap) or **Auto-pick a free TX frequency**.
- Check the antenna and SWR. With CAT (ICOM) the app warns about high SWR or ALC and stops TX at SWR ≥ 3 (Options → Transceiver → **Alarms**).

### Other
| What you see | What to do |
|---|---|
| The phone “falls asleep” | Options → Notifications and background → **Background operation** → allow |
| “Audio lost”, TX stopped | USB audio dropped out from RF pickup during TX. Ferrites on both ends of the USB cable, a shorter cable, no USB hub, antenna away from the device. Then reconnect the cable |
| The app closed | An alpha version sends its log to the author by itself; a release version offers to on next start |

Still stuck? Message UT3UTX on Telegram: what you did and when.

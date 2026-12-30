# CallerLens (Realme GT 6T)

A Truecaller-style Android Caller ID & Spam Shield app built in Kotlin + Material 3, tuned for **Realme GT 6T** (`minSdk 29`, `targetSdk 35`).

## Download APK

- **[Direct Download: CallerLens-v1.0.0.apk](https://github.com/solothegamer007-beep/CallerLens/raw/main/releases/CallerLens-v1.0.0.apk)** (11 MB)
- **File Page:** [releases/CallerLens-v1.0.0.apk](https://github.com/solothegamer007-beep/CallerLens/blob/main/releases/CallerLens-v1.0.0.apk)
- **SHA-256:** `edfd5e9dd2118a72a149274069d2f611b70de9159a69c097c3a96264b17595a9`

## Features

- **Official `CallScreeningService`:** Assigns the Android **Caller ID & Spam** role without replacing Google Dialer / ODialer, plus a `PHONE_STATE` fallback receiver for Realme UI reliability.
- **Draggable Floating Caller ID Overlay:** Shows caller name, initials, number, Indian telecom circle/carrier, source chip, spam warning banner, and quick **Block / Spam**, **Copy**, and **Dismiss** buttons.
- **Multi-Layer Caller Identification:**
  1. Saved Contacts (`ContactsContract`)
  2. Local Custom Directory & Blocklist Rules (exact or prefix match, reject or silence, CSV Import/Export)
  3. API Lookup Cache (14-day local SQLite cache)
  4. Optional Plug-in Custom REST Lookup API (supports `{number}`, `{digits}`, `{last10}`, Bearer/API key, custom JSON field paths, presets for Custom JSON / Numverify / AbstractAPI)
  5. Offline Indian Telecom Intelligence (TRAI `140*` telemarketers, `160`/`1600` regulated banking/service series, `1800`/`1860` toll-free, emergency short codes, STD landlines, approximate mobile circle/operator hints, international risk scoring)
- **Instant Demo Previews:** Built-in **Test Overlay** and **Test 140 Spam** buttons on the Home tab.

## Setup on Realme GT 6T (Realme UI)

1. Install `CallerLens-v1.0.0.apk` (allow **Install unknown apps** if prompted).
2. Open **CallerLens** and enable all 6 checklist items on the **Home** tab:
   - Caller ID & Spam Role → **CallerLens**
   - Display Over Other Apps → **ON**
   - Phone State & Call Log, Contacts, Notifications → **Allow**
   - Unrestricted Battery → **Allow**
3. Recommended Realme UI background settings (also linked under **Settings**):
   - **App Info → Battery usage** → turn ON **Allow background activity** & **Auto-launch**
   - **App Info → Pause app activity if unused** → turn **OFF**
   - **Recents** → tap `⋮` on CallerLens → **Lock**

> **Note:** No standalone APK can query Truecaller's closed private database. Out of the box, CallerLens identifies your contacts, local/CSV directory, Indian telecom prefix/circle hints, and spam rules offline. To resolve arbitrary unknown strangers in real time, configure a lookup API under **Settings → Live Lookup API**.

## Build from Source

```bash
gradle assembleRelease --no-daemon
```
Output: `app/build/outputs/apk/release/app-release.apk`

# CallerLens v2.0.0 (Realme GT 6T — Cyan Senior-Friendly Dialer)

A big, curvy, bright **Cyan** Android Dialer & Truecaller-style Caller ID app built in Kotlin + Material 3 for **Realme GT 6T** (`minSdk 29`, `targetSdk 35`).

## Download APK (Latest: v2.0.0)

- **[Direct Download: CallerLens-v2.0.0.apk](https://raw.githubusercontent.com/solothegamer007-beep/CallerLens/main/releases/CallerLens-v2.0.0.apk)**
- **File Page:** [releases/CallerLens-v2.0.0.apk](https://github.com/solothegamer007-beep/CallerLens/blob/main/releases/CallerLens-v2.0.0.apk)
- **SHA-256:** `35488162edf63e089cf2a9c348a99431599e3dab50b24c938de193eef3f31dc1`

*(Previous build: [CallerLens-v1.0.0.apk](https://github.com/solothegamer007-beep/CallerLens/blob/main/releases/CallerLens-v1.0.0.apk))*

## What's New in v2.0.0

1. **Big, Curvy Cyan Dialer UI:** Bright high-contrast cyan theme with oversized rounded keypad buttons (`0–9`, `*`, `#`), extra-large text (`20–30sp`), and a huge green **CALL** button designed to be super easy for older eyes and fingers.
2. **Phone Contacts Sync:** Dedicated **Contacts** tab syncs all phone contacts into a fast local SQLite database for instant name matching and **1-tap calling** (auto-syncs in background too).
3. **Heads-Up Name Popup Notification on Incoming Calls:** High-priority cyan notification (`PRIORITY_MAX`, `CATEGORY_CALL`) pops up the caller's name clearly at the top of the screen, alongside the big curvy white/cyan floating overlay card.
4. **Caller Name Shown When Dialing:** Live name card appears right above the keypad as you type digits, and shows an outgoing name notification + overlay when you tap **CALL**.
5. **Fast Parallel Background Internet Search:** If a number isn't saved in your contacts/directory, CallerLens immediately responds locally and simultaneously races a fast background internet lookup (plus your optional Custom REST API) to update the caller name notification/overlay/card as quickly as possible.
6. **Direct 1-Tap Calling (`CALL_PHONE`):** Optional easy-mode direct calling from Dialer, Contacts, and Calls tabs (falls back cleanly to the system dialer if disabled).

## Setup on Realme GT 6T (Realme UI)

1. Download and install `CallerLens-v2.0.0.apk` (updates right over v1.0.0 if installed).
2. Open **CallerLens** → tap **Setup** (top right of Dialer) or open **Settings**.
3. Tap **Enable** on all 6 checklist items:
   - Caller ID & Spam Role → **CallerLens**
   - Display Over Other Apps → **ON**
   - Phone & 1-Tap Calling → **Allow**
   - Contacts Sync Access → **Allow**
   - Popup Notifications → **Allow**
   - Unrestricted Battery → **Allow**
4. Open the **Contacts** tab → tap **Sync Now** once to load all contacts.
5. Recommended Realme UI anti-kill settings: **Battery → Allow background activity & Auto-launch ON**, **Pause app activity if unused OFF**, and **Lock** CallerLens in Recents.

> **Honest Note on Unknown Strangers:** No standalone APK can access Truecaller's closed private database. Out of the box, CallerLens searches your synced contacts, local/CSV directory, cached lookups, Indian telecom intel (`140*`, `160*`, STD, circles), and best-effort public web search (DuckDuckGo Instant Answer JSON). For guaranteed real-time names of arbitrary strangers, plug in a dedicated lookup API under **Settings → Custom Lookup API**.

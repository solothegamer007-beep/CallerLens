# CallerLens v3.0.0 (Android 12+ Adaptive Caller ID & Dialer)

A clean, responsive, curvy Android Dialer & Caller ID app with **Cyan default theme + 10 selectable colors**, built for **Android 12+ (`minSdk 31`, `targetSdk 35`)** including Realme GT 6T.

## Download APK (Latest: v3.0.0)

- **[Direct Download: CallerLens-v3.0.0.apk](https://raw.githubusercontent.com/solothegamer007-beep/CallerLens/main/releases/CallerLens-v3.0.0.apk)**
- **File Page:** [releases/CallerLens-v3.0.0.apk](https://github.com/solothegamer007-beep/CallerLens/blob/main/releases/CallerLens-v3.0.0.apk)
- **SHA-256:** `f41948de16992ea379f5fe4c1f91c81855285cc9a9f27b84b817dd1d911c4561`

*(Previous builds: [v2.0.0](https://github.com/solothegamer007-beep/CallerLens/blob/main/releases/CallerLens-v2.0.0.apk) • [v1.0.0](https://github.com/solothegamer007-beep/CallerLens/blob/main/releases/CallerLens-v1.0.0.apk))*

## What's New in v3.0.0

1. **Android 12+ Only (`minSdk 31`):** Cleanly targets Android 12, 13, 14, 15, and above (`targetSdk 35`).
2. **Clean, Visible Bottom Tabs:** Crisp **Dialer**, **Contacts**, **Calls**, and **Settings** bar with proper edge-to-edge `WindowInsetsCompat` padding so nothing is ever clipped by gesture bars.
3. **Refined Smaller Balanced Buttons:** Compact, comfortable rounded keypad keys (`42–56dp` auto-scaled to screen height), sleeker `Call`, `Sync`, `Find Name`, and `Test ID` buttons.
4. **Scroll Names → Number & Keypad Hide:** Scrolling down through matching contact names in the **Dialer** smoothly hides the number box & keypad so names fill the screen (tap the floating **Keypad** pill or scroll back to top to bring it right back). Also hides the Contacts search box while scrolling!
5. **Auto-Resizing Responsive UI:** Responsive `dimens.xml` tiers (`default`, `h680dp`, `sw600dp`), dynamic screen-height keypad scaling, and auto-sizing dialed number text (`autoSizeTextType="uniform"`).
6. **Cyan Default + 10 Color Themes:** Pick from **Cyan (Default)**, **Ocean Blue**, **Emerald**, **Teal**, **Purple**, **Indigo**, **Rose**, **Amber**, **Orange**, and **Slate** under **Settings → App Theme** — updates headers, bottom nav, buttons, cards, chips, switches, notifications, and the floating caller overlay live!
7. **Recent Calls with Exact Date, Time & Call Types:** Every call row clearly shows **date & time** (`dd MMM • hh:mm a`) alongside crisp badges and filter chips for **Outgoing**, **Missed**, **Dialed**, **Incoming**, **Spam**, **Blocked**, and **Unknown** (with automatic call log import when permission is granted).

## Build from Source

```bash
gradle assembleRelease --no-daemon
```
Output: `app/build/outputs/apk/release/app-release.apk`

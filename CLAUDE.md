# Goat nuuge — project guide

This file describes the app **as it is built**.

## What it does

Android app for existing Xawile system customers. It runs on a phone with a **normal Somtel
number** (eDahab) and buys US dollars with Somaliland shillings from one or more exchanger
numbers, retrying as fast as eDahab answers. One loop with Start and Stop; no SMS, no
background schedule.

- Speed is the goal. A duplicate buy is fine (owner's decision); after an unclear answer, go on.
- Dial: `*119*{exchanger 9 digits}*{shillings}#`, then the PIN goes into the pop-up.

## Stack

| | |
|---|---|
| App ID | `com.xawile.goatnuuge`, min SDK 26, target 36 |
| UI | Kotlin + Jetpack Compose (Material 3), Xawile's look (green, slate, Inter, 1 px borders) |
| Engine | Kotlin, standard Android SDK (accessibility service, foreground service) |
| Backend | Xawile's Supabase project, publishable key only, **read-only** |

Build (the system JDK breaks the build; use Android Studio's JBR):

```
.\gradlew.bat "-Dorg.gradle.java.home=C:\Program Files\Android\Android Studio\jbr" compileDebugKotlin testDebugUnitTest lintDebug
```

Release: needs `key.properties` (gitignored, see `key.properties.example`); never falls back to
the debug key. `assembleRelease` → `app/build/outputs/apk/release/app-release.apk`.

## Code map (`app/src/main/java/com/xawile/goatnuuge/`)

| File | Role |
|---|---|
| `core/Popups.kt` | Pop-up classifier, plain Kotlin, JUnit-tested (`src/test`). **B before A.** |
| `core/Numbers.kt` | Exchanger number normalising (→ 9 digits), amounts, the dial code |
| `engine/UssdService.kt` | Accessibility service: finds USSD pop-ups (all windows, topmost first, known telephony packages only, never the dialer), types the PIN once and checks the field, Send / Cancel / OK, the floating "n / 20 · Stop" pill (`TYPE_ACCESSIBILITY_OVERLAY`, keeps the screen on) |
| `engine/BuyLoop.kt` | The loop: CLEAR → SETTLE (300 ms) → dial → WAIT → answer → CLEAR. 100 ms poll + window events. Stop reasons, counting, alerts |
| `engine/RunService.kt` | Foreground service (`specialUse`), Stop action, wake lock, licence check every 30 min |
| `engine/Store.kt` | Settings, per-SIM per-day counts keyed by subscription ID + local date, Tix dedupe, last 100 buys |
| `engine/PinVault.kt` | PIN, AES-256-GCM with an Android Keystore key; also seals the session tokens |
| `engine/LogWriter.kt` | 3-day activity log on a background thread |
| `engine/Sims.kt`, `Guards.kt`, `Alerts.kt` | SIMs + call account per SIM, permissions/Xawile/lock checks, notifications |
| `net/Supabase.kt`, `net/Licence.kt` | Email sign-in, token refresh, local sign-out, licence read |
| `ui/` | Sign in, Home, Permissions, Log; `AppDialog` mirrors Xawile's `app_dialog.dart` |

## Pop-ups (lower-cased, whitespace collapsed, newest stacked answer only)

| Kind | Key | Action |
|---|---|---|
| B success | `ka sarrifatay` | count once per Tix, **Cancel**, same number |
| A PIN prompt | `ka sarrifanaysaa` | type PIN (once per dial), **Send** |
| C no dollars | `kuuguma jiro` | OK, next number |
| D daily limit | `xadiga lacagta` / `dirihu wuxuu gaadhay` | OK, stop, limit alert |
| E network | `connection problem` / `invalid mmi` | OK, same number again |
| F running | `ussd code running` | wait (60 s max) |
| G unknown | anything else | log, Cancel if input else OK, next number |

## Rules

- Never dial while any USSD pop-up (or "running…") is on screen.
- Never type the PIN into B, never press Send on B. PIN at most once per dial.
- Stops: 20 buys today on the SIM, answer D, balance in B below the amount, Stop pressed
  (immediate; if the PIN already went out, the last answer is read and counted first),
  permission / accessibility / SIM lost, licence lost, a pop-up that will not close.
- Limit alert text, exactly: `lambarkan xaddigii wuu gaadhee iska badal` (dialog + loud notification).
- PIN never leaves the phone, never logged (text read off pop-ups is scrubbed), never shown.
- Licence: `license_keys` row with `is_active = true` and `expires_at` null or `> now` (server
  compares). **Never** call `validate-license` / `license-status`, never write `license_keys`.
  Offline: last good check counts for 24 h. Sign-out is `scope=local`.
- Xawile (`nuuge_liqe`) is reference only; never change it.
- Never dial or buy anything yourself; real buys are the owner's to run.

## Not known yet

- The answer when the buyer's own shillings are too low (C may be reused). Until a sample arrives,
  C = no dollars, and the balance in B stops the loop.
- Whether the daily limit is 20 buys, an amount, or both: D stops the loop whatever the count.

## Testing status

Unit tests cover every pop-up row (A vs B especially) and number parsing. The engine has
**not** been run on a phone by the developer: window finding, typing and button labels must be
checked by the owner on a real Samsung phone.

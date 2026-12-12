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
| UI | Kotlin + Jetpack Compose (Material 3): Xawile's green/slate palette and Inter, redesigned 1.1.0 (see Design) |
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
| `net/DeviceLock.kt` | One account, one phone: phone ID and the `claim_goat_device` call |
| `ui/` | Sign in, Home, Permissions, Log; `AppDialog` mirrors Xawile's `app_dialog.dart` |

## Design (1.1.0)

- Operate-mode tool: one screen does the work. No filled "hero" slab; the status panel is an
  instrument: state line with a live dot, the count in big tabular figures, and a **20-segment
  meter** for the buyer SIM ("Buys today on SIM 1 · …").
- Settings are native grouped rows (label left, value right, chevron; a lock while running).
  Editing happens in bottom sheets (`EditSheet`), confirmations in `AppDialog`.
- Exchanger rows: ordinal, number on one line (`0657 450 000`), one ⋮ menu (Edit, Move up/down,
  Remove). Tap the row to edit.
- All numbers use tabular figures (`TextStyle.tabular()`). Sentence-case section headers.
- Logo: concept B "Hash" (the USSD # with a solid centre). Sources and concept sheet in
  `branding/`; `branding/make_icons.py` writes the launcher, notification and in-app vectors.
- Screens can be rendered to PNG by `ScreensScreenshotTest` (Robolectric + Roborazzi) into
  `app/build/outputs/roborazzi/`. Opt-in: `testDebugUnitTest -Pscreenshots` (the first run downloads
  ~200 MB of Android runtime, too slow on the office connection, so it is off by default).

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
- The 20/day limit is **per buyer SIM** (the customer's own number), keyed by subscription ID and
  local date. Switching SIM shows that SIM's own count; the SIM sheet lists each SIM's n/20.
- Stops: 20 buys today on the SIM, answer D, balance in B below the amount, Stop pressed
  (immediate; if the PIN already went out, the last answer is read and counted first),
  permission / accessibility / SIM lost, licence lost, a pop-up that will not close.
- Limit alert text, exactly: `lambarkan xaddigii wuu gaadhee iska badal` (dialog + loud notification).
- PIN never leaves the phone, never logged (text read off pop-ups is scrubbed), never shown.
- **One account, one phone** (1.2.0, owner's decision): table `goat_devices` + RPC
  `claim_goat_device(p_device_id, p_device_name)` (`supabase/migrations/2026-12-12-goat-devices.sql`,
  applied to the live project 2026-12-12). Every licence check claims first: the first phone locks
  the account; another phone gets "other_device", is signed out (`scope=local`) and told to ask
  support. Users can only read their own row; the only write path is the RPC. **To move a customer
  to a new phone, an admin deletes their row** (Supabase table editor / service role). Phone ID =
  `ANDROID_ID` (survives reinstall and updates, changes on factory reset). Separate from Xawile's
  own lock (`license_keys.device_id`), which is never touched.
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

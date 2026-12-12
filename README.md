# Goat nuuge

Android app (Kotlin + Jetpack Compose) for Xawile system customers: buys US dollars with
Somaliland shillings over eDahab (`*119*{exchanger}*{shillings}#`), retrying as fast as eDahab
answers until a buy goes through, then keeps buying, up to 20 buys per SIM per day.

**Download (latest build):**
https://github.com/JOOGDHEERE69/goat-nuuge/releases/latest/download/Goat-nuuge.apk

Sign in with your Xawile system account. A valid Xawile licence is required.

## Setup on the phone

1. Install the APK (allow installing from your browser if Android asks).
2. Sign in, then open **Permissions** and allow each item. On Android 13+, first open
   App info → ⋮ → *Allow restricted settings*, then turn on the accessibility service.
3. If Xawile system runs on the same phone, turn off its forwarding first.
4. Add exchanger numbers, the shillings per buy, choose the SIM, set the eDahab PIN, press **Start**.

See [CLAUDE.md](CLAUDE.md) for how it works.

Inter font: Copyright The Inter Project Authors, SIL Open Font License 1.1.

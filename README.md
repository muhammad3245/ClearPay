# ClearPay — Personal Finance, Shift & Paycheque Tracker (Android)

> **100% local-first, zero-account, highly customizable** shift tracker, payroll estimator, budget planner, and savings goal tracker for Android — inspired by Wealthsimple and Apple Wallet.
>
> **Looking for the iOS version?** Check out the sibling SwiftUI repository: [`ClearPay-iOS`](https://github.com/muhammad3245/ClearPay-iOS)

---

## Key Features

### Shift Tracking & Schedule Import
- **Live Clock-In / Clock-Out Timer** with instant shift completion and break tracking.
- **Custom Quick Shift Presets** — create, edit, and delete your own shift templates in Settings.
- **Monthly & Weekly Calendar** with completed, upcoming, cancelled, and holiday indicators.
- **Schedule OCR Import** — upload a screenshot or PDF of your work schedule to batch-add shifts and detect breaks automatically.
- **"After Upcoming Shifts" Projection + What-If Simulator** — preview your upcoming take-home pay and see how +1/+2/+3 extra shifts affect your balance and savings goals.

### Global & Canadian Payroll Engine
- **Canada CRA 2026 T4127 Auto Engine** covering all 13 provinces/territories, Basic Personal Amounts, EI (1.63%), and age-aware CPP exemptions (`< 18` or `>= 70`).
- **Custom Itemized Tax Breakdown / Manual % / Fixed Mode** — works anywhere worldwide (`CAD`, `USD`, `GBP`, `EUR`, `AUD`, or any custom ISO currency code).
- **Configurable Overtime & Break Rules** — choose `No Overtime`, `8h daily / 44h weekly`, `8h daily / 40h weekly`, `40h weekly`, or custom thresholds + multiplier + holiday rate + vacation pay %.
- **Paystub OCR Calibration** — scan a paystub PDF/image to auto-detect hourly wage, payroll cutoff lag, vacation pay, and extra deductions.
- **Pre-Payday Review & Payday Confirmation Workflow** — native reminders 1 day before payday and on payday to reconcile estimated vs. actual deposits without inflating balances early.

### Money Management, Goals & Analytics
- **Unified Bank & Wallet Balance** with **Safe to Spend** vs. **Earmarked in Goals** — zero double counting.
- **Dual Goal ETA Projections** — compare your regular monthly pace against your recent paycheques + upcoming shifts pace, with up to **100% Payday Auto-Split** into goals.
- **On-Device Bank Statement & Receipt Import** — supports CSV, OFX/QFX, PDF, and JPG/PNG statements with duplicate hash detection and merchant categorization.
- **Budgets & Recurring Expenses** — fully editable expense categories, income categories, payment methods, and monthly category limits.

### Deep Customization & 18 Complete Themes
- **18 Coordinated Themes** (`Wealth`, `Snow`, `Midnight`, `OLED Black`, `Warm Neutral`, `Ocean`, `Lavender`, `Forest`, `Rose`, `Sunset`, `Graphite`, `Arctic`, `Mocha`, `Emerald`, `Sakura`, `Amethyst`, `Sandstone`, `Cyber`) + **Light / Dark / System** modes with interactive live previews.
- **Typography & Scaling** — bundled Nunito + JetBrains Mono (SIL OFL) plus local `.ttf`/`.otf` font file import (such as SF Pro Rounded on personal devices) and adjustable text scale (`0.85x–1.25x`).
- **Dashboard Customization** — reorder and hide dashboard widgets, customize header subtitle format, toggle reduced motion/haptics, and configure biometric app lock.
- **Local Backup & Export** — JSON backup/restore and CSV export stored purely on-device.

---

## Tech Stack
- **Language / UI:** Kotlin, Jetpack Compose, Material 3, Custom Canvas Financial Charts
- **Persistence:** Room SQLite (`version 4` with non-destructive migrations) + Jetpack DataStore
- **Background Work:** WorkManager + Native Notification Channels + Boot Receiver
- **On-Device OCR & PDF:** Android `PdfRenderer` + ML Kit Text Recognition v2 (runs strictly offline)

---

## Building From Source

### Requirements
- Android Studio Ladybug+ (or JDK 17+)
- Android SDK 35 (`compileSdk = 35`, `minSdk = 26`)

### Commands
```bash
# Run JVM unit tests
./gradlew testDebugUnitTest

# Build Debug APK
./gradlew assembleDebug

# Build Minified Release APK
./gradlew assembleRelease
```

---

## Sibling Repository
- **iOS (SwiftUI):** [`muhammad3245/ClearPay-iOS`](https://github.com/muhammad3245/ClearPay-iOS)

---

## License
Released under the [MIT License](LICENSE).

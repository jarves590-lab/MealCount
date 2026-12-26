# MessHisab — Bachelor Mess & Meal Manager (BDT ৳)

**MessHisab** is a native Android application (Kotlin + Jetpack Compose + Material 3) built for a 7-member bachelor house in Bangladesh (**Dipu, Bayzid, Sajid, Ononno, Ayan, Efte, and Sami**) with real-time cloud sync across all roommates' phones.

## Download APK (GitHub Releases)

- Open the **Releases** section on the right sidebar of this GitHub repository (right above **Packages**), or go directly to **[Latest Release (`MessHisab.apk`)](../../releases/latest)**.
- Every push to `main`/`master` automatically builds and publishes a fresh signed **`MessHisab.apk`** via GitHub Actions (`.github/workflows/release-apk.yml`).

## Key Features

- **Real-Time 7-Phone Sync (Firebase Firestore + Google Sign-In)**
  - Sign in with Google and create a shared **Mess House** once to generate a 6-character **Mess Code**.
  - All 6 roommates enter the same Mess Code to join and see every daily meal, bazar expense, deposit, and settlement calculation update live in real time.
- **100% Accurate Monthly Calculation Engine (BDT ৳)**
  - Scoped per selected month (e.g., `Dec 2026`) without losing prior months' records.
  - Real-time **Meal Rate** (`Total Bazar / Total Meals`), **Total Bazar**, **Total Deposits**, **Cash in Hand (Mess Fund)**, and per-member **Pabe (Receivable)** / **Dibe (Payable)** / **Neutral** settlement badges.
- **Individual Member Ledger (Separate Hisab)**
  - Tap any member (**Dipu, Bayzid, Sajid, Ononno, Ayan, Efte, Sami**) to view their personal meals log, deposits, bazar trips, meal cost formula, and copy a formatted personal slip.
- **Daily Meal Sheet & Monthly Matrix**
  - Log **Lunch (দুপুর)** and **Dinner (রাত)** with `0`, `0.5`, `1`, `2`, `3` quick controls, one-tap **Mark All 1 (Full Day)**, and a full 1–31 **Monthly Meal Matrix**.
- **Dedicated Daily Bazar Cost Logging Screen**
  - Inline daily grocery expense form with buyer selector (plus custom buyer option), date stepper/calendar, quick BDT amount chips, item details, and **Personal Pocket (Auto-add to Buyer's Deposit)** vs **Mess Cash Fund** toggle to prevent double counting.
- **Interactive Analytics & Charts**
  - **Deposits vs Meal Cost (Per Member)** grouped bar chart with tap-to-inspect tooltips, **Bazar Spending Over Time**, and **Meal Share per Member**.
- **Final Report, Share & Backup**
  - One-tap **Copy WhatsApp / Messenger Summary**, native **Print / Save A4 PDF**, and **Export / Import JSON Backup**.
- **Bilingual (English & Bangla) + Smooth 120 Hz UI**
  - Instant `EN | বাং` language switcher and native 120 Hz display mode support.

## Quick Start for Roommates

1. Install the **MessHisab** APK on all 7 phones.
2. Sign in with Google.
3. One roommate taps **Create Mess House** and shares the 6-character **Mess Code** from the live sync badge in the top bar.
4. The other 6 roommates tap **Join Roommates' House** and enter the 6-character code.

## Tech Stack

- **Language & UI:** Kotlin, Jetpack Compose, Material Design 3
- **Backend & Sync:** Firebase Authentication (Google Sign-In via Jetpack Credential Manager) & Cloud Firestore
- **Architecture:** MVVM (`ViewModel` + `StateFlow` + real-time Firestore snapshot listeners)
- **Preferences & Exports:** Jetpack DataStore, Android `PdfDocument` / `PrintManager`, SAF JSON Backup

## Building the APK Locally

```bash
./gradlew :app:assembleDebug
```

The generated APK will be available at:

```text
app/build/outputs/apk/debug/app-debug.apk
```

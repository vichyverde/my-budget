# My Budget – Android app (Kotlin + Jetpack Compose)

Tracks income, basic expenses, loans received and loan payments per month, with month-end
"Total spent / Remaining", yearly totals, and pie charts. M-Pesa SMS are read on your phone and
turned into transactions automatically.

## Build & install
1. Install **Android Studio** (current stable). Open this folder (`BudgetTracker`) as a project.
   Let it sync Gradle (it downloads Gradle 8.9 and the Android SDK 34 if missing).
2. On your phone: Settings → About phone → tap *Build number* 7 times → Developer options → enable **USB debugging**.
3. Plug the phone in, pick it in the device dropdown, press **Run ▶**.
   (Or Build → Build APK(s), then copy the APK to your phone and install it.)

## First run
- Open the **Import** tab → *Allow SMS access* → *Import all M-Pesa messages now*.
- If Android refuses the permission: Settings → Apps → My Budget → ⋮ → **Allow restricted settings**.
- From then on new M-Pesa messages are captured automatically.

## Notes
- Only messages from the sender "MPESA" are read. Data never leaves the phone (no internet permission).
- Because it reads SMS, this app is for your own use – Google Play does not allow most apps to request SMS access.
- Uncategorised payments land in "Transfers to People" / "Other"; tap one in the **List** tab to fix it, tick
  "Always use this for…" and the app remembers.
- Money out includes the M-Pesa transaction cost. Fuliza draws count as a loan received, repayments as loan payments.
- Run `MpesaParserTest` (right-click → Run) to check the message parser.

## Get an installable APK without Android Studio (GitHub)
1. Create a free account at github.com and a new **private** repository.
2. Upload the contents of this folder (including the hidden `.github` folder) to it.
3. Open the **Actions** tab → the "Build APK" run → wait a few minutes → download **MyBudget-APK** (a zip containing `app-debug.apk`).
4. Copy `app-debug.apk` to your phone, tap it, and allow "Install unknown apps" when asked.

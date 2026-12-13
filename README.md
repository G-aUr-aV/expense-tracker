# Cointrack · Grove

<img src="docs/screenshots/icon.svg" alt="Cointrack forest and moon icon" width="72" height="72" />

[![Android checks](https://github.com/G-aUr-aV/expense-tracker/actions/workflows/android.yml/badge.svg?branch=main&event=push)](https://github.com/G-aUr-aV/expense-tracker/actions/workflows/android.yml)
[![CodeQL](https://github.com/G-aUr-aV/expense-tracker/actions/workflows/codeql.yml/badge.svg?branch=main)](https://github.com/G-aUr-aV/expense-tracker/actions/workflows/codeql.yml)

Cointrack is an offline expense tracker for Android 8.0 and newer. Open the keypad, type an amount and save. Cointrack keeps the last expense category and payment method visible so both are easy to change.

<p>
  <img src="docs/grove/verified/start.png" width="23%" alt="Today in Night mode with ₹380 spent and a pinned lunch" />
  <img src="docs/grove/verified/entry.png" width="23%" alt="Keypad ready to save ₹240 for Dining out via UPI" />
  <img src="docs/grove/verified/day-saved.png" width="23%" alt="Daylight on Android 15 after recording the first expense in an empty ledger" />
  <img src="docs/grove/verified/adjusted.png" width="23%" alt="A refund leaves ₹20 in the Dining out budget" />
</p>

The screenshots show synthetic purchases from Android emulator and Compose tests. **0.1.0 is a development build.** [Build and install it locally](#build-and-check).

[Full design in Figma](https://www.figma.com/design/xh4NjfCkaPDxqZunPN3gI1?node-id=5-2) · [Compare Grove with Android](docs/grove/compare.html) · [Verification notes](docs/grove.md) · [Original APK findings](docs/baseline.md) · [Android checks](https://github.com/G-aUr-aV/expense-tracker/actions/workflows/android.yml)

## First purchase

Choose a currency or restore a Grove backup. Currency is fixed for the ledger. With INR, Dining out and UPI, tap **+ → 2 → 4 → 0 → Save ₹240**. Tap Undo to reverse the save, or close and reopen the app to check that the entry persists.

- Turn on **Settings → Open on keypad** or long-press the launcher icon and choose **Add expense** to bypass Today.
- Tap the heading on the keypad to switch between expenses and income. Hold Backspace to clear the amount. Add optional details to pin a frequent purchase.
- Tap a purchase to edit, repeat, reflect on it, or record a partial refund. Refunds reduce spending on their own date. To remove the original purchase, first remove its linked refunds.
- Tap the daily total to hide or show amounts. This is a privacy aid for the display. It does not lock the app.
- In **Review**, switch between entries, categories and merchants. Search by words or amount. Tap a group to see its records. Tap the month label to return to the current month.
- In **Budgets**, set a category limit from this month or a later month. New limits preserve earlier months.
- Choose **System**, **Daylight** or **Night** and adjust motion and keypad feedback in Settings.

## Build and check

Use JDK 21, Python 3.10+, Android SDK 36 and Build Tools 36.0.0. See [development and sideloading](docs/development.md) for SDK setup, signed APK verification and update precautions. The Gradle wrapper is included.

```sh
python3 -m unittest discover -s tools -p 'test_*.py'
./gradlew assembleDebug testDebugUnitTest lintDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n dev.gaurav.cointrack/.MainActivity
```

The app uses Kotlin, Jetpack Compose, Room and integer amounts in the currency’s minor unit. The local unit tests cover amounts, refunds, budget history, reporting, encrypted backups and Excel files. Native graphics tests run under Robolectric on x86-64 Linux. The build skips that class on ARM Linux because the native library is unavailable there. CI exercises purchases, cold starts, updates and Undo on disposable Android emulators across APIs 35, 36 and 37.

## Data and compatibility

This is a new implementation of the Android app using the original app’s observed flows and fonts. The application ID is `dev.gaurav.cointrack`. It installs separately from `app.cointrack.android`. The original signing key and source were unavailable. **Keep the original app and its backups.** Grove cannot read original `.ctbackup` files. Uninstalling a build removes its private data.

Settings → Backup & export can write a password-protected `.grove` backup, preview a restore, or save one month as an unencrypted Excel workbook. Use a file location you trust. Restoring replaces the local ledger, preferences and category limits. There is no password reset. The database is stored in Android app-private storage. Only exported Grove backups have separate password encryption. There is no bank sign-in, background upload or internet permission. The Drive scheduling states in Figma are design explorations.

The backup format uses a versioned header and random per-file salt and nonce. It derives a 256-bit key with PBKDF2-HMAC-SHA256 at 600,000 iterations and authenticates the payload with AES-GCM. See [Android cryptography guidance](https://developer.android.com/privacy-and-security/cryptography) and [OWASP’s PBKDF2 guidance](https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html#pbkdf2).

## Design references

Open [the 40-screen atlas](docs/grove/index.html) or the [side-by-side comparison](docs/grove/compare.html) in a browser from a local checkout. Switch between Today, Entry and Saved to inspect the selected design beside the Compose rendering. The [original three-way comparison](docs/preview/index.html) is interactive with fictional data. [Design notes](docs/design.md) explain the research and assumptions. DM Sans, DM Serif Text and Lucide licenses are bundled in [app assets](app/src/main/assets/licenses). The two landscapes were generated for this project.

## Project resources

| Path | Purpose |
| --- | --- |
| [app/src/main](app/src/main) | Compose screens, Room storage, backups and export |
| [app/src/test](app/src/test) · [schemas](app/schemas) | Unit and UI tests, versioned Room schemas |
| [tools](tools) · [workflows](.github/workflows) | APK policy, emulator checks and automation |

[Product](PRODUCT.md) · [Design](DESIGN.md) · [Privacy and permissions](docs/privacy.md) · [Changelog](docs/Changelog.md) · [Contributing](.github/CONTRIBUTING.md) · [Security](.github/SECURITY.md)

Cointrack is distributed under the [MIT license](LICENSE). Third-party fonts and icons retain their bundled licenses.

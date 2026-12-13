# Cointrack

<img src="docs/screenshots/icon.svg" alt="Cointrack forest and moon icon" width="72" height="72" />

[![Android checks](https://github.com/G-aUr-aV/expense-tracker/actions/workflows/android.yml/badge.svg?branch=main&event=push)](https://github.com/G-aUr-aV/expense-tracker/actions/workflows/android.yml)
[![CodeQL](https://github.com/G-aUr-aV/expense-tracker/actions/workflows/codeql.yml/badge.svg?branch=main)](https://github.com/G-aUr-aV/expense-tracker/actions/workflows/codeql.yml)

Cointrack is an offline-first expense tracker for Android 8.0 and newer. Open the keypad, type an amount and save. Quick pick suggests a category and payment method from your history. Change either before saving, then explore spending by day, merchant, category or account.

<p>
  <img src="docs/grove/quick-pick/quick-pick.png" width="23%" alt="The ₹240 draft with two named UPI banks and a merchant suggestion" />
  <img src="docs/grove/quick-pick/wallet.png" width="23%" alt="Wallet with one RuPay card and two bank accounts" />
  <img src="docs/grove/quick-pick/day-report.png" width="23%" alt="Monthly comparison and account breakdown in Daylight" />
  <img src="docs/grove/quick-pick/upcoming.png" width="23%" alt="A renewal, a card due date and optional reminders in Night" />
</p>

These are native Compose test renders with fictional purchases in Cointrack 0.2.0. [Build and install it locally](#build-and-check).

[Full design in Figma](https://www.figma.com/design/xh4NjfCkaPDxqZunPN3gI1?node-id=5-2) · [Compare Grove with Android](docs/grove/compare.html) · [Verification notes](docs/grove.md) · [Original APK findings](docs/baseline.md) · [Android checks](https://github.com/G-aUr-aV/expense-tracker/actions/workflows/android.yml)

## New in 0.3.0 · Google Drive and Sheets

You can keep using Cointrack without a Google account. To sync, open **Settings → Backup & export → Google Drive & Sheets**, connect your account and choose either or both options.

| Option | What appears in your Drive |
| --- | --- |
| **Encrypted backups** | Up to seven daily copies of your ledger, wallet, routines and settings. Keep your backup password somewhere safe. You need it to restore on another phone. |
| **Monthly spreadsheets** | One Google Sheet and one Excel workbook per month. Each has Overview, Transactions, Budget and Accounts tabs. Anyone with file access can read the contents, including your notes. |

<p>
  <img src="docs/screenshots/cloud.png" width="30%" alt="Google sync setup in Night with separate backup and spreadsheet explanations" />
  <img src="docs/screenshots/day-cloud.png" width="30%" alt="Google account connection and privacy controls in Daylight" />
  <img src="docs/screenshots/queued.png" width="30%" alt="A saved change queued for sync with a fictional account" />
</p>

**Edit transactions on your phone.** Cointrack saves offline and queues changes until Android can sync them. Edits, deletions and moves between months update the reports. Changes made directly in a spreadsheet can be overwritten. Open **Google sync** to check the last successful sync, retry or open the current month’s Sheet.

[Set up sync and restore a backup](docs/google-sync.md) · [Privacy policy](https://g-aur-av.github.io/expense-tracker/privacy.html) · [Changelog](docs/Changelog.md)

## First purchase

Choose a currency or restore a Cointrack backup. Currency is fixed for the ledger. With INR, Dining out and UPI, tap **+ → 2 → 4 → 0 → Save ₹240**. Tap Undo to reverse the save, or close and reopen the app to check that the entry persists.

- Turn on **Settings → Open on keypad** or long-press the launcher icon and choose **Add expense** to bypass Today.
- Tap the heading on the keypad to switch between expenses, income and transfers. Hold Backspace to clear the amount. Tap Merchant to add a note or pin a frequent purchase.
- Tap a purchase to edit, repeat, reflect on it, or record a partial refund. Refunds reduce spending on their own date. To remove the original purchase, first remove its linked refunds.
- Tap the daily total to hide or show amounts. This is a privacy aid for the display. It does not lock the app.
- In **Review**, switch between entries, categories and merchants. Search by words or amount. Tap a group to see its records. Tap the month label to return to the current month.
- In **Budgets**, set a category limit from this month or a later month. New limits preserve earlier months.
- Choose **System**, **Daylight** or **Night** and adjust motion and keypad feedback in Settings.

## Quick pick

1. In **Today → Wallet**, add a nickname for each bank, credit card or RuPay card. Set an optional statement and due day. Pin a favourite account or let recent use determine the order.
2. From the keypad, tap the other account to switch instantly. Tap **…** to see the full wallet or add a source. Choose **Merchant** for recent places and notes. A saved rule takes priority over purchase history. Otherwise the app suggests a payment used on at least four of the last five visits. You always review and save.
3. Choose **Routines** to save variable or fixed amounts, pin launcher shortcuts and plan weekly, monthly or annual payments. Logging a renewal advances its date. Use a purchase’s detail page to mark a pending refund.
4. Open **Review** for monthly comparisons, then select a day, account, category, method or merchant to see the entries. A RuPay payment made over UPI appears under the card in Accounts and UPI in Methods. It counts once. Record the full bill payment from the card statement as a transfer.
5. Share a payment screenshot or text from another app to open an editable receipt draft. Check every field. Recognition works offline with the bundled English model. Duplicate detection is a prompt, and raw receipts stay out of the ledger.

## Build and check

Use JDK 21, Python 3.10+, Android SDK 36 and Build Tools 36.0.0. See [development and sideloading](docs/development.md) for SDK setup, signed APK verification and update precautions. The Gradle wrapper is included.

```sh
python3 -m unittest discover -s tools -p 'test_*.py'
./gradlew assembleDebug testDebugUnitTest lintDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n dev.gaurav.cointrack/.MainActivity
```

The app uses Kotlin, Jetpack Compose, Room and integer amounts in the currency’s minor unit. The local unit tests cover amounts, refunds, budget history, reporting, encrypted backups and Excel files. Native graphics and Room upgrade tests use Robolectric 4.18.1 on x86-64 and ARM64 Linux. CI exercises purchases, cold starts, updates and Undo on disposable Android emulators across APIs 35, 36 and 37.

## Data and compatibility

This is a new implementation of the Android app using the original app’s observed flows and fonts. The application ID is `dev.gaurav.cointrack`. It installs separately from `app.cointrack.android`. The original signing key and source were unavailable. **Keep the original app and its backups.** Cointrack 0.3 cannot read original `.ctbackup` files. Uninstalling a build removes its private data.

**Settings → Backup & export** offers a password-encrypted `.cointrack` backup, a restore preview for new and older `.grove` backups, and an unencrypted monthly Excel file. Store the password safely. It cannot be reset. The app-private Room database has no separate password encryption.

For a custom build, register the Android package and signing certificate in your own Google Cloud project before using [Google sync](docs/google-sync.md#development-and-checks). The local ledger and manual export work without that setup.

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

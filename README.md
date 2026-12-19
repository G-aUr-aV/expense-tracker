# Cointrack

<img src="docs/screenshots/icon.svg" alt="Cointrack" width="72" height="72" />

[![Android checks](https://github.com/G-aUr-aV/expense-tracker/actions/workflows/android.yml/badge.svg?branch=main&event=push)](https://github.com/G-aUr-aV/expense-tracker/actions/workflows/android.yml)
[![CodeQL](https://github.com/G-aUr-aV/expense-tracker/actions/workflows/codeql.yml/badge.svg?branch=main)](https://github.com/G-aUr-aV/expense-tracker/actions/workflows/codeql.yml)
[![Ask DeepWiki](https://img.shields.io/badge/Ask-DeepWiki-4B32C3)](https://deepwiki.com/G-aUr-aV/expense-tracker)

Cointrack is an offline-first expense tracker for Android 8.0 and newer. Type the amount and save. Check a day, compare months or open a purchase to correct it. No account is required.

<p>
  <img src="docs/screenshots/coast.png" width="23%" alt="Coast at night, with a tram above the selected week" />
  <img src="docs/screenshots/christmas.png" width="23%" alt="Christmas under the northern lights" />
  <img src="docs/screenshots/koi.png" width="23%" alt="Koi and lilies around the daily total" />
  <img src="docs/screenshots/orbit.png" width="23%" alt="Orbit at night with a ringed planet" />
</p>

These are native Android renders with fictional purchases. [Build locally](#build-and-check) · [Compare light, dark and pure black](docs/themes.md) · [Release history](docs/Changelog.md)

## 1.0 · Postcards

- **Pick a scene.** Choose Coast, Christmas, Koi or Orbit when you start. Open **Settings → Appearance** to preview another scene with your own total. Follow the system or choose Light, Dark or Pure black. Each scene has its own brief animation when you save. Reduce motion turns these effects off.
- **Fill in a missed purchase.** Select a day on the week strip or tap the date to go farther back. Add and Repeat use that date. Review the draft, save, then tap **Back to today**.
- **Read the month.** Tap the monthly total. Switch between the trend and spending calendar, then open an individual day. Tap the month heading for a year of net spending. Select any month or jump back with **This month**.
- **Open Recap** to see purchases, refunds and net spending together. Swipe to see category shares, busy weekdays and frequent merchants. Tap a category or merchant to inspect its entries. Back takes you to the same page.
- **Check limits.** In Budgets, the ring shows spending in categories with limits. See which ones are over, inspect the purchases or use last month’s spending for a new limit. Changes to future limits keep earlier months intact.

<p>
  <img src="docs/screenshots/entry.png" width="23%" alt="Entering ₹240 for Dining out" />
  <img src="docs/screenshots/calendar.png" width="23%" alt="December calendar showing purchases and a refund" />
  <img src="docs/screenshots/recap.png" width="23%" alt="December recap with net spending and biggest purchase day" />
  <img src="docs/screenshots/budgets.png" width="23%" alt="Budget limits and category progress" />
</p>

## Wallet and Quick pick

- **Add account** on Today opens the bank and card list when the wallet is empty. You can also hold **Wallet** in navigation or tap **Wallet → Add account**. Tap an account name to start a purchase, its monthly spending to see the underlying entries, or its pencil to edit details.
- **UPI, Credit and Debit** each have their own list. Saved banks appear once under UPI. Older bank transactions retain their original payment label. Compatible credit cards offer a choice of card or UPI on the same account.
- Choose from [nine credit card designs](docs/screenshots/catalog.png), including separate Sapphiro Mastercard and American Express entries. Use the optional last four digits to tell cards apart. Keep full numbers out of Cointrack. The suffix is saved in encrypted backups and omitted from monthly reports. Nicknames and notes are included in reports.
- [Merchant shortcuts](docs/screenshots/merchants.png) cover 17 shopping, grocery, travel and entertainment services. Amazon and Amazon Now have independent histories. Type a name to use any other merchant.
- Tap the current payment on the keypad to [switch cards](docs/screenshots/cards.png) or pay with cash. Use **+ Add** to save a new account without losing the amount.

## Google Drive and Sheets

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
- Tap the heading on the keypad to switch between expenses, income and transfers. Hold Backspace to clear the amount. Tap Merchant to pick a place. Use the pencil beside it to add a note or pin a frequent purchase.
- Tap a purchase to edit, repeat, reflect on it, or record a partial refund. Refunds reduce spending on their own date. To remove the original purchase, first remove its linked refunds.
- Tap the daily total to hide or show amounts. This is a privacy aid for the display. It does not lock the app.
- In **Review**, switch between entries, accounts and categories. **More** opens merchants and payment methods. Tap **Search → Filter transactions** to search all months, filter by account, type or amount and sort the results.
- In **Budgets**, set a category limit from this month or a later month. New limits preserve earlier months.
- Tap the calculator on the keypad to divide a bill. For ₹684, choose **÷ → 2 → Use ₹342**. Check what will be left in the category budget before saving.

## Quick pick

1. Open **Wallet → Add account**. Choose a bank or card, customize its nickname and pin it if you like. Credit cards can have a statement day and a due day. For cards you already saved, tap the pencil and choose **Change design**.
2. Select a merchant to suggest a category and payment. An explicit rule takes priority over history. Otherwise the app can suggest a payment used on at least four of the last five visits. Manual changes take priority. Review the amount and tap Save.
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

The app uses Kotlin, Jetpack Compose, Room and integer amounts in the currency’s minor unit. Tests cover amounts, refunds, budgets, reporting, encrypted backups and Excel files. After running them, use `python3 tools/preview.py` to generate a standalone HTML comparison from the Android frames. Native graphics and Room upgrade tests use Robolectric 4.18.1 on x86-64 and ARM64 Linux. CI exercises purchases, cold starts, updates, Undo, bank creation and calculating a purchase on disposable Android emulators across APIs 35, 36 and 37.

## Data and compatibility

This is a new implementation of the Android app using the original app’s observed flows and fonts. The application ID is `dev.gaurav.cointrack`. It installs separately from `app.cointrack.android`. The original signing key and source were unavailable. **Keep the original app and its backups.** Cointrack cannot read original `.ctbackup` files. Uninstalling a build removes its private data.

**Settings → Backup & export** offers a password-encrypted `.cointrack` backup, a restore preview for new and older `.grove` backups, and an unencrypted monthly Excel file. Store the password safely. It cannot be reset. The app-private Room database has no separate password encryption.

For a custom build, register the Android package and signing certificate in your own Google Cloud project before using [Google sync](docs/google-sync.md#development-and-checks). The local ledger and manual export work without that setup.

The backup format uses a versioned header and random per-file salt and nonce. It derives a 256-bit key with PBKDF2-HMAC-SHA256 at 600,000 iterations and authenticates the payload with AES-GCM. See [Android cryptography guidance](https://developer.android.com/privacy-and-security/cryptography) and [OWASP’s PBKDF2 guidance](https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html#pbkdf2).

## Design references

Read the [current design notes](DESIGN.md) and [brand asset sources](docs/brands.md). The [theme guide](docs/themes.md) describes how to add an edition and test its contrast, motion and persistence. The [Figma board](https://www.figma.com/design/xh4NjfCkaPDxqZunPN3gI1?node-id=5-2), [40-screen atlas](docs/grove/index.html), [side-by-side comparison](docs/grove/compare.html) and [original APK research](docs/baseline.md) document previous versions.

## Project resources

| Path | Purpose |
| --- | --- |
| [app/src/main](app/src/main) | Compose screens, Room storage, backups and export |
| [app/src/test](app/src/test) · [schemas](app/schemas) | Unit and UI tests, versioned Room schemas |
| [tools](tools) · [workflows](.github/workflows) | APK policy, emulator checks and automation |

[Product](PRODUCT.md) · [Design](DESIGN.md) · [Privacy and permissions](docs/privacy.md) · [Changelog](docs/Changelog.md) · [Contributing](.github/CONTRIBUTING.md) · [Security](.github/SECURITY.md)

Cointrack is distributed under the [MIT license](LICENSE). Third-party fonts and icons retain their bundled licenses. Merchant marks and bank artwork belong to their respective owners and are excluded from the MIT license.

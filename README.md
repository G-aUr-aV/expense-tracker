# Cointrack

<img src="docs/screenshots/icon.svg" alt="Cointrack forest and moon icon" width="72" height="72" />

[![Android checks](https://github.com/G-aUr-aV/expense-tracker/actions/workflows/android.yml/badge.svg?branch=main&event=push)](https://github.com/G-aUr-aV/expense-tracker/actions/workflows/android.yml)
[![CodeQL](https://github.com/G-aUr-aV/expense-tracker/actions/workflows/codeql.yml/badge.svg?branch=main)](https://github.com/G-aUr-aV/expense-tracker/actions/workflows/codeql.yml)

Cointrack is an offline-first expense tracker for Android 8.0 and newer. Open the keypad, type an amount and save. Quick pick suggests a category and payment method from your history. Change either before saving, then explore spending by day, merchant, category or account.

<p>
  <img src="docs/screenshots/today-day.png" width="23%" alt="Daylight showing the daily total and recent purchases" />
  <img src="docs/screenshots/selected-card.png" width="23%" alt="Amazon Now purchase with Sapphiro Amex and a fictional suffix" />
  <img src="docs/screenshots/upi.png" width="23%" alt="UPI with one entry for each bank" />
  <img src="docs/screenshots/wallet-day.png" width="23%" alt="Wallet showing credit cards and spending for December" />
</p>

Native Android test renders use fictional purchases and card endings. [Build and install locally](#build-and-check).

## New in 0.5.0

- **Calculate a share.** Enter ₹684, tap the amount or calculator, then choose **÷ → 2 → Use ₹342**. Your merchant, date and account stay in the draft. You can still close the calculator without applying anything.
- **Check the budget before saving.** If Groceries has a limit, the keypad shows how much will remain after this purchase. Editing an existing purchase replaces its previous contribution. Hiding amounts hides the preview.
- **Find a past charge.** Open **Review → Search → Filter transactions**. Select **All months**, choose an account, narrow the amount or entry type and sort by size. Search also recognizes the last four digits you saved. Open an entry and return to the same results.
- **Safer sync.** When Cointrack cannot identify the right Drive copy or finds that a managed Sheet lost its tabs, it flags the problem for review. [Recovery instructions](docs/google-sync.md#recover-a-monthly-report) cover how to preserve a modified Sheet.

<p>
  <img src="docs/screenshots/math.png" width="23%" alt="Calculator dividing a shared grocery bill by two" />
  <img src="docs/screenshots/budget-preview.png" width="23%" alt="Grocery budget after saving an Amazon Now purchase" />
  <img src="docs/screenshots/filter-options.png" width="23%" alt="Review filters for month, type, account, amount and order" />
  <img src="docs/screenshots/matching.png" width="23%" alt="The two matching HDFC Bank journeys in different months" />
</p>

## Wallet and Quick pick

- **Today → Add account** opens the bank and card list. Wallet also has a permanent spot in bottom navigation. Tap a wallet row to start a purchase or its pencil to edit details.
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
- In **Review**, switch between entries, accounts and categories. **More** opens the merchant and payment method reports. Search by words or amount. Tap a group to see its records. Tap the month label to return to the current month.
- In **Budgets**, set a category limit from this month or a later month. New limits preserve earlier months.
- Choose **System**, **Daylight** or **Night** and adjust motion and keypad feedback in Settings.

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

The app uses Kotlin, Jetpack Compose, Room and integer amounts in the currency’s minor unit. The local unit tests cover amounts, refunds, budget history, reporting, encrypted backups and Excel files. Native graphics and Room upgrade tests use Robolectric 4.18.1 on x86-64 and ARM64 Linux. CI exercises purchases, cold starts, updates, Undo, bank creation and calculating a purchase on disposable Android emulators across APIs 35, 36 and 37.

## Data and compatibility

This is a new implementation of the Android app using the original app’s observed flows and fonts. The application ID is `dev.gaurav.cointrack`. It installs separately from `app.cointrack.android`. The original signing key and source were unavailable. **Keep the original app and its backups.** Cointrack cannot read original `.ctbackup` files. Uninstalling a build removes its private data.

**Settings → Backup & export** offers a password-encrypted `.cointrack` backup, a restore preview for new and older `.grove` backups, and an unencrypted monthly Excel file. Store the password safely. It cannot be reset. The app-private Room database has no separate password encryption.

For a custom build, register the Android package and signing certificate in your own Google Cloud project before using [Google sync](docs/google-sync.md#development-and-checks). The local ledger and manual export work without that setup.

The backup format uses a versioned header and random per-file salt and nonce. It derives a 256-bit key with PBKDF2-HMAC-SHA256 at 600,000 iterations and authenticates the payload with AES-GCM. See [Android cryptography guidance](https://developer.android.com/privacy-and-security/cryptography) and [OWASP’s PBKDF2 guidance](https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html#pbkdf2).

## Design references

Read the [current design notes](DESIGN.md) and [brand asset sources](docs/brands.md). The [Figma board](https://www.figma.com/design/xh4NjfCkaPDxqZunPN3gI1?node-id=5-2), [40-screen atlas](docs/grove/index.html), [side-by-side comparison](docs/grove/compare.html) and [original APK research](docs/baseline.md) document previous versions.

## Project resources

| Path | Purpose |
| --- | --- |
| [app/src/main](app/src/main) | Compose screens, Room storage, backups and export |
| [app/src/test](app/src/test) · [schemas](app/schemas) | Unit and UI tests, versioned Room schemas |
| [tools](tools) · [workflows](.github/workflows) | APK policy, emulator checks and automation |

[Product](PRODUCT.md) · [Design](DESIGN.md) · [Privacy and permissions](docs/privacy.md) · [Changelog](docs/Changelog.md) · [Contributing](.github/CONTRIBUTING.md) · [Security](.github/SECURITY.md)

Cointrack is distributed under the [MIT license](LICENSE). Third-party fonts and icons retain their bundled licenses. Merchant marks and bank artwork belong to their respective owners and are excluded from the MIT license.

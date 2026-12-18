# Privacy and permissions

Cointrack stores your ledger on the Android device. No account is required. Internet and network-state permissions support optional Google sync. There is no advertising, analytics or bank connection. [Public privacy policy](https://g-aur-av.github.io/expense-tracker/privacy.html)

## On the device

- Purchases, income, refunds, dates, merchants, notes, reflections, bank and card nicknames, optional last four card digits, card designs, statement days, routines, payment labels, categories, preferences and budget changes are stored in an app-private Room database. The database has no separate passphrase encryption.
- Android can retain a draft as saved activity state. **Hide amounts** masks totals, transaction rows and amounts in the Appearance preview. Drafts and editors can still show the numbers you are entering or changing. It does not authenticate the user, encrypt the database or prevent screenshots.
- The launcher and Add expense shortcut open the app. It requests no contacts, SMS, location or broad storage access. The compiled manifest includes AndroidX's signature-level internal permission and a profile receiver guarded by Android's DUMP permission.
- Android app backup is disabled. Database files are excluded from cloud backup and device transfer in the extraction rules. Make your own backup before replacing a device, clearing storage or uninstalling. Those last two actions remove the app's private copy.

## Payments and sharing

- Use a nickname and optionally the final four card digits. Encrypted backups include the optional suffix. Monthly Google Sheets and Excel exports omit this field. Digits typed in the nickname or notes appear in reports. Cointrack does not need bank logins, PINs, full account numbers or full card numbers. Merchant suggestions use the last five matching purchases on this device. You can disable learning or remove individual merchant rules in Routines.
- Android can send a payment text or screenshot you choose to share with Cointrack. The app processes the text in memory and runs the bundled English Tesseract reader locally for images up to 12 MiB. Only the draft fields and a SHA-256 digest of a detected reference are used for recording and duplicate checks. The app does not copy screenshots or raw receipt text into its database. Check the amount, date, currency and merchant before saving.
- Notifications are optional. The notification permission allows generic payment reminders. Boot permission allows Android to retain an inexact periodic JobScheduler job across reboots. It checks for upcoming card bills and renewals, without reading messages. Timing depends on the device. Use your bank statement to confirm balances and due dates.
- Home-screen shortcuts share their display names with the launcher. Anyone who can see your home screen can read the names.

## Files you choose to share

In **Settings → Backup & export**, Android's document picker lets you choose the destination. A cloud provider can store and synchronize files you put there. For automatic uploads, connect a Google account and turn on each feature you want.

| File | Contents | Protection |
| --- | --- | --- |
| `.cointrack` or older `.grove` | Ledger, wallet, routines, preferences including categories and appearance, and limit revisions | Password-protected with a random salt and nonce. No password recovery. |
| Google Sheets and `.xlsx` | Entries for the selected month including account nicknames, transfers, notes and reflections | Unencrypted. Anyone with access to the file can read it. |

The Cointrack archive uses PBKDF2-HMAC-SHA256 with 600,000 iterations and AES-256-GCM. Authentication and ledger validation run before replacement. Review the entry count, currency and dates in the preview. Confirming **Replace ledger** replaces the current records and settings. Keep your previous backup until you verify the restored data.

Removing the app leaves exported files at their chosen locations. Delete unwanted copies there, including provider trash or retained versions. Never put private records into a public issue. [Report a security concern privately](../.github/SECURITY.md).

## Optional Google sync

- Google Play services handles consent with the individual-file scope. Cointrack stores the selected account name in app-private settings. Access tokens remain in memory. The app sends requests to Google over HTTPS and uses no developer-operated ledger server. It reads file metadata and the managed Transactions tab to replay updates.
- Automatic backups include the ledger, wallet, routines and preferences. Android Keystore protects the backup password on the phone. The encrypted archive excludes the sync credentials. Drive can see file metadata including names and dates.
- Monthly Sheets and Excel copies expose financial details to anyone with file access. They are independent of backup encryption. Changes made to managed tabs and Excel copies can be replaced. Do edits in Cointrack.
- Disconnect stops future jobs and clears the saved connection and password. Delete existing files in Drive separately. Revoke access from [Google Account connections](https://myaccount.google.com/connections). Read [Google sync](google-sync.md) for recovery instructions.

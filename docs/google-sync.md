# Google sync in Cointrack

## Connect a phone

1. On a phone with Google Play services, open **Settings → Backup & export → Google Drive & Sheets → Connect Google account**. Check the account name. Connecting alone leaves both upload options off.
2. Turn on **Encrypted backups** and confirm a unique backup password of at least ten characters. Save it somewhere separate. A lost phone or cleared device key makes this password essential.
3. To see transactions in spreadsheets, turn on **Monthly spreadsheets** and approve the readable export. Anyone with file access can read these reports, including notes, amounts and account nicknames. Backup encryption only protects the backup archive.
4. The app queues a sync automatically. Check **Synced** and the backup time, then open the Cointrack folder in Drive. A current-month Sheet shortcut appears after that month syncs. Each installation manages its own folder so a new phone starts without overwriting the old phone’s files.

## How updates work

Room is authoritative. A save is local. A persisted Android network job compares the latest ledger with the last successful upload for each file. The worker also checks every six hours for missed work. Connectivity, background restrictions, power saving, Google service availability and throttling can delay jobs. If you force-stop the app, open it again. Use **Sync now** for a fresh attempt. Reconnect if Google needs consent again.

The folder and reports have private Drive metadata identifying the installation and file purpose. An ordinary file with the same name is left alone. Monthly files are created for months with entries or budget changes. Previously published months stay in sync if the last entry is deleted. The app keeps one Google Sheet and one Excel workbook for each month. It compares rows including their stable transaction IDs and writes changed ranges at explicit positions. It refreshes the Excel file under the same Drive ID. This handles edits, refunds, duplicates after a dropped response, undo and changes of month. If you want to experiment, make a separate copy. Spreadsheet edits do not flow back to the phone.

### Recover a monthly report

If sync reports a changed Sheet layout, move the edited file outside the managed Cointrack folder to keep your changes. Then tap **Sync now**. Cointrack can recreate a missing report from local history. If there are multiple copies, leave only the intended one in the folder. Sync can follow a previously recorded file ID among copies. When the choice is ambiguous, Cointrack stops updating that file and shows an error. Your local ledger remains available.

These checks protect against missing tabs and ambiguous files. Cointrack can still overwrite edits inside a recognized report. Keep personal formulas and annotations in a separate copy outside the managed folder.

### Monthly workbook

| Tab | What it shows |
| --- | --- |
| Overview | Net spending, income, outstanding refunds and category and weekly comparisons |
| Transactions | Filterable dates, positive original amounts, signed spending and flow, method, account, destination, notes, related IDs and billing context |
| Budget | Limits carried forward, gross purchases, refunds, net, remaining and progress by category |
| Accounts | Usage by account and method, including transfers sent and received |

Refunds reduce spending on their own date. Card repayments and transfers change neither net spending nor income. These are activity summaries, not bank balances. User text is literal in both formats. The layout builds on the supplied APK, [Vertex42 Money Manager](https://www.vertex42.com/ExcelTemplates/money-management-template.html) and [Tiller’s category and cash flow views](https://tiller.com/track-spending/).

## Restore and disconnect

Drive receives up to seven password-encrypted daily snapshots, one slot per weekday. Saves on the same day update that day’s file. Dates are local to the phone. New backups end in `.cointrack`. Older `.grove` archives still work. The archive has a 24 MiB size limit. The Google account, access token and saved password are excluded.

Choose **Restore a backup** on the welcome screen or **Restore backup** under Backup & export. Enter the original password and pick the dated file under Drive → Cointrack in Android’s file picker. If Drive is unavailable there, download the file first. Review the preview before replacing the local ledger. A linked phone will sync a restored ledger, so disconnect before restoring if you want to preserve the current cloud copies. Disconnecting leaves existing files in your Drive. Remove files in Drive and revoke access under [Google Account connections](https://myaccount.google.com/connections) if desired.

## Development and checks

Rebuilt APKs signed with a different certificate require their own Google configuration. Enable Drive API and Sheets API in Google Cloud, configure the OAuth audience and register the Android package `dev.gaurav.cointrack` and the signing certificate SHA-1. The app uses [Android authorization](https://developer.android.com/identity/authorization) with the [drive.file scope](https://developers.google.com/workspace/sheets/api/scopes). No web client, private client secret or service account belongs in the APK.

Run the checks in [development](development.md). CloudTest uses a simulated Google transport, Android job scheduling in Robolectric and synthetic ledgers. JourneyTest covers opt-in, disconnection and theme layouts. No suite signs in to Google. To verify a real installation, save a small sample entry offline, reconnect, check for exactly one matching row and edit it. Move it to another month, check both reports and use the password to preview a Drive backup. Cancel the preview to preserve your ledger.

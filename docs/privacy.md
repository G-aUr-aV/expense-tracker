# Privacy and permissions

Cointrack stores your ledger on the Android device. No account is required. The app does not request the Internet permission and includes no advertising, analytics or bank connection.

## On the device

- Purchases, income, refunds, dates, merchants, notes, reflections, payment labels, categories, preferences and budget changes are stored in an app-private Room database. The database has no separate passphrase encryption.
- Android can retain a draft as saved activity state. **Hide amounts** masks displayed totals. It does not authenticate the user, encrypt the database or prevent screenshots.
- The launcher and Add expense shortcut open the app. It requests no contacts, SMS, location or broad storage access. The compiled manifest includes AndroidX's signature-level internal permission and a profile receiver guarded by Android's DUMP permission.
- Android app backup is disabled. Database files are excluded from cloud backup and device transfer in the extraction rules. Make your own backup before replacing a device, clearing storage or uninstalling. Those last two actions remove the app's private copy.

## Files you choose to share

In **Settings → Backup & export**, Android's document picker lets you choose the destination. A cloud provider can store and synchronize files you put there. Cointrack runs no scheduled uploads. The Drive screens in the design atlas are proposals.

| File | Contents | Protection |
| --- | --- | --- |
| `.grove` | Ledger, preferences including categories, and limit revisions | Password-protected with a random salt and nonce. No password recovery. |
| `.xlsx` | Entries for the selected month including notes and reflections | Unencrypted. Anyone with access to the file can read it. |

The Grove archive uses PBKDF2-HMAC-SHA256 with 600,000 iterations and AES-256-GCM. Authentication and ledger validation run before replacement. Review the entry count, currency and dates in the preview. Confirming **Replace ledger** replaces the current records and settings. Keep your previous backup until you verify the restored data.

Removing the app leaves exported files at their chosen locations. Delete unwanted copies there, including provider trash or retained versions. Never put private records into a public issue. [Report a security concern privately](../.github/SECURITY.md).

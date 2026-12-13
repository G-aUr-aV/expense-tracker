# Cointrack 0.4.1 baseline

On 13 December 2026 a fresh, network-isolated Android 11 emulator ran the supplied APK with synthetic data. The screenshots are from that run. No personal ledger or Google account was used.

| Property | Observed value |
| --- | --- |
| Application ID | `app.cointrack.android` |
| Version | 0.4.1 (5) |
| Minimum / target SDK | 26 / 35 |
| APK SHA-256 | `32cbccbe27170c535488d6375a08ca333ce033f1cd53a28c328e3c96053f59aa` |
| Signing certificate SHA-256 | `66a0de4ad55651784933ef3ef86b5fc022075a406091164daaea41e32ee6e664` |
| Typefaces in the APK | DM Sans and DM Serif Text Italic |

## What the emulator showed

1. The [first overview](original/first.png) opened with USD in this environment. [Preferences](original/prefs.png) offered a currency picker, categories, three appearance choices and optional Drive features. I selected dark mode and INR.
2. Starting at Overview, I tapped **+**, **2**, **4**, **0**, **Choose category**, **Dining out**, then **Save expense**. This took seven taps after setup. No merchant or note was required. See the [ready state](original/selected.png) and [confirmation](original/saved.png).
3. [Review](original/review.png) showed a single ₹240 transaction. It grouped records by transaction, category or merchant. [Budgets](original/budget.png) offered a category limit.
4. On the next add, [Repeat Dining out ₹240](original/repeat.png) appeared. Force-stopping and reopening the app showed [the same ₹240 total](original/reopen.png).

## What remains to verify

The manifest, packaged libraries, strings and schema indicate Compose, Room, integer minor units, linked refunds, monthly budget revisions, purchase reflections, encrypted .ctbackup files and a monthly Excel mirror. These are leads for compatibility tests. Refund validation, backup restore, spreadsheet contents and Drive sync were not exercised. Payment labels such as UPI are new design proposals.

## Upgrade and data continuity

Verify the APK with `apksigner verify --print-certs Cointrack.apk`. Compare any candidate signing certificate before planning an update. The APK provides the public certificate. It cannot supply the private signing key.

Use a separate application ID during development. Keep the existing installation intact. For recovery, generate a synthetic backup with the original app, test import into an isolated copy and compare entries, currency, dates, budget revisions and linked refunds. Include an incorrect password and a truncated backup. Both should leave existing data untouched. Never commit backups, keys, credentials or the original binary.

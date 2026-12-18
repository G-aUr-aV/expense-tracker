# Changelog

## 1.0.0 · Postcards · version code 6

- Choose Coast, Christmas, Koi or Orbit on the welcome screen or in Appearance. Each scene has separate day and night art, themed charts and a short response to saving. Choose System, Light, Dark or Pure black and control motion separately.
- Browse a week on Today, enter purchases on a past date and return to today. Use the full keypad on a phone or work side by side in landscape.
- Jump between months from Year in view. Switch the trend chart to a calendar and open a day. The monthly Recap separates spending from refunds and links categories and merchants back to the ledger.
- Open account spending from Wallet. Check budget progress per category, use last month’s spending for a limit and undo a budget change.
- Shared receipts can list the total or a date heading before the payee. Cointrack skips those headings and merchant ID fields when suggesting a name and checking for duplicate expenses.
- Room schema 4 adds a nullable scene key. Upgrades preserve the previous display mode, wallet and ledger. Old backups and unrecognized scene keys open with Coast.
- Added native cross-theme rendering, contrast and motion checks and an offline visual comparison.

## 0.5.0 · Entry and Review · version code 5

- Tap the amount to calculate a share or total. The result rounds once to the currency’s smallest unit.
- Preview the category budget before saving an expense, refund or correction.
- Filter Review by month or all months, account, amount and type. Sort matches by date or size and open the underlying transaction.
- Protect modified Sheets and ambiguous Drive copies. Refresh a weekly backup slot on its new date even when the ledger is unchanged.
- Keep Review current at a month boundary while preserving historical browsing. Roll back changes that exceed backup record limits.

## 0.4.0 · Wallet and expense entry · version code 4

- Gave Wallet its own destination. Open Add account from Today or Wallet, or add a payment source while entering an expense.
- Grouped payment choices into UPI, Credit and Debit. Each saved bank appears once. Credit cards that also support UPI retain both routes. The database upgrade preserves historical methods and account IDs.
- Added five banks, nine credit card choices, optional last four digits and 17 merchant shortcuts. Only the nickname goes into monthly reports from the account profile.
- Updated the Daylight and Night themes, payment selection, merchant search, purchase details and spending reports.

## 0.3.0 · Google sync · version code 3

- Added optional Google Drive backups encrypted on the phone and a separate switch for monthly Google Sheets and Excel reports. Local entry works without an account or connection. Android schedules retries after connectivity returns.
- Restored Overview, Transactions and Budget from the original workbook idea and added Accounts. Refunds, transfers, card payments, incoming funds and awaiting refunds have explicit columns.
- New backups use the .cointrack extension. Older .grove archives still open with the same password. Sync settings and credentials remain local.

## 0.2.0 · Quick pick · version code 2

- Added named bank accounts, credit cards and dual-method RuPay cards. The keypad offers a second payment choice and learns from explicit merchant history. Manual choices win.
- Added reusable routines, merchant rules, launcher shortcuts, subscriptions, optional payment reminders and refund follow-up.
- Added cumulative charts, comparisons with the same days of the previous month, account and method reports, day details and a pinned report. Transfers and card bill payments stay outside net spending.
- Added local review of shared text and screenshots with duplicate checks. No SMS or Internet permission.
- Room upgrades the original Grove ledger in place. Unassigned entries retain their previous payment labels. Backups preserve wallet data and Excel includes account names.

## 0.1.0 · Grove

- Introduced Cointrack 0.1.0 (version code 1), the first Grove development build for Android 8.0 and newer.
- Added Daylight and Night, a quick keypad, repeat purchases, linked refunds, optional reflections, review and category budgets.
- Added password-protected Grove backups and monthly Excel export. This app installs separately from the earlier Cointrack app. It cannot open `.ctbackup` files.
- Added Android build and device checks, a release APK policy test, CodeQL, dependency review and contribution guidance.

No production APK or Play release has been published. See [release checks](development.md#release-checklist).

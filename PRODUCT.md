# Cointrack product brief

Cointrack is for people who log their own purchases. The first job is to record an accurate amount with one hand. The second is to understand where the money went without losing the ability to correct it.

## Everyday entry

After currency setup, Today shows the net amount spent and the day's entries. Quick pick shows one editable category and one payment source. The payment sheet separates UPI banks, credit cards and debit cards. You can pin accounts and create merchant rules. New INR ledgers start with Dining out and UPI. A merchant, note, budget or account is optional.

| Starting point | Record ₹240 with correct suggestions | Taps inside the app |
| --- | --- | ---: |
| Today | + → 2 → 4 → 0 → Save | 5 |
| Open on keypad | 2 → 4 → 0 → Save | 4 |
| Exact repeat on Today | Repeat → Save | 2 |

These counts describe paths after setup. They exclude opening Android, changing suggestions and adding details. Repeat always opens a draft. Save offers Undo. Hold Backspace to clear an amount.

The calculator and budget preview add no steps to the ordinary purchase path. The calculator applies only its result. The preview uses the budget that applies on the entry date. Review defaults to a month and can expand a search to all months with filters for account, amount and type.

## Boundaries

- Each local ledger has one currency. Amounts use integer minor units. Expenses increase spending, refunds reduce spending on their own date and income is separate.
- Refunds belong to a purchase. Their sum cannot exceed its price. A future limit change preserves earlier months.
- Review groups entries by category, merchant, account and payment method. Users can open a group, correct a purchase and return. Settings offers encrypted backup, a restore preview and an unencrypted monthly Excel export.
- Google access is optional. A connected device can upload encrypted backups and independently mirror monthly Google Sheets and Excel files. The phone remains authoritative. See [Google sync](docs/google-sync.md).
- Keep existing installations and older backups. Cointrack does not connect to banks or import the original app’s .ctbackup format.

See the [design](DESIGN.md), [privacy model](docs/privacy.md) and [product history](docs/Changelog.md).

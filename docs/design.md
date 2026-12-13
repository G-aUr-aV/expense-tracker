# Recording a purchase with one hand

The design question is whether the person opening Cointrack wants to enter a fresh amount, check today’s spending or repeat a familiar purchase. The [comparison board](https://www.figma.com/design/xh4NjfCkaPDxqZunPN3gI1?node-id=2-2) gives each case a different starting point. Each column shows the same 390 × 844 viewport at entry, launch and confirmation.

## Evidence and hypotheses

The [original app](baseline.md) already has a good keypad and repeat action. Picking a category for a new expense requires opening a sheet and finding the row. The design hypothesis is that a visible, editable recent choice helps more than a hidden default. Correcting a bad suggestion must be easy.

| Direction | Path from launch after setup | What it costs |
| --- | --- | --- |
| Grove | Tap +, type 240, save. Five taps with correct defaults. Repeat lunch also offers a two-tap shortcut. | A fresh entry starts with an extra action. |
| Counter | Type 240 and save. Four taps with correct defaults. Tap a different visible category to correct it. | The full ledger is a tap away. |
| Slip | Tap the pinned lunch and save. Two taps for an exact repeat. | A new purchase or a changed price requires more work. |

**The owner selected [Grove](grove.md).** An optional keypad launch keeps the faster route for changing amounts. Keep a quick path into the ledger and let the owner pin common purchases. These counts assume INR, Dining out and UPI are already correct. They exclude launching Android, initial setup and optional notes. No usability participants were observed.

## Patterns worth carrying forward

- [Daily Reminders](https://github.com/G-aUr-aV/daily-reminders/blob/36ca32bcf16ff62c7f96050973d67c775b674713/DESIGN.md) gives quick add and the full editor one draft, keeps Undo above navigation and reserves room for gestures. Preserve the active date and filter on return. Use distinct day and night palettes.
- [Cashew](https://cashewapp.web.app/faq.html) lets users reorder or skip initial prompts. Make amount immediately available and keep merchant, date changes and notes optional.
- [Wallet](https://support.budgetbakers.com/hc/en-us/articles/7077050225042-Using-Templates) supports reusable amounts, categories and payment types. A pinned purchase should preview these values before recording.
- [Dime](https://apps.apple.com/gb/app/dime-budget-expense-tracker/id1635280255) offers a Quick Add widget. Test an Android shortcut that opens a draft without exposing spending on a locked device.

## Full app after selection

| Area | Key journeys and recovery |
| --- | --- |
| First launch | Confirm a suggested currency before it becomes fixed. Offer restore. Allow a first expense without sign-in, a budget or existing history. |
| Capture | Enter an amount, choose or correct a category, add optional payment method, merchant and note. Switch to income. Repeat or pin a purchase. Keep a draft through interruption or failed save. |
| Ledger | Review today and month to date, edit or undo a transaction, and record a linked refund. Keep the original category and block refunds above the outstanding amount. |
| Review | Switch between records, categories and merchants. Search, inspect a purchase, record an optional reflection and return to the same result list. Provide empty and partial-month states. |
| Budgets | Create limits, compare progress and edit future months without rewriting earlier months. Explain overages in text. |
| Preferences | Manage appearance, categories, currency, encrypted backup and recovery. Offer single-month Excel export. Explain what would be uploaded before connecting Drive. Show pending, failed, retry and disconnect states. |

## Checks for the selected direction

- **New purchase.** With ₹380 recorded today, pay ₹240 for lunch via UPI. Confirm one row and ₹620 after relaunch. Rapid double-taps must never duplicate a save. Store amounts as integer minor units.
- **Wrong default.** Repeat with a different category, payment method and price. Observe whether the incorrect guess is noticed before saving. Count corrections separately from keypad taps.
- **Undo and failure.** Undo restores ₹380 and the prior category totals. A failed save keeps the draft and offers retry. Cancelling an edit must leave the saved entry unchanged.
- **Motion.** On save, transition the amount into the new row and update the total in about 200 ms. Keep input available throughout. With reduced motion, update immediately and announce the same result once.
- **Accessibility.** Inspect both themes at 390 × 844 and 320 × 560 dp with large text. Test TalkBack order, focus restoration, keyboard and navigation insets, and [48 dp targets](https://developer.android.com/codelabs/jetpack-compose-accessibility).

A useful first test is to ask someone who logs expenses manually to record a variable-price lunch and a regular metro ride. Observe both without coaching, then ask what they expected to happen. Record missed defaults, hesitation, accidental saves, recovery and whether the person can find the saved item.

## Preview evidence

The browser comparison showed nine states at 390 × 844. All three save and undo cycles changed the sample total from ₹380 to ₹620 and back. A correction from 29 to 240 using Backspace and a change from UPI to Cash kept the amount intact in Counter. Figma confirmed the board import. Its final rendering and native prototype links could not be checked. See [the Android verification notes](grove.md#android-verification) for the implemented flow.

The browser comparison uses the DM Sans and DM Serif Text Italic files from the supplied APK, Lucide 1.8.0 icons and a generated landscape. Font and icon licenses live alongside the preview.

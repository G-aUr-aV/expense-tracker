# Cointrack design

Use [Today](docs/screenshots/today-day.png), [expense entry](docs/screenshots/selected-card.png), [payment selection](docs/screenshots/upi.png) and [Wallet](docs/screenshots/wallet-day.png) as the current Android reference. These screens use fictional records. The [previous design atlas](docs/grove/index.html) and [reference measurements](docs/grove.md) document earlier iterations.

## Interaction decisions

[Monefy](https://www.monefy.com/help-center) puts amount entry first. [YNAB](https://support.ynab.com/en_us/how-to-edit-and-delete-transactions-BJG4oS1s) makes recorded transactions editable. In Cointrack the amount leads, the visible draft can be corrected before saving, and the saved row leads back to editing or a linked refund.

For the same Amazon Now purchase, we compared a grouped list, separated lists and a grid. The design review used an example with two UPI banks and nine credit cards. The grouped list pushed debit cards down the page. A grid left less space for long product names. Switching sections adds a tap when the suggested payment is in a different section. In return, bank names, card art and last four digits have predictable positions. This was a design review, not a timed user study.

- Keep a single suggested source on the keypad. Opening the picker preserves the merchant and amount. Keep Cash accessible when the credit list scrolls. A manual choice takes priority over a merchant rule or learned history.
- Give Wallet a permanent tab. Keep Add account at the top and retain a direct action beside the current payment during entry. Show the billing fields only when selected.
- Use DM Sans with weight and size changes. In Night, a cool moon and layered violet ridges frame the daily total. In Daylight, use warm sun, teal hills and a pale foreground. Keep decorative detail away from the amount. Use [issuer and merchant artwork](docs/brands.md) as recognition cues alongside text.
- Keep the keypad and Save reachable. Allow supporting details to scroll on very short displays. Use 48 dp touch targets, respect system insets and test both themes at 390 × 844 dp and compact entry at 320 × 560 dp with 150% text.
- Keep the save confirmation and Undo above navigation. Pair motion and haptic feedback with text. Respect the reduced motion setting. Test keyboard focus, TalkBack and back navigation on a device.

## Reproduce the review

Run `./gradlew testDebugUnitTest --tests '*JourneyTest'` and inspect `app/build/reports/grove`. The API 35 native graphics tests exercise a new wallet, a historical bank payment, two Sapphiro variants, a credit-to-debit correction, and separate Amazon histories. Use synthetic records for all screenshots.

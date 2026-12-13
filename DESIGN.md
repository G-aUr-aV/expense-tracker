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

## Decisions for 0.5

- [YNAB’s calculator](https://support.ynab.com/en_us/using-the-calculator-an-overview-Sy52riYRc) and the open-source [My Expenses](https://github.com/mtotschnig/MyExpenses) informed the amount editor. The standard keypad keeps its three columns. A separate calculator lets the user check an expression and its result before applying it to the draft. Dividing a bill records one share. Tracking multiple shares against one receipt would also require rules for linked refunds, budgets and exports.
- [Monarch’s mobile widgets](https://help.monarch.com/hc/en-us/articles/8611706513684-Using-Mobile-Widgets) show budget progress at a glance. In Cointrack, a single line in the draft answers “How much would I have left?” It uses the category and month that will actually be saved. A missing budget leaves the space quiet.
- [Cashew’s search and range filters](https://github.com/jameskokoska/Cashew/releases) and [Revolut’s analytics](https://help.revolut.com/help/accounts/budget-and-analytics/how-can-i-see-my-spending-and-income-analytics/) informed the distinction between an open-ended lookup and a monthly comparison. Searching across months adds a year to every date. The monthly graph stays available when the results cover a single month. A filter summary shows what is active, with a separate clear button.
- The calculator, filter sheet and search results are tested with fictional data. Screenshots document the implementation. They do not measure how quickly people learn it.

## Reproduce the review

Run `./gradlew testDebugUnitTest --tests '*JourneyTest'` and inspect `app/build/reports/grove`. The API 35 native graphics tests exercise a new wallet, a historical bank payment, two Sapphiro variants, a credit-to-debit correction, and separate Amazon histories. Use synthetic records for all screenshots.

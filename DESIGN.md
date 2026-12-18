# Cointrack design

Postcards is the Android interface for 1.0. [Today](docs/screenshots/coast.png) answers “What have I spent?” [Entry](docs/screenshots/entry.png) gives the amount and Save priority. [Review](docs/screenshots/calendar.png) lets people get back to the records behind an aggregate. The [theme guide](docs/themes.md) covers artwork and verification.

## Why Postcards

We compared three layouts with the same ₹380 starting balance and the same ₹240 purchase. Counter kept the keypad open but left less space for a list. Lines put the monthly chart first and used a short entry sheet. Postcards uses a full keypad and returns to the chosen day with a new total, the saved row and Undo. It takes one extra tap to reach the keypad compared with Counter. Open on keypad and the launcher shortcut remove that tap for frequent entry.

[Daily Reminders](https://github.com/G-aUr-aV/daily-reminders/blob/main/docs/themes.md) informed the separation of color, display mode and scenery. In Cointrack the illustration belongs to the total. A tram light, falling snow, a ripple or a meteor marks a save. Acknowledgment also appears as text with Undo. The artwork is idle at rest, and Reduce motion suppresses the effect. Tables, controls and charts use the same palette on quiet backgrounds.

## How the screens fit together

- **Today** keeps the month total next to the day. Dots mark recorded days, including a day whose purchases were fully refunded. The week strip can scroll at large type. The plus button and Repeat follow the selected day. The other main tabs use today's date for new drafts.
- **Keypad** keeps the amount independent of merchant, category and payment. Save stays below the numbers. On short phones the choices scroll above it. Wide layouts put the draft beside the keys.
- **Review** keeps a separate position for a day and its parent report. An account, category or merchant opened from another screen gets its own report. Back restores the source. The calendar and trend respect search filters. Year in view labels its whole-ledger scope.
- **Recap** shows purchases before refunds, refund value and net spending. Category percentages use gross purchases, so a refund for a prior month cannot distort category shares. Calendar and ledger report net spending. The user can swipe or use buttons.
- **Budgets** totals only the categories with a limit. A category can be over its limit even while the overall dial has room. Positive and negative values have text labels as well as colors.
- **Privacy** takes precedence over animation. Hiding amounts removes earlier values, chart heights, percentages and amount-bearing action messages. Editors remain editable and backup and export still include the actual ledger.

Screenshots in this repository use fictional records. The directions were compared by design inspection and scripted interaction. We have no timed user study.

## Payment decisions

[Monefy](https://www.monefy.com/help-center) puts amount entry first. [YNAB](https://support.ynab.com/en_us/how-to-edit-and-delete-transactions-BJG4oS1s) makes recorded transactions editable. In Cointrack the amount leads, the visible draft can be corrected before saving, and the saved row leads back to editing or a linked refund.

For the same Amazon Now purchase, we compared a grouped list, separated lists and a grid. The design review used an example with two UPI banks and nine credit cards. The grouped list pushed debit cards down the page. A grid left less space for long product names. Switching sections adds a tap when the suggested payment is in a different section. In return, bank names, card art and last four digits have predictable positions. This was a design review, not a timed user study.

- Keep a single suggested source on the keypad. Opening the picker preserves the merchant and amount. Keep Cash accessible when the credit list scrolls. A manual choice takes priority over a merchant rule or learned history.
- Give Wallet a permanent tab. Keep Add account at the top and retain a direct action beside the current payment during entry. Show the billing fields only when selected.
- Use DM Sans with tabular figures. Clear space behind the text and let the picture carry the color on the opposite side. Use [issuer and merchant artwork](docs/brands.md) as recognition cues alongside text.
- Keep the keypad and Save reachable. Allow supporting details to scroll on very short displays. Use 48 dp touch targets, respect system insets and test every theme at 390 × 844 dp, compact entry at 320 × 560 dp with 150% and 200% text and a landscape tablet at 1024 × 768 dp.
- Keep the save confirmation and Undo above navigation. Pair motion and haptic feedback with text. Respect the reduced motion setting. Test keyboard focus, TalkBack and back navigation on a device.

## Decisions for 0.5

- [YNAB’s calculator](https://support.ynab.com/en_us/using-the-calculator-an-overview-Sy52riYRc) and the open-source [My Expenses](https://github.com/mtotschnig/MyExpenses) informed the amount editor. The standard keypad keeps its three columns. A separate calculator lets the user check an expression and its result before applying it to the draft. Dividing a bill records one share. Tracking multiple shares against one receipt would also require rules for linked refunds, budgets and exports.
- [Monarch’s mobile widgets](https://help.monarch.com/hc/en-us/articles/8611706513684-Using-Mobile-Widgets) show budget progress at a glance. In Cointrack, a single line in the draft answers “How much would I have left?” It uses the category and month that will actually be saved. A missing budget leaves the space quiet.
- [Cashew’s search and range filters](https://github.com/jameskokoska/Cashew/releases) and [Revolut’s analytics](https://help.revolut.com/help/accounts/budget-and-analytics/how-can-i-see-my-spending-and-income-analytics/) informed the distinction between an open-ended lookup and a monthly comparison. Searching across months adds a year to every date. The monthly graph stays available when the results cover a single month. A filter summary shows what is active, with a separate clear button.
- The calculator, filter sheet and search results are tested with fictional data. Screenshots document the implementation. They do not measure how quickly people learn it.

## Reproduce the review

Run `./gradlew testDebugUnitTest`, then `python3 tools/preview.py`. Open the local HTML file printed by the script. See [theme checks](docs/themes.md#verification) for focused runs. The [earlier design atlas](docs/grove/index.html) and [reference measurements](docs/grove.md) remain available for the previous interface.

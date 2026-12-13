# Grove · 13 December 2026

The owner chose Grove from the [three-way comparison](https://www.figma.com/design/xh4NjfCkaPDxqZunPN3gI1?node-id=2-2). The independent reference is the 390 × 844 dark Grove column in the [original web board at 45094b0](https://github.com/G-aUr-aV/expense-tracker/tree/45094b0/docs/preview), with DM Serif Text Italic, DM Sans and the night forest asset.

[Full Figma board, node 5:2](https://www.figma.com/design/xh4NjfCkaPDxqZunPN3gI1?node-id=5-2) · [Offline design atlas](grove/index.html)

The new board uses 40 screens in ten rows. Read each row left to right. 01–04 show start, draft, amount and save. 05–08 cover onboarding and repeats. 09–12 adjust one draft. 13–16 handle income, reflection and linked refunds. 17–24 cover review and corrections. 25–28 show limits across months. 29–36 cover preferences and local recovery. 37–40 explore optional Drive states. The designs use fictional data. A cloud connection would require separate account integration and consent.

The web source was inspected at 1×. All 40 containers fit after tightening the chart and budget spacing. Figma confirmed conversion of the HTML board. Its Starter limit blocked canvas export, layer inspection and prototype links. The web atlas is a static design reference. Use the original comparison to simulate add, save and undo.

## Reference bounds before implementation

Measured from the independent selection at 390 × 844, excluding system bars. The native window reserves safe insets. Compress the art before compromising the keyboard on small screens. Keep Save reachable when text grows.

| Component | x | y | width | height |
| --- | ---: | ---: | ---: | ---: |
| Landscape | 0 | 0 | 390 | 263 |
| Amount sheet | 0 | 231 | 390 | 613 |
| Keypad | 20 | 510 | 350 | 234 |
| Save | 20 | 762 | 350 | 58 |
| First purchase | 22 | 323 | 346 | 72 |
| Repeat before save | 22 | 487 | 346 | 53 |
| Confirmation with Undo | 22 | 679 | 346 | 60 |
| Navigation | 0 | 753 | 390 | 91 |

## Acceptance cases

- With ₹320 groceries, ₹60 metro and Dining out / UPI as the visible suggestion, tap +, 2, 4, 0 and Save. Expect one ₹240 expense, ₹620 today and the same result after relaunch.
- Adjust a category and return from a picker. Keep the amount. Cancel an edit, then confirm that the stored entry is unchanged.
- Undo a save. Expect ₹380 again. A repeated purchase requires review before it is added.
- Refuse a refund larger than the remaining expense. Block deletion that would orphan refunds. Treat a reimbursement as reduced spending and income as a separate flow.
- Keep a past budget when starting a new limit next month. No ledger, account or network is required on first launch.

## Android verification

The [Android checks for 626046a](https://github.com/G-aUr-aV/expense-tracker/actions/runs/49096932830) passed on 13 December 2026. Six unit tests and four Compose tests ran without skips. A clean Android 15 emulator recorded a purchase, reopened it after a force-stop, repeated it and undid the repeat. Local lint reported zero errors and two SDK version warnings. This build uses SDK 36.

Open [the comparison](grove/compare.html) locally and select **Today**, **Entry** or **Saved**. The left side uses the original Grove design source. The right side uses the Android view rendered at 390 × 844 using Robolectric native graphics. Both show fictional numbers. These are view captures without Android system bars.

The daily total changes from ₹380 to ₹620 and the month from ₹8,620 to ₹8,860. The Android keypad keeps the four rows, Save button and editable suggestions in the same positions. The title has a chevron for switching to income. The app hides Settings during entry, preserves the capitalization of the saved merchant and uses a larger tap area for Undo. Android and browser font rendering differ slightly.

The [small phone check](grove/verified/compact.png) uses a 320 × 560 dp window at 150% text size. The landscape gives way to the draft, with an independently scrollable area above the keys. [Daylight entry](grove/verified/day-entry.png) and [the first save](grove/verified/day-saved.png) show an Android 15 emulator with system bars and a fresh ledger.

### Reproduce

1. On an x86-64 Linux host with the [build dependencies](../README.md#build-and-check), run `./gradlew testDebugUnitTest lintDebug assembleDebug`. Inspect `app/build/reports/grove` and `app/build/reports/tests/testDebugUnitTest/index.html`.
2. For a clean install on a spare emulator, follow the README and choose INR. Enter ₹240, save, then force-stop and reopen the app. Expect one ₹240 purchase. Tap **Repeat Dining out → Save ₹240 → Undo**. Expect the total to return to ₹240.
3. Set a ₹200 Dining out limit for the current month. In **Review → Categories → Dining out**, open the purchase and record a ₹60 refund. In Budgets, compare [₹40 over](grove/verified/over.png) with [₹20 left](grove/verified/adjusted.png).

The app stores entries locally. Before moving any real records, try creating and restoring a disposable backup in a separate test installation. A restore replaces the current ledger. The tests cover archive validation and file contents. Physical phone behavior, accessibility with TalkBack, cloud document providers and original Cointrack backup compatibility remain unverified.

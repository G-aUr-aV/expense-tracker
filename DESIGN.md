# Grove design

Start with the [side-by-side comparison](docs/grove/compare.html) from a local checkout. The [design atlas](docs/grove/index.html) maps 40 states. The last four explore Drive integration. The [research notes](docs/design.md) explain why the product pairs a daily overview with optional keypad launch.

## Interface rules

- Keep the amount, category, payment method, date and Save in the same draft. Choose a merchant or add a note from the Merchant chip. Quick pick keeps the current source and an alternative beside each other. A manual choice overrides the learned suggestion.
- Use the landscape to frame the daily total. Night uses moonlight, pine and lime. Daylight uses amber skies, warm paper and deep green. Use DM Serif Text Italic for headings and DM Sans for numerals and controls.
- At 390 × 844 dp reserve the lower part of the screen for the keypad and Save. At small heights, shrink or hide the illustration first. Let the details scroll. Keep tappable controls at least 48 dp and respect system insets.
- Use the entry sheet transition to preserve context, and animate the new row and daily total together. Respect reduced motion and haptic choices. Show Undo above navigation. Make a saved entry and a budget overrun understandable without color.
- Check Daylight and Night, compact text layouts and 150% font scaling. Test accessibility labels, focus, back navigation and manual entry with TalkBack on a device before a release.

The [reference measurements and verification notes](docs/grove.md) distinguish the design from the Android renders. Use synthetic records for screenshots. Update the relevant references when changing the flow.

# Cointrack for Android

A local expense tracker for recording purchases while the amount is still fresh in your mind.

[Compare the three directions in Figma](https://www.figma.com/design/xh4NjfCkaPDxqZunPN3gI1?node-id=2-2) · [Read the design brief](docs/design.md) · [Review the original APK](docs/baseline.md)

This repository starts with the design work and evidence recovered from Cointrack 0.4.1. The original Android source and signing key were unavailable. There is no new installable build yet.

## Try the designs

Open [the offline comparison](docs/preview/index.html) in a browser from a local checkout. Choose **Start** to replay a purchase or **Entry** to compare the same ₹240 draft. Press **Save ₹240**, then **Undo**. Use **All** to see the nine states together.

The preview simulates one transaction with sample data. Payment and category changes work within the draft. Navigation, income, dates and notes are visual references. Reload to reset the demonstration. The preview makes no network requests and stores no purchases.

## First journey

Record a ₹240 lunch, see spending rise from ₹380 to ₹620, and be able to undo the change without hunting for the transaction. A repeat purchase should be even faster. Both paths must work offline.

The proposed native stack is Kotlin, Jetpack Compose and Room. It fits the original Android app and [Daily Reminders](https://github.com/G-aUr-aV/daily-reminders), including the need for home-screen entry points, accessible controls, state restoration and reliable local storage.

Keep the installed original and an encrypted export until a restore has been tested on a separate installation. The source APK, financial records and signing credentials are excluded from this repository.

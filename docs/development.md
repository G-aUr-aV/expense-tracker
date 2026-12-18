# Development and sideloading

Use JDK 21, Python 3.10 or newer, the Android SDK command-line tools and Build Tools 36.0.0. Set `ANDROID_HOME` to the SDK directory and put its `cmdline-tools/latest/bin` and `platform-tools` on PATH. Use the checked-in Gradle 9.9.3 wrapper. The first build downloads dependencies.

## Local verification

From the repository root on Linux, run the following commands. The Android build also works with Android Studio. Use `gradlew.bat` for Gradle on Windows.

```sh
sdkmanager "platform-tools" "platforms;android-36" "build-tools;36.0.0"
sha256sum --check gradle/wrapper/gradle-wrapper.jar.sha256
python3 -m unittest discover -s tools -p 'test_*.py'
./gradlew testDebugUnitTest lintDebug assembleDebug assembleRelease bundleRelease
python3 tools/verify_apk.py --test-sign app/build/outputs/apk/release/app-release-unsigned.apk
```

The last command signs a temporary copy with a disposable key and removes both when finished. It checks APK integrity, signature, alignment, package ID, version, permission and component allowlists, backup flags and unwanted files. To inspect an already signed release, run `python3 tools/verify_apk.py path/to/signed.apk` without the flag. The policy rejects debuggable APKs.

For a standalone tour, run `python3 tools/preview.py` after the unit tests. It combines fictional native renders, captions, the local font and its license in one offline HTML file. See [Adding a theme](themes.md) for the focused checks.

Robolectric exercises the native Compose UI and Room upgrade on x86-64 and ARM64 Linux. See `app/build/reports/tests/testDebugUnitTest` and `app/build/reports/grove`. The CI emulators use synthetic data only. The device script is restricted to a disposable GitHub Actions emulator.

## Code map

Start under [the application package](../app/src/main/java/dev/gaurav/cointrack).

| Change | Start here | Regression checks |
| --- | --- | --- |
| Theme or scene | `ThemeCatalog.kt`, `CointrackTheme.kt`, `Scene.kt`, `SystemBars.kt` | ThemeCatalogTest, ArtworkTest, ThemeFlowTest, MotionTest |
| Home, appearance or navigation | `Today.kt`, `AppearanceScreen.kt`, `Navigation.kt`, `MainActivity.kt` | PostcardTest, JourneyTest |
| Draft, category or payment | `EntryDraft.kt`, `QuickPick.kt`, `Capture.kt`, `Keypad.kt` | DraftTest, WalletTest, JourneyTest |
| Entries and persistence | `Ledger.kt`, `LedgerStore.kt`, `JournalModel.kt` | LedgerTest, MigrationTest, FilesTest |
| Reports or limits | `ReviewState.kt`, `Report.kt`, `MonthlyRecap.kt`, `Budgets.kt`, `LimitEditor.kt` | ReportTest, InsightsTest |
| Backup, export or sync | `Files.kt`, `Transfer.kt`, `MonthlyBook.kt`, `CloudSync.kt` | FilesTest, CloudTest |

The foreground model owns screen transitions and starts writes. LedgerStore commits a record change and checks growth in one transaction before publishing a new snapshot. Preference-only changes write one row. The appearance gallery keeps the most recent complete choice while a write is in flight. The UI renders the pending selection immediately. If the write fails it returns to the last committed choice and shows an error.

Keep the nullable scene key in the version 4 Room schema. Auto-migration from version 3 leaves it empty. Existing display-mode values remain valid. An older binary cannot safely open a newer schema. Use a new disposable device for rollback checks, and retain the APK, signing identity and backup from before an upgrade.

## Install a development build

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n dev.gaurav.cointrack/.MainActivity
```

Use a spare device or an emulator. Back up any existing ledger first. The debug build uses a local development certificate. Updates require a compatible signing identity. If installation reports an incompatible signer, keep the installed app and recover the matching key or use a different device. Uninstalling removes the local ledger. The earlier package `app.cointrack.android` and its backups are separate.

## Continuous integration

- Android checks run on all pull requests and pushes to `main`. The required `verify` job checks that the build and each emulator job succeeded. API 35 and 37 check fresh installs. Every device saves Christmas Dark while Android is light, restarts, and checks the purchases and saved appearance. API 36 installs the [first Grove build](https://github.com/G-aUr-aV/expense-tracker/commit/626046a7c16b6cddff03e3d976ee84592d6f51ef), saves an expense, updates in place using the same debug key and verifies the purchase. This exercises the Grove package only.
- CodeQL analyzes Kotlin, Python, Actions and the JavaScript previews. Dependency review checks pull requests. Dependabot checks Gradle and Actions weekly. A separate trusted push workflow submits resolved Gradle dependencies. Restrict write access to jobs that need it.
- Use full commit SHAs for Actions. Review dependency versions in their actual runtime, test or build configuration. Do not supply signing passwords, real records or cloud accounts to these checks.

## Release checklist

1. Update the version name and code, APK policy, test fixture and [changelog](Changelog.md). Include new Room schemas and migration tests for data changes.
2. Run the checks above. Test cold start, editing, duplicate prevention, Undo, budget changes and linked refunds. Verify a correct backup restore and wrong-password rejection on an isolated ledger. Inspect an Excel export and accessibility on a phone.
3. Build the unsigned release APK and App Bundle. The bundle is `app/build/outputs/bundle/release/app-release.aab`. Use a persistent private signing identity held outside the checkout for an actual distribution. See [Android signing](https://developer.android.com/studio/publish/app-signing).
4. Verify the final signed APK, compare its certificate fingerprint to the installed release and test upgrades. Publish reviewed release notes and checksums with any distribution. Never publish debug builds or disposable test keys.

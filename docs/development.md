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

On x86-64 Linux, Robolectric also exercises the native Compose UI. Linux ARM64 skips that class because the native graphics library is unavailable. See `app/build/reports/tests/testDebugUnitTest` and `app/build/reports/grove`. The CI emulators use synthetic data only. The device script is restricted to a disposable GitHub Actions emulator.

## Install a development build

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n dev.gaurav.cointrack/.MainActivity
```

Use a spare device or an emulator. Back up any existing ledger first. The debug build uses a local development certificate. Updates require a compatible signing identity. If installation reports an incompatible signer, keep the installed app and recover the matching key or use a different device. Uninstalling removes the local ledger. The earlier package `app.cointrack.android` and its backups are separate.

## Continuous integration

- Android checks run on all pull requests and pushes to `main`. The required `verify` job checks that the build and each emulator job succeeded. API 35 and 37 check fresh installs. API 36 installs the [first Grove build](https://github.com/G-aUr-aV/expense-tracker/commit/626046a7c16b6cddff03e3d976ee84592d6f51ef), saves an expense, updates in place using the same debug key and verifies the purchase. This exercises the Grove package only.
- CodeQL analyzes Kotlin, Python, Actions and the JavaScript previews. Dependency review checks pull requests. Dependabot checks Gradle and Actions weekly. A separate trusted push workflow submits resolved Gradle dependencies. Restrict write access to jobs that need it.
- Use full commit SHAs for Actions. Review dependency versions in their actual runtime, test or build configuration. Do not supply signing passwords, real records or cloud accounts to these checks.

## Release checklist

1. Update the version name and code, APK policy, test fixture and [changelog](Changelog.md). Include new Room schemas and migration tests for data changes.
2. Run the checks above. Test cold start, editing, duplicate prevention, Undo, budget changes and linked refunds. Verify a correct backup restore and wrong-password rejection on an isolated ledger. Inspect an Excel export and accessibility on a phone.
3. Build the unsigned release APK and App Bundle. The bundle is `app/build/outputs/bundle/release/app-release.aab`. Use a persistent private signing identity held outside the checkout for an actual distribution. See [Android signing](https://developer.android.com/studio/publish/app-signing).
4. Verify the final signed APK, compare its certificate fingerprint to the installed release and test upgrades. Publish reviewed release notes and checksums with any distribution. Never publish debug builds or disposable test keys.

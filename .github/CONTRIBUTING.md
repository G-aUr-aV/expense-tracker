# Contributing to Cointrack

Discuss large changes in an [issue](https://github.com/G-aUr-aV/expense-tracker/issues) first. Use [private vulnerability reporting](SECURITY.md) for security concerns.

1. Follow [Development](../docs/development.md). Create a branch from the latest `main` in your fork or the shared repository.
2. Keep routine entry fast. Explain the effect of changed defaults, additional taps and recovery behavior. For interface changes, check Daylight and Night and try a compact screen with large text.
3. Add a regression test. Use invented amounts and merchants. Include the Room schema and an upgrade test if persistence changes. Preserve backup compatibility or document and test a migration.
4. Update the [changelog](../docs/Changelog.md) for user-visible changes. Keep [privacy documentation](../docs/privacy.md) in sync with data handling.
5. Open a pull request against `main`. Include the checks you ran, the environment and any gaps. Resolve all review threads and bring the branch up to date before merging. The required GitHub Actions check is `verify`. Outside contributors' workflows require maintainer approval.

```sh
python3 -m unittest discover -s tools -p 'test_*.py'
./gradlew testDebugUnitTest lintDebug assembleDebug assembleRelease bundleRelease
```

Keep private data, build outputs, signing credentials and real backup files out of Git and CI artifacts. Third-party assets need compatible licenses and attribution.

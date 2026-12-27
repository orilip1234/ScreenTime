# ScreenTime

A personal Android app for observing foreground app activity and website usage, then classifying that time as productive, neutral, or unproductive.

## Version 0.2.0

- Today, seven-day and thirty-day app activity views based on Android usage events.
- Optional Chrome domain tracking with approximate, observed-only durations and local SQLite storage.
- Ranked app activity with actual Android application names and icons, searchable app and website lists, and editable productive, neutral, unproductive and unclassified categories.
- Chrome is an expandable app-level entry; its website detail shows observed website time and unattributed Chrome time rather than adding both to the device total.
- When Android can no longer resolve a package, keep its last known label; otherwise display the original package identifier.
- Optional Firebase email/password sign-in and manual sync of today's observed totals.
- No real activity records or Firebase configuration in this repository. Package visibility is used to resolve display names and icons for observed apps only; no installed-app inventory is uploaded.

### Limitations

Website data starts after tracking is enabled, depends on Chrome exposing its committed address bar, and leaves unavailable periods unmeasured. Other browsers are not supported yet. Website time is already part of browser app time, not additional screen time. Android's usage-event retention limits the available app history. The first version does not yet retain independent historical app snapshots, automate cloud sync, restore cloud history, or record page URLs.

## Run

Open the repository in Android Studio with Android SDK 35 and JDK 17. Use Gradle 8.9, then run the app on an Android 10+ device. The project does not include a Gradle wrapper yet.

```sh
gradle --no-daemon testDebugUnitTest assembleDebug
```

GitHub Actions builds the offline-configured debug APK when a commit is pushed. Firebase configuration is not needed for the offline build.

Open Settings in the app to enable usage access, then explicitly enable optional Chrome tracking from Android accessibility settings. Test website switching, idle gaps, and locking on the target phone before relying on the results.

For Firebase setup, see [docs/firebase-setup.md](docs/firebase-setup.md). For the project scope, see [docs/requirements.md](docs/requirements.md).

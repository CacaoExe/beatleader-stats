# BeatLeader Stats (Android)

An unofficial Android app for viewing and comparing [BeatLeader](https://beatleader.com) player stats and Beat Saber level preview highlights.

> This project is not affiliated with BeatLeader, BeatSaver or Beat Games. Data comes from their public APIs.

https://github.com/user-attachments/assets/384e9309-569f-4031-a8f9-e067f5db465b

## Features
- **Profile:** player search, global and country rank, rank and PP history, skill triangle, badges and achievements
- **Scores:** list with search and sorting, score details, map leaderboard
- **Compare:** two players on their common maps, who is better on which map
- **Clans:** clan ranking, members and captured maps
- **Following:** a feed of new scores from the players the pinned profile follows
- **Notifications:** new score, beaten score, new best PP; checked about once an hour, with a notification history
- **Widgets:** your own profile and a pinned comparison
- **Highlights:** a score replay on the fragment that plays in the level selection menu

Data you have already opened is available offline. No account, ads or analytics. The interface is in English and needs Android 8.0 or newer.

## Tech stack
Kotlin, Jetpack Compose, Material 3, Hilt, Retrofit + kotlinx.serialization, Room, DataStore, Paging 3, WorkManager, Glance, Coil, Vico.

## Getting started
Requirements: Android Studio (latest stable), JDK 17.

Gradle runs on JDK 17 by itself (`gradle/gradle-daemon-jvm.properties`); it only needs to be installed.
The Android SDK path is set in `local.properties` (`sdk.dir=...`, Android Studio creates the file) or with the `ANDROID_HOME` environment variable. The `platforms/android-37.0` and `build-tools/36.0.0` packages are required.

```bash
./gradlew assembleDebug
```

Before opening a PR: `./gradlew lint detekt test`.

## Documentation
- [`docs/api-notes.md`](docs/api-notes.md): verified API endpoints and fields
- [`docs/release.md`](docs/release.md): releasing a version and the baseline profile
- [`CONTRIBUTING.md`](CONTRIBUTING.md): branches, commits, PRs

## Team
- Developer A: data and stats
- Developer B: UI and highlights

## License
The code is licensed under [MIT](LICENSE). The names and imagery of Beat Saber, BeatLeader and BeatSaver belong to their respective owners and are not covered by it.

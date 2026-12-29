<h1 align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/assets/logo-dark.png">
    <img src="docs/assets/logo-light.png" alt="unstrap" height="56">
  </picture>
</h1>

**Unstrap Personal** is a local build of [sayed0am/unstrap](https://github.com/sayed0am/unstrap) for `rushikeshg25`. It uses its own Android app ID and signing key. The screenshots below come from upstream.

Wake up to how recovered you are. Train when your body is ready. Wind down when it's time.

unstrap is a calm Android app for the **Amazfit Helio Strap**. Other apps hand you dashboards to read. unstrap tells you how you slept, how ready you are and what your day needs, in plain words. It replaces the Zepp app, syncs your sleep, heart rate, HRV, SpO₂, stress and workouts, and keeps everything on your phone.

<p align="center">
  <img src="docs/screenshots/today.png" width="19%" alt="Today in the morning: Recovery 77, and how your body looks against your normal">
  <img src="docs/screenshots/evening.png" width="19%" alt="Today in the evening: the day in one line, Energy and steps">
  <img src="docs/screenshots/recovery-detail.png" width="19%" alt="The Recovery page: the score, its last seven days and what drove it">
  <img src="docs/screenshots/sleep.png" width="19%" alt="Sleep: last night's stages and night vitals">
  <img src="docs/screenshots/workout-live.png" width="19%" alt="During a walk: the pace in dots, 142 bpm in zone 3">
</p>

<sub>The first four use the sample data debug builds can generate. The workout is a real walk with a real strap.</sub>

## What it feels like

Most health apps hand you a wall of numbers. unstrap tries to answer one question at a time, in plain words.

- **Today changes with your day.** The app has moments: waking up, midday, your usual workout time, after a workout, evening and night. Each one leads with what matters then. In the morning it's how you slept and how recovered you are. Before your usual run it's whether you're ready for effort. In the evening it's the day in one sentence and when to head to bed.
- **Sentences first, numbers second.** "Recovered enough for your usual training" comes before the 74. Every number is compared with your own normal, not a stranger's.
- **Calm by design.** Dark screens, soft light instead of charts where it can, one colour per metric and no streaks, badges or nagging. Light that rises in a card is a level, like Energy filling up.
- **One tap to the why.** Every card opens a page with the reasoning, the last week, and what moved the number.

## Features

- **Recovery** each morning from HRV, resting heart rate and sleep, with what drove it
- **Energy**, your energy through the day: sleep fills it, effort and stress drain it
- **Sleep** stages, score, regularity, naps and night vitals
- **Activity**: steps, active minutes, Heart points, Load and time to recover
- **Workouts** started on the phone with live heart-rate zones, GPS maps and the strap buzzing you back into your zone
- **Live heart rate**, alarms and health alerts on the strap
- **Find strap**, restart, firmware version and an off-body reminder
- **Your data is yours**: CSV export and import, and Android Health Connect
- **Foldables and tablets**: two columns, with details opening beside the list

## Training in the personal fork

Open **You → Training** to use these tools. They work on your phone and do not require another account.

- **Habit journal and weekly report.** Record six optional habits for yesterday or change the date. Skip clears the answer. After at least five comparable yes/no pairs, the journal shows the difference in sleep on the following nights. It compares workout days and rest days separately over 90 days. These patterns cannot tell you what caused a change. The report compares consecutive seven-day periods using your workouts, main sleep and morning check-ins.
- **Daily coach and sleep planner.** Choose how much time you have. Start a timed workout from the suggestion or take a rest day. The zone is guidance. Set a desired wake time to see a suggested bedtime using sleep need, debt and load. This preview leaves your alarms unchanged. Body clock compares typical sleep midpoints on weekdays and weekends over four weeks.
- **Gym routines and personal records.** Use Push, Pull or Legs, or name a routine. Add one exercise per set, up to ten, then save or start. The muscle map counts each set toward one main group. Select a group to see its volume. The records page shows personal bests and your heaviest logged set per exercise.
- **Saved routes.** Use a regular outdoor workout with GPS and route saving enabled to add a course. Training analyzes up to 100 recent saved routes of at least 100 m. Select an effort to compare similar routes, then race it from the same starting point and direction. The live screen shows the gap at equal distance. A long buzz means you lost the lead and two short buzzes mean you regained it. Poor or off-course GPS can hide the comparison. A race uses GPS without automatically saving another route.
- **Training insights.** Compare recovery with strap scores and check-ins, run two-week habit experiments and review workout effort. The training calendar, sleep planner, stress timeline, breathing sessions and workout questions use local data.
- **Workout tools.** Review lifting progress, running splits and drift, or set optional water and fuel reminders. Under **Phone battery**, select a GPS interval and inspect activity timers. [How to test phone power and background steps](docs/phone-power-checks.md).

### Training and recovery in 3.9.3

- Tap the live workout header for the session heart rate graph and time in your zones. Adjust detected workouts before saving them, name free training sessions, and customize up to four launcher shortcuts.
- Log measurements in **You → Profile → Weight**. The newest measurement updates your profile. Daily and workout energy estimates use historical weights.
- Review [the upgrade notes](docs/releases/3.9.3-personal.1.md) for backup and restore, sleep corrections, Bluetooth changes and optional strap sharing.

### Recording and export in 3.8.3

- In **Running efficiency**, a pause or a GPS gap splits a run into separate efforts. You can still get a fastest kilometre within an uninterrupted section. After three steady runs of at least 20 minutes with enough live heart rate, compare pace near your usual heart rate over 30 and 90 days.
- A steady outdoor run with saved GPS and at least ten aligned minutes of step data can suggest a running step length. Choose **Use this step length** to apply it to future step estimates within 10 steps per minute of that cadence. **Reset step length** restores the default estimate. For a treadmill workout you can enter the machine distance in the workout summary. A later trim scales that distance by active time.
- In **Phone battery**, Precision remains the default. Adaptive requests fewer GPS fixes during steady movement. **Try pause savings** is a separate experiment that resets when the app process exits. [Compare recording quality and battery use on your phone](docs/phone-power-checks.md).

The heatmap counts separate workouts per area. It hides the first and last 200 m around each route endpoint by default. This display option does not erase GPS data or make a shared screenshot anonymous. Backups include journal entries, habit experiments, workout ratings, saved routines and routes you chose to keep.

## Install

Build the APK from this checkout using the instructions below. Open the signed personal APK on an **ARM64 phone running Android 11 or newer**. Keep Play Protect enabled. If Android blocks it, record the exact message and stop. See [Google’s warning guidance](https://developers.google.com/android/play-protect/warning-dev-guidance) and [upstream report #117](https://github.com/sayed0am/unstrap/issues/117).

This fork installs separately from the upstream app. Updates are manual and need the same personal signing key. Do not uninstall an app containing health history until you have a verified backup. Avoid having two apps connect to the strap at once.

To pair, you need your strap's auth key:

1. **Link the strap in the Zepp app once**, with an email and password account. (Google or Apple sign-in won't work inside unstrap, but you can add an email to your Zepp account.)
2. **Put the strap on its charger** near the phone and force-stop Zepp. Don't unlink the strap in Zepp, because that wipes the key.
3. In unstrap, go to **You → your strap → Sign in with Zepp**, check the strap it finds, and tap **Pair this strap**.

Can't add an email? Get the key on a computer with the [Gadgetbridge guide](https://gadgetbridge.org/basics/pairing/huami-xiaomi-server/#on-a-computer), then tap **Enter it yourself**. Treat the key like a password.

## Privacy

On supported straps, **Your strap → Share heart rate** controls the strap’s own Bluetooth broadcast. Nearby compatible devices can read your pulse while sharing is on. Turn it off after training. Opening the page reads the existing setting. The app never enables sharing automatically. Movement reminders run on the strap.

Bluetooth sync and route previews work offline after pairing. The app contacts Zepp when you sign in and loads map data when you choose a street map or Roads. Connecting Strava and sending workouts is optional. Pairing does not save your Zepp session. The fork removes GitHub update requests, APK installation, phone monitoring and notification access. [Privacy and permissions](docs/privacy.md) explains what each optional feature shares.

FIT files are unencrypted. The folder you select may sync to a cloud service. If you include GPS, the file contains the full saved route, including the endpoints hidden on the heatmap.

Open a finished phone workout and choose **Export FIT → Save file**. Sport, timing, laps and available totals are included. Full route, live heart rate and lifting details are separate choices, all initially off. To try it with Strava, choose the saved file on [Strava’s file upload page](https://www.strava.com/upload/select). Check the activity and its visibility before sharing. Saving a file does not upload it. The separate **Strava** button supports optional [private workout uploads](docs/strava.md). Other apps may omit details such as individual sets.

## Good to know

- **Strap battery.** Enable [history](docs/36-history.md) on the Strap page for a local chart, estimated time left and optional reminders before bed or a workout. Turning it off clears the history and reminder times.
- **Recording quality.** Check connection details on the Strap page. Saved workouts show a [heart rate timeline](docs/36-timeline.md) and a [coverage report](docs/36-report.md) that separates missing minutes from pauses.
- **Samsung workout Live Updates.** On Android 16 or later, start a run or an indoor cardio workout and tap the notification to return to the live screen. If the timer is missing, check **Settings → Lock screen and AOD → Now bar → Live notifications** for Unstrap Personal. [One UI controls which apps appear there](https://www.samsung.com/uk/support/mobile-devices/how-to-use-the-now-bar-on-the-lock-screen-of-your-samsung-galaxy-device/). If Android disables Live Updates or rejects both formats, the workout keeps its black notification card.
- **The first pairing still needs Zepp.** The strap only accepts a first pairing Zepp's server has signed. After that, Bluetooth sync works offline.
- **Scores won't match Zepp's.** unstrap uses its own model, written out in plain words in [calculations.md](docs/algorithms/calculations.md), with the research behind it in [evidence-review.md](docs/algorithms/evidence-review.md). Recovery needs about a week of nights before it shows a score, and settles over four weeks.
- **Android only.**
- **Not a medical device.** The scores are estimates for personal insight, not medical advice. If you're worried about a reading, talk to a health professional.

## For developers

The strap's protocol was worked out from the Zepp app by static analysis only, written up as specs in [`docs/protocol/`](docs/protocol), and every step checked on a real strap. The code is clean-room and uses no Gadgetbridge (AGPL) code. It was written with AI assistance.

```bash
./gradlew :protocol:test :app:testDebugUnitTest :app:assembleDebug
```

Use JDK 21, Android SDK Platform 37.2 and Android SDK Build Tools 37.0.0. Set `JAVA_HOME` and `ANDROID_HOME` to those installations.

For a personal release, use a private Android signing key stored outside the repository. Supply the existing Gradle signing variables `OPENSTRAP_KEYSTORE`, `OPENSTRAP_KEY_ALIAS`, `OPENSTRAP_KEYSTORE_PASSWORD` and `OPENSTRAP_KEY_PASSWORD` through your local environment. Keep the same key for every update. Without these settings, Gradle uses the debug certificate for local testing. You can also sign the built APK separately with Android's [apksigner](https://developer.android.com/tools/apksigner).

```bash
./gradlew --no-configuration-cache :app:assembleRelease
"$ANDROID_HOME/build-tools/37.0.0/apksigner" verify --verbose --print-certs app/build/outputs/apk/release/app-release.apk
```

The default version is `3.9.3-personal.1`. For updates, pass a higher numeric version, for example `-PappVersion=3.9.4-personal.1`. Only the first three numbers determine the Android version code.

`protocol/` is pure Kotlin (auth, encryption, sync and parsers) with a simulated strap for tests. `app/` is the Android app in Jetpack Compose. The design rules are in [`docs/design/halo/`](docs/design/halo).

To try it without a strap, build a demo copy that installs beside the real app and fill it with three weeks of sample data:

```bash
./gradlew :app:installDebug -PdemoApp
```

```bash
adb shell am start -n io.github.rushikeshg25.unstrap.demo/org.openstrap.app.MainActivity --ez demo_data true
```

Pushing a `vX.Y.Z` tag publishes a signed release through CI ([`android.yml`](.github/workflows/android.yml)). [releasing.md](docs/releasing.md) has the steps.

## License

[MIT](LICENSE-MIT) or [Apache-2.0](LICENSE-APACHE), your choice. Fonts are under the SIL OFL 1.1 ([licenses/](licenses)). unstrap is not affiliated with Zepp Health or Amazfit.

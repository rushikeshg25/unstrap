# Privacy in Unstrap Personal

The personal fork uses the Android app ID `io.github.rushikeshg25.unstrap`. It has its own local database and signing key. It does not read the original app's private files.

## Weight history

**You → Profile → Weight** stores measurements on the phone. The latest measurement supplies your profile weight. The app uses the weight for each day to estimate daily and workout calories. Dates before the first entry use the earliest weight as an estimate. No Health Connect weight access is requested.

Your chosen backups include the log. Deleting a measurement clears its weight and keeps an ID and timestamps to prevent an older backup from adding it again. Existing backup files remain unchanged.

## What can leave the phone

| When | Recipient and data |
| --- | --- |
| You enter your strap key manually | Bluetooth pairing uses the strap address and key. This path needs no network request from Unstrap. Keep the key private. |
| You choose **Sign in with Zepp** | An embedded browser loads Zepp's sign-in site. The site can load its own resources. The app reads the session cookies and asks Zepp for linked devices using the app token and user ID. It can try several regional Zepp servers. The request includes app and OS versions, language, country, time zone and a request ID. |
| You confirm **Pair this strap** | The app keeps the strap address, name and key on the phone. It does not save your Zepp account during pairing. The browser clears its cookies and site storage when the dialog closes. |
| You separately save a Zepp account | The app stores the app token, user ID, regional server and, if supplied, the login token and expiry information in private app storage. Remove them from **Strap → Zepp account**. The upstream firmware installation feature remains disabled. The firmware code can renew a session and send strap identifiers, firmware and hardware details to Zepp if re-enabled. |
| You show the street map or choose **Roads** | The map uses OpenFreeMap. Tile requests disclose the approximate area and your IP address. Matching the route to roads happens on the phone. Road tiles are cached for up to 30 days before refresh. Each newly opened workout map starts with the GPS line alone. Summary cards do not request tiles. |
| You enable Health Connect or import from it | Android Health Connect receives the records you authorize, including detailed workout heart rate. Other apps can read those records if you grant them access. Automatic sync is optional. |
| You save a backup or enable automatic backup | Android writes a ZIP containing health and settings data to the folder you select. A cloud-backed folder can sync it. The ZIP is unencrypted. It excludes pairing keys, Zepp credentials and automatic sync permissions. |
| You share a workout card or GPX | The selected app receives the shared image or route file. A GPX may identify places you visit. |
| You connect Strava | Authorization uses your browser or Strava app. Only www.strava.com receives the client credentials, authorization code and tokens over HTTPS. This requests activity write access. The phone stores the credentials, tokens, athlete ID, sharing preference and upload receipts encrypted using Android Keystore, outside the app backup. |
| You send a workout to Strava | The upload includes a time-based file ID, sport, times, pauses, laps and available totals. Manual sends can include live heart rate, lifting details or GPS cropped around both ends. Nearby places can still be identified. Automatic sharing starts off and excludes those details. Revoke in the Strava sheet. Uploaded activities stay on Strava. See [setup and data flow](strava.md). |
| You save a FIT workout | The chosen document provider gets an unencrypted file with the sport, timing, laps and available totals. A cloud folder can sync it. Full GPS including endpoints, live heart rate, and sets with reps and weights are optional. Heatmap masking does not apply. Recognized lifts may include a category. Custom exercise names and pairing details are excluded. |
| You open an external help or store link | The browser or store handles the link. |

The app does not poll GitHub or download or install app updates. It includes no author reporting endpoint, advertising SDK or analytics service in the reviewed source. The personal release disables the raw strap diagnostics buffer and removes Android log calls through R8. Debug builds can contain sensitive logs. Do not post them publicly.

## Training

Habit comparisons, weekly reports, workout suggestions, sleep planning and route comparisons run locally. Journal answers, saved gym routines and any accepted running step length and cadence are included in the unencrypted backup ZIP. Choose **Skip** to clear an answer. Previously exported copies remain in the folder you selected.

The route heatmap draws from saved GPS tracks without fetching map tiles. **Hide ends** masks points within 200 m of each route's own start and finish on that view. It leaves the saved data intact. Other routes and distinctive landmarks may still identify a place.

Racing a saved effort uses live GPS to calculate the time gap. It keeps a reference to the existing route for workout recovery. It does not save a new route. The gap can appear on the lock screen with your workout notification.

## Permissions

- **Nearby devices** lets the app find and communicate with the strap. Android 11 also requires location access for Bluetooth scanning.
- **Location** supports optional GPS during a workout. The connected-device and location foreground services keep a workout running when the screen turns off. The app does not request background location.
- **Post notifications** lets the app show its own connection, workout and reminder notifications. It cannot listen to other apps' notifications or monitor phone calls. The strap no longer mirrors these alerts.
- **Health Connect** read and write permissions cover the types listed in the [manifest](../app/src/main/AndroidManifest.xml). You control access in Android settings.
- **Internet** supports optional Zepp, map and Strava features. SDK components can also check network and Wi-Fi state. The shared HTTP client requires HTTPS and rejects redirects. Zepp account requests accept only the [listed Zepp API origins](../app/src/main/kotlin/org/openstrap/app/firmware/ZeppApp.kt).
- **Companion device**, **wake locks**, **battery optimization** and **boot** support Bluetooth reconnection and scheduled work. **Alarms and reminders** allows precise home-screen widget refreshes.

Android cloud backup is disabled. Android device-to-device migration can still transfer app data. The local health database and settings rely on Android app storage protections. Use a device screen lock and keep exported copies private.

## Strap sharing and reminders

On supported straps, **Your strap → Share heart rate** controls the strap’s own Bluetooth broadcast. Nearby compatible devices can read your pulse while sharing is on. Turn it off after training. Opening the page reads the existing setting. The app never enables sharing automatically. Movement reminders run on the strap.

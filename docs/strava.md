# Strava in the personal fork

This is an optional, single-user integration. No Strava app credential ships in the APK. For a file-only workflow, use **Export FIT → Save file** and the [file uploader](https://www.strava.com/upload/select).

## Connect on the phone

1. Use your own [Strava API application](https://www.strava.com/settings/api). Set the authorization callback domain to `localhost`. Keep its secret private. Never paste it into a PR, log or issue.
2. Open a finished phone workout and choose **Strava**. Enter the client ID and client secret for that API application. Sign in through the Strava app or browser. The scope requested by Unstrap is `activity:write`. Strava can also include its default read scope.
3. Return to Unstrap. Check the athlete ID before sending. If Android killed the app during authorization, or the ten-minute authorization window expired, connect again. If another app claims the callback, cancel and return to the file-only workflow.
4. Choose the optional details and press **Send this workout**. The upload requests `only_me` visibility. Check the activity, the map, the sport and visibility on Strava before sharing. Strava can recalculate or omit metrics and may reject sparse files.

## What gets sent

The default FIT includes sport, times, pauses, laps and available distance and calories. With GPS enabled, the Strava path omits filtered points within 200 metres of either end, including repeat visits. Very short tracks may have no points left. This cannot hide every sensitive location. A saved local FIT with GPS includes the whole route.

Live heart rate and lifting sets are separate choices. Weights, reps and known exercise categories can be shared. Custom exercise names are excluded. Automatic sharing is off by default. Enabling it sends only the default FIT on completion of future phone workouts. It does not backfill edits, send previous workouts or start a background polling service.

## Check an upload or disconnect

Open **Strava** from the same workout. Use **Check status** for pending uploads. The app stores the attempt before transmitting it. If a request times out, check Strava for the activity before unlocking another attempt. There is no automatic retry. Duplicate protection is local to the connected account on this phone. Disconnecting or clearing application data also clears the receipts.

**Revoke access and disconnect** switches off automatic sharing on this phone first. It then asks Strava to invalidate access. On success it clears the local link. If the request fails, retry to revoke access. If offline, **Forget on this phone** drops local credentials and receipts. Revoke access separately in [Strava settings](https://www.strava.com/settings/apps). Removing a workout from Unstrap does not remove it from Strava.

## Implementation and checks

[Mobile authorization](https://developers.strava.com/docs/authentication/) returns to `io.github.rushikeshg25.unstrap://localhost/strava`. The app accepts a single matching state and checks the scope before exchanging the code. It refreshes expiring tokens before [upload and status requests](https://developers.strava.com/docs/reference/#api-Uploads-createUpload). Android Keystore protects local storage. A phone is a public client and cannot guarantee the secrecy of a shared application credential. Do not distribute preconfigured credentials.

For a device check, try a short test workout with no optional fields, inspect it on Strava, then reopen the workout to verify the receipt. Check denial, revocation, loss of connectivity, a cropped loop and an automatic upload separately. Use only an account you control.

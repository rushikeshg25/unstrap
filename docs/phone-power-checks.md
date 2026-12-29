# Phone battery checks

Training → Phone battery counts starts and time while the phone is awake. Refresh takes a snapshot.
Android can run several components together, so adding those times does not measure the phone’s battery drain.
The counters reset with the process. They are never saved or exported.

## Compare matching sessions

1. Record the phone model, Android version, strap firmware, app revision and settings. Use the same strap,
   starting phone charge range, display settings, network conditions and route. Keep charging off during the test.
2. For a baseline use the previous build with one-second GPS. Repeat on this build in Precision mode before
   trying Balanced, Endurance and Adaptive. Repeat each route both ways. Compare distance, pace, missed turns and time
   until the first useful point. Lower fix coverage is expected with a longer requested interval.
3. For each run note elapsed and active time, live and recovered heart coverage, longest gap and battery change
   on each device. Check the phone’s Android battery statistics. Keep the raw records local.
4. Compare overnight idle, a screen-off walk, a one-hour indoor workout and a long pause. During a pause, verify
   that a failed save retries and GPS stops. Resume and confirm fresh samples arrive. The recording wake lock
   stays bounded while the screen is off. Releasing it sooner needs device evidence for sampling and keep-alives.
5. End the workout in the background. Verify the strap reconnects, the saved workout is complete, the step
   subscription settles, alerts occur once and a later sync backfills missing minutes.
6. With Health Connect already enabled, compare an unchanged export, a growing hour and a trimmed workout.
   Verify updates and deletions without duplicate records. With export disabled there should be no export work.

## Adaptive GPS and pause checks

Start a regular outdoor walk or run in **Adaptive** with route saving enabled for the comparison.
Start and resume should request one-second fixes. After 24 seconds of steady movement with good fixes,
expect three seconds on runs or up to eight on walks. Try a sharp turn, a speed change and poor reception.
Check that the request returns to one second when the change is detected. Race and structured workouts
should stay at one second. Actual fix intervals depend on Android. Compare the saved track with Precision
and check **GPS rate changes**. The live preview may differ slightly from the final full-route calculation.

Repeat a screen-off pause with **Try pause savings** off, then on. Check pauses under and over one minute.
Only the latter should allow the recording wake lock to release, after pending writes succeed. Resume from
the strap and from the phone. Check that recording restarts, no samples were lost and the next pause works.
Restart the process and verify the option is off again.

Record **Status updates** during a steady workout. Check prompt updates on pause, resume, rest, save failure
and end. For Health Connect, repeat an unchanged sleep export and check **Unchanged records skipped**.
Edit a sleep period and verify changes still reach Health Connect.

## Testing a background workout start

The extra subscription for workouts started while hidden is off by default. For a test, enable **Try background starts** under **Training → Phone battery**. It resets when the process exits. Record whether the existing subscribe, query and unsubscribe requests succeed on the paired firmware. Exercise
foreground to background, screen lock and unlock, starting and ending a workout while hidden, Bluetooth loss and
reconnect, and a missed acknowledgement. Compare the live step total to the next sync. Keep this option off by default until those observations are available.

## Interpreting results

The automated comparisons check sample preservation and model outputs. They cannot establish a percentage
battery saving. A change that loses recordings, stalls recovery after reconnect or silently changes privacy
settings should be held even if it appears to reduce power use.

For Balanced and Endurance, check the initial recording and a resume. Both request one-second fixes until the existing five-fix filter settles or 30 seconds pass. Then the selected rate applies, even indoors with no usable fix. Adaptive uses its own steady-motion rule. Compare time to usable GPS and the number of re-registrations at the same starting point.

## Reconnect catch-up

Leave **Sync after reconnecting** off for the baseline. After a successful full sync and over six hours out of range, enable it and reconnect with the app in the background. Expect one full sync. Repeat within an hour, while recording and with the option off. None should start another catch-up. Compare battery and missing records. The twelve-ping cadence stays unchanged.

# Phone battery checks for 3.7

Training → Phone battery counts starts and time while the phone is awake. Refresh takes a snapshot.
Android can run several components together, so adding those times does not measure the phone’s battery drain.
The counters reset with the process. They are never saved or exported.

## Compare matching sessions

1. Record the phone model, Android version, strap firmware, app revision and settings. Use the same strap,
   starting phone charge range, display settings, network conditions and route. Keep charging off during the test.
2. For a baseline use the previous build with one-second GPS. Repeat on this build in Precision mode before
   trying Balanced and Endurance. Repeat each route both ways. Compare distance, pace, missed turns and time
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

## Testing a background workout start

The extra subscription for workouts started while hidden is off by default. For a test, enable **Try background starts** under **Training → Phone battery**. It resets when the process exits. Record whether the existing subscribe, query and unsubscribe requests succeed on the paired firmware. Exercise
foreground to background, screen lock and unlock, starting and ending a workout while hidden, Bluetooth loss and
reconnect, and a missed acknowledgement. Compare the live step total to the next sync. Keep this option off by default until those observations are available.

## Interpreting results

The automated comparisons check sample preservation and model outputs. They cannot establish a percentage
battery saving. A change that loses recordings, stalls recovery after reconnect or silently changes privacy
settings should be held even if it appears to reduce power use.

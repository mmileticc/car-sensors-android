# Car Sensors (Android)

An Android app that turns a phone mounted in a car into a data logger for **vibration and driving analysis**.
It records the accelerometer and gyroscope at the phone's maximum rate (about 420 Hz on the test device),
GPS, device state and driver-pressed event markers, writes them to CSV files, and shows the main signals live.

This is a **proof of concept** and part of a larger project, *Acoustic Car Mechanic*: the long-term goal is
to suggest mechanical faults from what a phone senses in a car (vibration, later sound). The app itself
does **not** diagnose anything. It records reliable data and does a few simple live computations so the
quality of that data can be checked.

The offline analysis lives in a companion Python project (`car-sensors-analysis`), which also runs as a small
web service the app can send recordings to.

## What it records

| Source | Rate | Purpose |
|---|---|---|
| Accelerometer (3 axes, includes gravity) | max rate of the device | acceleration, braking, phone orientation, engine and road vibration |
| Gyroscope (3 axes) | max rate of the device | turns, forward-axis check |
| GPS | 1 Hz | independent reference for speed and position |
| Device state (battery temperature, thermal status) | 1 Hz | detect heating that could affect measurements |
| Events | on occurrence | automatic turns, idle start/stop, driver markers (pothole, speed bump, other) |
| Screen and microphone (optional) | continuous | video with narration, switchable off for sensor-only logging |

Each session is written to `Documents/CarSensors/<yyyy-MM-dd_HH-mm-ss>/`:

```
session.json        metadata: device, sensor rates, column descriptions, algorithm parameters
accel.csv           t_ns,x,y,z                raw accelerometer
gyro.csv            t_ns,x,y,z                raw gyroscope
gps.csv             fixes with speed, accuracy, bearing and GPS-derived acceleration
derived_10hz.csv    values computed live on the phone (see below)
device.csv          battery temperature, percentage, thermal status
events.csv          turns, idle spans, markers, session start/stop
```

All timestamps (`t_ns`) share one time base (`SystemClock.elapsedRealtimeNanos()`), so every file lines up.

## Live computations

- **Vehicle axes:** "up" from a slow low-pass of the accelerometer, "forward" from agreement with GPS
  acceleration, "left" as their cross product. This turns phone axes into longitudinal and lateral acceleration.
- **Vibration bands:** second-order Butterworth filters designed for the *measured* sensor rate, giving RMS
  vibration for the engine band (above 10 Hz) and the road band (1 to 10 Hz, vertical axis).
- **Turn detection** from the gyroscope, checked against GPS bearing and `speed x yaw rate`.
- **Marker spans:** the region of raised road vibration just before a marker press, since the driver presses
  the button a moment after the event.

## Analysis service

After a recording ends the app offers to send the session to the analysis service. Older recordings can be
picked from the "Snimci i analiza" screen. The session is zipped, uploaded with a token, and the returned
HTML report (spectrogram, vibration statistics, turn and marker checks) is shown in the app and kept on the
phone. The server address and token are typed once in the app and are never part of the source code.

A free-tier host puts the service to sleep when idle and wakes it only on a browser visit, so the app has a
"wake server" button that opens the address in the browser.

## Architecture

```
sensors/     SensorEngine and the detectors (axes, gravity, turns, vibration, events), on one sensor thread
logging/     session files via MediaStore, CSV rows, LineWriter (dedicated writer thread, never blocks sensors)
recording/   foreground service, optional screen and microphone recording
analysis/    session listing, zip packing, upload client, stored reports, controller
ui/          Jetpack Compose screens
math/        Butterworth biquad, low-pass filters, vectors
```

The sensor thread never touches the disk: samples go through a queue to a writer thread that flushes about
once per second, which bounds data loss if the app is killed.

## Build

Android Studio, Kotlin and Jetpack Compose. `minSdk` 30, `targetSdk` 37. Open the project and run the `app`
configuration, or `./gradlew assembleDebug`. Unit tests: `./gradlew testDebugUnitTest`.

Permissions: fine location (GPS speed), microphone and screen capture (optional recording), notifications
(foreground service), internet (analysis upload).

## Status

Tested on a Xiaomi Redmi Note 13 Pro+ 5G (Android 16) in a fixed windshield-vent mount, on city and highway
drives up to about 100 km/h. Planned next: a tachometer or OBD2 reference to calibrate the engine order,
longer-session handling and audio analysis.

`IZVESTAJ_MERENJA.md` (Serbian) explains in detail what is measured and why.

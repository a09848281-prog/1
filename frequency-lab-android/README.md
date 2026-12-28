# Frequency Lab for Android

Native Android tone generator and acoustic input test.

## Features

- Direct PCM sine-wave output through Android AudioTrack.
- Frequency control from 20 Hz to 22,000 Hz.
- Starts at 21,000 Hz and includes 20.5, 21, 21.5 and 22 kHz presets.
- Low default digital output level with a limited in-app level control.
- Microphone capture capability probe for 44.1, 48 and 96 kHz AudioRecord configurations.
- Uses UNPROCESSED capture only when Android reports that the device supports it; otherwise tries VOICE_RECOGNITION and then MIC.
- Acoustic loopback sweep from 100 Hz to 22 kHz, with finer 250 Hz steps in the 20–22 kHz band.
- Hann-windowed Goertzel tone analysis with nearby-frequency comparison to reduce false detections.

## Important measurement limitations

The highest AudioRecord configuration accepted by Android is not the microphone's guaranteed acoustic bandwidth. Android may resample internally. The acoustic sweep measures the entire chain (phone speaker, room distance, microphone and OS audio path), so it cannot isolate the microphone's true upper cutoff without a calibrated external sound source.

A non-detection does not prove the microphone cannot capture that frequency; the phone speaker may not emit enough energy there, or the OS may filter it. The app reports measured detections rather than claiming a certified frequency response.

Pure sine waves are used to minimize harmonic components. Frequencies above 20 kHz are generally beyond typical human hearing, but hearing varies and speaker distortion can produce audible components. Keep the phone media volume low, do not point it at ears or animals, and use brief tests only.

## Build

Requires JDK 17, Android SDK Platform 35 and Gradle 8.9.

```sh
gradle assembleDebug
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`

GitHub Actions builds on pushes to the `frequency-lab-apk` branch and publishes a GitHub Release asset.

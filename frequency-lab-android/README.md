# Frequency Lab for Android

Android app for generating a sine tone from 20 Hz to 22,000 Hz.

## Features

- Real-time frequency adjustment with a numeric field and slider
- Start/stop tone playback
- Eight frequency presets
- Adjustable app output level (0–20%)
- Optional microphone-assisted sweep to show the lowest and highest test tones detected by the phone microphone
- Runs locally; no network permission is requested

## Important measurement limitation

The microphone-assisted test reports frequencies detected by the phone microphone while the speaker plays a test tone. It is only an estimate of the complete speaker/microphone/system chain, not a certified speaker frequency-response measurement. A tone not detected by the microphone is not proof that the speaker emitted no sound.

## Build

Requires JDK 17, Android SDK Platform 35, and Gradle 8.9.

```sh
gradle assembleDebug
```

APK output:

`app/build/outputs/apk/debug/app-debug.apk`

GitHub Actions builds the APK when changes are pushed to the `frequency-lab-apk` branch and publishes it as a GitHub Release asset.

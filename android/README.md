# Notice for Android

Notice is an observation build for Android 8.0 and newer. It reads available WhatsApp and WhatsApp Business notification previews after the owner opts in. Original alerts stay active. The app cannot read chat history, fetch media or reliably prevent the first sound.

## Install and test

Use JDK 17, Android SDK platform 35 and Build Tools 35.0.0. Open this directory in Android Studio or run these commands here.

```sh
./test.sh
./gradlew :app:lintDebug :app:assembleDebug :app:assembleRelease
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

1. Launch Notice. Observation starts paused. Read the disclosure before choosing **Enable observation**.
2. Open **Manage notification access**. Grant Notice access only on a device you control. Android grants broad access. The listener checks the package before reading a message. If Android restricts sideloaded apps, use an Android Studio development installation or a managed testing track.
3. Send synthetic messages from a second test account. Check that original WhatsApp alerts still arrive. Compare counts for “No emergency”, “Dad is in hospital”, “Udane call pannu” and “Send your OTP”. Test a non-WhatsApp app too. Android can hide, combine or update previews. Counts represent events, not unique messages.
4. Opt into school priority to promote exam and class changes. Optional hourly digests contain a count only. Grant notification permission when prompted. JobScheduler defers delivery during 22:00–07:00 local time and may delay it further. Reopen Notice after reboot to reschedule.
5. Pause, revoke access or reset preferences. Verify counts stop on pause and reset clears the counters. Revoking system access requires Android Settings.

## Privacy and release checks

The app declares no internet permission. Message bodies and contact names are never written to storage. Counters and switches use private preferences with backup disabled. Notification keys and posting times are held in a bounded in-memory map to reduce duplicates. No analytics or advertising SDK is bundled.

The Android rules run separately from the Python engine. No AI, OCR, voice transcription or automatic learning runs on the phone. Risk labels are recommendations. Never rely on Notice for emergency delivery.

Before distributing, test access revocation and re-grant, missing previews, notification grouping, locked screens, work profiles, process death, reboot, Doze, quiet-hour boundaries, summary permissions, battery use and false negatives on your target vendors and Android versions. Review the disclosure and store policies. Use an owner-managed signing key and an internal test track. Release builds are unsigned by design. Never commit signing files.

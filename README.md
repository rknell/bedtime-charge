# Bedtime Charge

Bedtime Charge is an Android app for families who want selected entertainment apps to require external power at night. It defaults to **10 pm–7 am**. A parent PIN lets you pause the rule for **10 minutes, 30 minutes, 1 hour, 2 hours, 3 hours, 5 hours, 10 hours, or the rest of the night**. The PIN also protects changes to the schedule and app list.

## Install and set up

1. Open the signed APK on Android 9 or later. If prompted, allow the app opening the APK to install unknown apps.
2. Open Bedtime Charge, set a parent PIN, and choose entertainment apps. Tap **Start** and **End** to change the hours.
3. Open **Accessibility settings**, find **Bedtime Charge**, and enable it. If your phone blocks this for a sideloaded app, open **Settings → Apps → Bedtime Charge → ⋮ → Allow restricted settings**, then go back and enable it. [Android restricted settings help](https://support.google.com/android/answer/12623953)
4. Try a selected app while the phone is unplugged during the schedule. Connect power to remove the cover. Unplugging during the schedule brings it back. The cover also has **Go to Home** and **Parent PIN · Pause restriction**. Enter the PIN and choose a duration. **Rest of the night** ends at your configured schedule end, and timed choices run from when selected.

### Xiaomi 17T shows “Bedtime schedule enabled” but no cover

Update to [v1.2.0](https://github.com/rknell/bedtime-charge/releases/tag/v1.2.0) or later through Obtainium or the [latest GitHub release](https://github.com/rknell/bedtime-charge/releases/latest). On a Xiaomi 17T, the cover failed to appear with both permissions enabled on v1.1.0. Switching to Android’s accessibility overlay (`TYPE_ACCESSIBILITY_OVERLAY`) in v1.2.0 fixed it on that handset.

After updating, check that **Bedtime Charge** is still enabled in Accessibility settings. Test with one selected app open full-screen during the schedule and the charger disconnected. You can leave **Display over other apps** off.

## Phone and medical access

The picker excludes recognised Dexcom and Omnipod apps, launchers and diallers. Choose only entertainment apps. The Accessibility service checks the visible window's app identifier and displays the cover with an accessibility overlay. No separate **Display over other apps** permission is required. It has no network permission and does not change device notification, Bluetooth, Do Not Disturb, or battery settings.

An accessibility overlay can obscure system alerts. Test bedtime behaviour on a spare phone first. If you use it on your child's phone, verify that Dexcom readings and alerts still work on that phone with the cover showing before relying on it overnight. For a phone running the Omnipod 5 app, Insulet advises against sideloading. [Omnipod 5 safety guide](https://www.omnipod.com/sites/default/files/Omnipod-5_important-safety-information-guide_us-english.pdf)

Accessibility and uninstall remain available in Android settings. The PIN protects the app's own controls. The cover applies to the selected app when it is the sole foreground app. Split-screen, picture-in-picture, existing audio playback and other Android profiles can bypass the cover.

## Build

Use JDK 17 and Android SDK 36. Set `ANDROID_HOME` or your Android Studio SDK location.

```sh
./gradlew testDebugUnitTest lintDebug assembleRelease
```

The release output is at `app/build/outputs/apk/release/app-release-unsigned.apk`. Sign it with your own Android signing key to distribute a build.

## Signed GitHub releases

Run `bash scripts/configure-signing.sh` once with an authenticated GitHub CLI on the signing computer. It checks the certificate and sends the keystore and password directly to the repository's Actions secrets. The default directory is `~/.local/share/bedtime-charge`. Keep an independent encrypted backup of both `release.p12` and `release-password` in a password manager. GitHub does not let you retrieve the secret values later.

For each subsequent release, increment both version fields in `app/build.gradle`, push to main and run **Actions → Release APK → Run workflow** on main. The workflow checks the signing certificate before publishing the APK for Obtainium.

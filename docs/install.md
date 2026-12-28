# Installing OpenVolume

## Android (Android 12 or later)

1. Download `OpenVolume-X.Y.Z.apk` from the latest "OpenVolume for Android"
   release on GitHub, on the phone.
2. Open it. The first time, allow your browser to install unknown apps.
3. Add the tiles: swipe down twice, tap the pencil, and drag **Volume** and
   **Presets** into the active tiles. The app's settings offer to add them too.
4. Tap Volume to open the volume panel, and Presets to change preset; long-press
   either for the settings.
5. Optional: add the widget (touch and hold the home screen → Widgets →
   OpenVolume) for the presets and the output switcher, or touch and hold
   the app icon for the same shortcuts.

Updates install over the previous version. In the app's settings, the version
row checks for a new one and installs it; the first time Android asks to allow
installs from OpenVolume. With a computer:
`adb install -r OpenVolume-X.Y.Z.apk`.

### What the app asks for, and why

| Permission | Why |
|---|---|
| `ACCESS_NOTIFICATION_POLICY` | Declared so that Android lists OpenVolume under **Do Not Disturb access**. Only needed to change the ring or notification volume while Do Not Disturb is on; the dialog asks for it when that happens. |
| `INTERNET` | Only when you tap **Check for updates** in the settings: the project's releases on GitHub, then the download. |
| `REQUEST_INSTALL_PACKAGES`, `UPDATE_PACKAGES_WITHOUT_USER_ACTION` | To install the downloaded release, and later ones without a confirmation where Android allows it. |

No automatic network access, no notifications, no background services.

## Release keys (maintainer)

Create the Android release key once and keep it, with its passwords, in a
password manager. Losing it means users must uninstall to update.

```sh
keytool -genkeypair -v -keystore openvolume-release.jks -alias openvolume \
  -keyalg RSA -keysize 4096 -validity 36500 -dname "CN=OpenVolume"
base64 -i openvolume-release.jks | gh secret set ANDROID_KEYSTORE_BASE64 -R MicheledG/OpenVolume
gh secret set ANDROID_KEYSTORE_PASSWORD -R MicheledG/OpenVolume
gh secret set ANDROID_KEY_ALIAS -R MicheledG/OpenVolume --body openvolume
gh secret set ANDROID_KEY_PASSWORD -R MicheledG/OpenVolume
```

Then tag: `git tag android-v0.1.0 && git push origin android-v0.1.0`.

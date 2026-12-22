# Pomodoro

One-file timer app (`pomodoro.html`) with Casual, Structured and Flowmodoro modes.
GitHub Actions wraps it in an Android app with Capacitor and builds an APK.

## Get the APK

1. Create a new GitHub repository and upload everything in this folder
   (keep the `.github/workflows/build-apk.yml` path exactly).
2. Open the **Actions** tab. The build starts by itself on every push to `main`
   (or press **Run workflow** on "Build Android APK").
3. When it turns green, open the run and download **Pomodoro-apk** from *Artifacts*.
4. Unzip it and install `Pomodoro.apk` on your phone (allow "install unknown apps").

To publish it as a release download, push a tag: `git tag v1.0.0 && git push origin v1.0.0`.
The APK is attached to that release automatically.

## Change things

- App name and package id: `capacitor.config.json` (change `com.example.pomodoro` to your own id).
- App code: edit `pomodoro.html` and push again.
- The build makes a *debug* APK, which installs fine on phones but cannot go on Google Play.
  A signed release build needs a keystore stored in GitHub secrets.

## Notes

- The Chrome pop-up window is not available inside the Android app, so the Pop-up button hides itself there.
- Settings and history are saved on the phone and survive app restarts.

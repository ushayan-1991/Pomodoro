# Pomodoro (Android app)

`www/index.html` is the whole timer app. GitHub Actions wraps it with Capacitor, adds the
notification + home screen widget code from `native/`, and builds `Pomodoro.apk`.

## Folder map

- `www/index.html` - the app (edit this, push, and a new APK is built)
- `native/` - Android code for the lock screen notification and the widget (no need to touch)
- `.github/workflows/build-apk.yml` - the build
- `capacitor.config.json` - app name and package id (change `com.example.pomodoro` once, before first install)

## Build

Push to `main` (or Actions -> Build Android APK -> Run workflow). When it is green, download
**Pomodoro-apk** from the run's Artifacts. Push a tag like `v2.0.0` to also get a Release download.

## First install on the phone

1. Uninstall any older version (Android refuses an update signed with a different key).
2. Install `Pomodoro.apk`.
3. Open the app and start a timer. Allow notifications if asked.
4. App -> Settings -> Android app: open Notifications, Battery and Auto-start and allow the app
   (on OPPO this stops the phone from killing the timer).
5. Home screen: press and hold -> Widgets -> Pomodoro.

## Notes

- The timer in the notification and widget keeps counting by itself, and an alarm notification
  sounds when the time is up, even when the app is closed.
- Notification/widget buttons: Pause/Resume, Reset, Start break, Skip. Widget idle buttons start
  your first three Structured intervals, or Flow.
- Stopping Flow with "take a break" is done inside the app.

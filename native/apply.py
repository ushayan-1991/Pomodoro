"""Run after `npx cap add android`: copies the notification, widget and timer code into the Android project."""
import json
import os
import shutil
import sys

here = os.path.dirname(os.path.abspath(__file__))
repo = os.path.dirname(here)
app_id = json.load(open(os.path.join(repo, "capacitor.config.json")))["appId"]
main = os.path.join(repo, "android", "app", "src", "main")
if not os.path.isdir(main):
    sys.exit("android/app/src/main not found - run 'npx cap add android' first")

# 1. Java files (the package name is the app id)
java_dir = os.path.join(main, "java", *app_id.split("."))
os.makedirs(java_dir, exist_ok=True)
src_java = os.path.join(here, "java")
for name in os.listdir(src_java):
    text = open(os.path.join(src_java, name), encoding="utf-8").read().replace("__APP_ID__", app_id)
    open(os.path.join(java_dir, name), "w", encoding="utf-8").write(text)

# 2. Layout, drawables and widget info
for sub in ("layout", "drawable", "xml"):
    src = os.path.join(here, "res", sub)
    dst = os.path.join(main, "res", sub)
    os.makedirs(dst, exist_ok=True)
    for name in os.listdir(src):
        shutil.copy(os.path.join(src, name), os.path.join(dst, name))

# 3. Manifest: widget, button receiver and permissions
mf = os.path.join(main, "AndroidManifest.xml")
text = open(mf, encoding="utf-8").read()
if "PomoActionReceiver" not in text:
    receivers = """
        <receiver android:name=".PomoWidget" android:exported="true" android:label="Pomodoro">
            <intent-filter>
                <action android:name="android.appwidget.action.APPWIDGET_UPDATE" />
            </intent-filter>
            <meta-data android:name="android.appwidget.provider" android:resource="@xml/pomo_widget_info" />
        </receiver>
        <receiver android:name=".PomoActionReceiver" android:exported="false" />
    </application>"""
    permissions = """
    <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
    <uses-permission android:name="android.permission.VIBRATE" />
    <uses-permission android:name="android.permission.SCHEDULE_EXACT_ALARM" android:maxSdkVersion="32" />
    <uses-permission android:name="android.permission.USE_EXACT_ALARM" />
</manifest>"""
    if "</application>" not in text or "</manifest>" not in text:
        sys.exit("unexpected AndroidManifest.xml")
    text = text.replace("</application>", receivers, 1).replace("</manifest>", permissions, 1)
    open(mf, "w", encoding="utf-8").write(text)

print("Native timer code added for", app_id)

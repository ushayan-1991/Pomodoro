package __APP_ID__;

import android.Manifest;
import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import org.json.JSONObject;

/** The link between the web app (index.html) and the notification and widget. */
@CapacitorPlugin(name = "PomoTimer")
public class PomoTimerPlugin extends Plugin {

    @Override
    protected void handleOnResume() {
        PomoStore.foreground = true;
        try {
            PomoUi.cancelAlert(getContext());
        } catch (Exception e) {
            // ignore
        }
    }

    @Override
    protected void handleOnPause() {
        PomoStore.foreground = false;
    }

    /** The web app tells us its current timer. */
    @PluginMethod
    public void sync(PluginCall call) {
        try {
            JSObject d = call.getData();
            JSONObject cur = PomoStore.get(getContext());
            boolean moved = PomoStore.reconcile(cur);
            JSObject res = new JSObject();
            if (d.optLong("seq", 0L) < cur.optLong("seq", 0L)) {
                if (moved) {
                    PomoStore.put(getContext(), cur);
                    PomoUi.apply(getContext(), cur);
                }
                res.put("stale", true);
                res.put("state", new JSObject(cur.toString()));
                call.resolve(res);
                return;
            }
            JSONObject n = PomoStore.fromJs(d, cur);
            PomoStore.put(getContext(), n);
            PomoUi.apply(getContext(), n);
            res.put("stale", false);
            call.resolve(res);
        } catch (Exception e) {
            call.reject(String.valueOf(e));
        }
    }

    /** The web app asks what the notification or widget did meanwhile. */
    @PluginMethod
    public void getState(PluginCall call) {
        try {
            JSONObject cur = PomoStore.get(getContext());
            if (PomoStore.reconcile(cur)) {
                PomoStore.put(getContext(), cur);
                PomoUi.apply(getContext(), cur);
            }
            call.resolve(new JSObject(cur.toString()));
        } catch (Exception e) {
            call.reject(String.valueOf(e));
        }
    }

    /** The web app has saved a finished session to its history. */
    @PluginMethod
    public void ack(PluginCall call) {
        try {
            JSONObject cur = PomoStore.get(getContext());
            PomoStore.set(cur, "ul", false);
            PomoStore.put(getContext(), cur);
            call.resolve();
        } catch (Exception e) {
            call.reject(String.valueOf(e));
        }
    }

    @PluginMethod
    public void ensureNotifications(PluginCall call) {
        try {
            if (Build.VERSION.SDK_INT >= 33
                    && ContextCompat.checkSelfPermission(getContext(), Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(getActivity(), new String[]{Manifest.permission.POST_NOTIFICATIONS}, 4242);
            }
        } catch (Exception e) {
            // ignore
        }
        call.resolve();
    }

    /** Opens a phone settings page: notifications, battery, auto-start (OPPO) or app info. */
    @PluginMethod
    public void openSettings(PluginCall call) {
        String which = call.getString("which", "app");
        Activity a = getActivity();
        String pkg = getContext().getPackageName();
        Intent i = null;
        if ("battery".equals(which)) {
            i = new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
        } else if ("notifications".equals(which)) {
            i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
            i.putExtra(Settings.EXTRA_APP_PACKAGE, pkg);
        } else if ("autostart".equals(which)) {
            String[][] tries = {
                    {"com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"},
                    {"com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity"},
                    {"com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity"}
            };
            for (String[] t : tries) {
                Intent x = new Intent();
                x.setComponent(new ComponentName(t[0], t[1]));
                if (x.resolveActivity(a.getPackageManager()) != null) {
                    i = x;
                    break;
                }
            }
        }
        if (i == null) {
            i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + pkg));
        }
        try {
            a.startActivity(i);
        } catch (Exception e) {
            try {
                a.startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + pkg)));
            } catch (Exception e2) {
                // nothing more to try
            }
        }
        call.resolve();
    }
}

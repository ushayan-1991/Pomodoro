package __APP_ID__;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.SystemClock;
import android.view.View;
import android.widget.RemoteViews;
import androidx.core.app.NotificationCompat;
import org.json.JSONArray;
import org.json.JSONObject;

/** Draws the notification and the home screen widget, and sets the end-of-timer alarm. */
public class PomoUi {
    static final String CH_TIMER = "pomo_timer";
    static final String CH_ALERT = "pomo_alert";
    static final int ID_TIMER = 1;
    static final int ID_ALERT = 2;

    static void apply(Context c, JSONObject o) {
        try {
            render(c, o);
        } catch (Exception e) {
            // never crash because of a notification
        }
        try {
            widgets(c, o);
        } catch (Exception e) {
            // ignore
        }
        try {
            alarm(c, o);
        } catch (Exception e) {
            // ignore
        }
    }

    static String fmt(long ms) {
        long s = (Math.max(0L, ms) + 999L) / 1000L;
        long h = s / 3600L;
        long m = (s % 3600L) / 60L;
        long r = s % 60L;
        String mm = (m < 10 ? "0" : "") + m;
        String ss = (r < 10 ? "0" : "") + r;
        if (h > 0) return h + ":" + mm + ":" + ss;
        return mm + ":" + ss;
    }

    static PendingIntent openApp(Context c) {
        Intent i = c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
        if (i == null) i = new Intent();
        return PendingIntent.getActivity(c, 1, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static PendingIntent act(Context c, String action, int idx) {
        Intent i = new Intent(c, PomoActionReceiver.class);
        i.setAction(action);
        i.setData(Uri.parse("pomo://" + action + "/" + idx));
        i.putExtra("i", idx);
        return PendingIntent.getBroadcast(c, 0, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static void channels(Context c, NotificationManager nm) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationChannel t = new NotificationChannel(CH_TIMER, "Running timer", NotificationManager.IMPORTANCE_LOW);
        t.setDescription("Shows the running timer and its buttons");
        t.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        t.setShowBadge(false);
        nm.createNotificationChannel(t);

        NotificationChannel a = new NotificationChannel(CH_ALERT, "Timer finished", NotificationManager.IMPORTANCE_HIGH);
        a.setDescription("Sounds when a focus or break time is over");
        Uri u = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
        if (u == null) u = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
        AudioAttributes aa = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        a.setSound(u, aa);
        a.enableVibration(true);
        a.setVibrationPattern(new long[]{0, 400, 200, 400, 200, 400});
        a.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(a);
    }

    static void render(Context c, JSONObject o) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        channels(c, nm);
        String ph = o.optString("ph", "idle");
        if (ph.equals("idle")) {
            nm.cancel(ID_TIMER);
        } else {
            nm.notify(ID_TIMER, ongoing(c, o));
        }
    }

    static void cancelAlert(Context c) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.cancel(ID_ALERT);
    }

    static Notification ongoing(Context c, JSONObject o) {
        String ph = o.optString("ph", "idle");
        boolean run = o.optBoolean("run", false);
        boolean up = o.optBoolean("up", false);
        String task = o.optString("task", "");
        String title = ph.equals("break") ? "Break" : (ph.equals("wait") ? "Focus finished" : "Focus");
        if (!task.isEmpty() && ph.equals("work")) title = title + " \u00b7 " + task;

        NotificationCompat.Builder b = new NotificationCompat.Builder(c, CH_TIMER)
                .setSmallIcon(R.drawable.ic_stat_pomo)
                .setContentTitle(title)
                .setContentIntent(openApp(c))
                .setOnlyAlertOnce(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setCategory(NotificationCompat.CATEGORY_PROGRESS)
                .setOngoing(!ph.equals("wait"));

        if (ph.equals("wait")) {
            b.setShowWhen(false);
            b.setContentText("Start your break now");
            b.addAction(0, "Start break", act(c, PomoStore.A_BREAK, 0));
            b.addAction(0, "Skip", act(c, PomoStore.A_SKIP, 0));
        } else if (run) {
            b.setShowWhen(true);
            b.setUsesChronometer(true);
            if (up) {
                b.setWhen(o.optLong("fs", System.currentTimeMillis()));
                b.setContentText("Counting up");
            } else {
                b.setWhen(o.optLong("end", System.currentTimeMillis()));
                b.setChronometerCountDown(true);
                b.setContentText("Time left");
            }
            b.addAction(0, "Pause", act(c, PomoStore.A_TOGGLE, 0));
            b.addAction(0, "Reset", act(c, PomoStore.A_RESET, 0));
        } else {
            long v = up ? o.optLong("fe", 0L) : o.optLong("rem", 0L);
            b.setShowWhen(false);
            b.setContentText("Paused \u00b7 " + fmt(v) + (up ? " elapsed" : " left"));
            b.addAction(0, "Resume", act(c, PomoStore.A_TOGGLE, 0));
            b.addAction(0, "Reset", act(c, PomoStore.A_RESET, 0));
        }
        return b.build();
    }

    /** Loud notification for the end of a focus or break time. */
    static void alert(Context c, JSONObject o) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        channels(c, nm);
        String ph = o.optString("ph", "idle");
        String reason = o.optString("reason", "");

        NotificationCompat.Builder b = new NotificationCompat.Builder(c, CH_ALERT)
                .setSmallIcon(R.drawable.ic_stat_pomo)
                .setContentIntent(openApp(c))
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setTimeoutAfter(120000L);
        if (Build.VERSION.SDK_INT < 26) b.setDefaults(Notification.DEFAULT_ALL);

        if (ph.equals("wait")) {
            b.setContentTitle("Focus finished");
            b.setContentText("Time for a break");
            b.addAction(0, "Start break", act(c, PomoStore.A_BREAK, 0));
            b.addAction(0, "Skip", act(c, PomoStore.A_SKIP, 0));
        } else if (ph.equals("idle") && reason.equals("end")) {
            b.setContentTitle("Break over");
            b.setContentText("Ready for the next round");
        } else {
            nm.cancel(ID_ALERT);
            return;
        }
        nm.notify(ID_ALERT, b.build());
    }

    static void alarm(Context c, JSONObject o) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        Intent i = new Intent(c, PomoActionReceiver.class);
        i.setAction(PomoStore.A_END);
        PendingIntent pi = PendingIntent.getBroadcast(c, 77, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        am.cancel(pi);
        String ph = o.optString("ph", "idle");
        boolean timed = o.optBoolean("run", false) && !o.optBoolean("up", false);
        if (timed && (ph.equals("work") || ph.equals("break") || ph.equals("wait"))) {
            long at = o.optLong("end", 0L);
            long now = System.currentTimeMillis();
            if (at <= now) at = now + 500L;
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            }
        }
    }

    static void widgets(Context c, JSONObject o) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, PomoWidget.class));
        if (ids == null || ids.length == 0) return;
        m.updateAppWidget(ids, widgetViews(c, o));
    }

    static String presetText(JSONObject o) {
        JSONArray pre = o.optJSONArray("pre");
        if (pre == null) return "00:00";
        JSONArray p = pre.optJSONArray(o.optInt("sel", 0));
        if (p == null) p = pre.optJSONArray(0);
        if (p == null) return "00:00";
        return fmt(p.optInt(0, 25) * 60000L);
    }

    static RemoteViews widgetViews(Context c, JSONObject o) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.pomo_widget);
        String ph = o.optString("ph", "idle");
        boolean run = o.optBoolean("run", false);
        boolean up = o.optBoolean("up", false);
        String task = o.optString("task", "");
        long now = System.currentTimeMillis();
        boolean live = run && (ph.equals("work") || ph.equals("break"));
        boolean canCount = Build.VERSION.SDK_INT >= 24;

        String label;
        String stat;
        if (ph.equals("idle")) {
            label = "READY";
            stat = presetText(o);
        } else if (ph.equals("wait")) {
            label = "FOCUS DONE";
            stat = "00:00";
        } else {
            label = ph.equals("break") ? (run ? "BREAK" : "BREAK PAUSED") : (run ? "FOCUS" : "PAUSED");
            if (!task.isEmpty() && ph.equals("work") && run) label = label + " \u00b7 " + task.toUpperCase();
            if (up) {
                stat = fmt((run ? now - o.optLong("fs", now) : o.optLong("fe", 0L)) - 999L);
            } else {
                stat = fmt(run ? o.optLong("end", now) - now : o.optLong("rem", 0L));
            }
        }
        v.setTextViewText(R.id.w_label, label);

        if (live && (up || canCount)) {
            long el = SystemClock.elapsedRealtime();
            long base = up ? el - (now - o.optLong("fs", now)) : el + (o.optLong("end", now) - now);
            v.setViewVisibility(R.id.w_chr, View.VISIBLE);
            v.setViewVisibility(R.id.w_time, View.GONE);
            if (canCount) v.setChronometerCountDown(R.id.w_chr, !up);
            v.setChronometer(R.id.w_chr, base, null, true);
        } else {
            v.setViewVisibility(R.id.w_chr, View.GONE);
            v.setViewVisibility(R.id.w_time, View.VISIBLE);
            v.setTextViewText(R.id.w_time, stat);
        }

        int[] ids = {R.id.w_b1, R.id.w_b2, R.id.w_b3, R.id.w_b4};
        String[] txt = new String[4];
        PendingIntent[] pi = new PendingIntent[4];
        if (ph.equals("idle")) {
            JSONArray pre = o.optJSONArray("pre");
            int n = 0;
            if (pre != null) {
                for (int i = 0; i < pre.length() && n < 3; i++) {
                    JSONArray p = pre.optJSONArray(i);
                    if (p == null) continue;
                    txt[n] = p.optInt(0, 25) + "m";
                    pi[n] = act(c, PomoStore.A_START, i);
                    n++;
                }
            }
            if (o.optBoolean("flow", true) && n < 4) {
                txt[n] = "FLOW";
                pi[n] = act(c, PomoStore.A_FLOW, 0);
            }
        } else if (ph.equals("wait")) {
            txt[0] = "BREAK";
            pi[0] = act(c, PomoStore.A_BREAK, 0);
            txt[1] = "SKIP";
            pi[1] = act(c, PomoStore.A_SKIP, 0);
        } else {
            txt[0] = run ? "PAUSE" : "RESUME";
            pi[0] = act(c, PomoStore.A_TOGGLE, 0);
            txt[1] = "RESET";
            pi[1] = act(c, PomoStore.A_RESET, 0);
        }
        for (int k = 0; k < 4; k++) {
            if (txt[k] == null) {
                v.setViewVisibility(ids[k], View.GONE);
            } else {
                v.setViewVisibility(ids[k], View.VISIBLE);
                v.setTextViewText(ids[k], txt[k]);
                v.setOnClickPendingIntent(ids[k], pi[k]);
            }
        }
        v.setOnClickPendingIntent(R.id.w_root, openApp(c));
        return v;
    }
}

package __APP_ID__;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;

/** Keeps the timer state that the notification and the widget are drawn from. */
public class PomoStore {
    static final String A_TOGGLE = "pomo.TOGGLE";
    static final String A_RESET = "pomo.RESET";
    static final String A_START = "pomo.START";
    static final String A_FLOW = "pomo.FLOW";
    static final String A_BREAK = "pomo.BREAK";
    static final String A_SKIP = "pomo.SKIP";
    static final String A_END = "pomo.END";

    /** True while the app screen is open. Then the web app plays its own alarm. */
    static volatile boolean foreground = false;

    static synchronized JSONObject get(Context c) {
        try {
            String s = c.getSharedPreferences("pomo_timer", Context.MODE_PRIVATE).getString("s", null);
            if (s != null) return new JSONObject(s);
        } catch (Exception e) {
            // use a fresh state below
        }
        return fresh();
    }

    static synchronized void put(Context c, JSONObject o) {
        c.getSharedPreferences("pomo_timer", Context.MODE_PRIVATE).edit().putString("s", o.toString()).apply();
    }

    static void set(JSONObject o, String k, Object v) {
        try {
            o.put(k, v);
        } catch (Exception e) {
            // ignore
        }
    }

    static void bump(JSONObject o) {
        set(o, "seq", o.optLong("seq", 0L) + 1L);
    }

    static JSONObject fresh() {
        JSONObject o = new JSONObject();
        set(o, "seq", 0L);
        set(o, "ph", "idle");
        set(o, "run", false);
        set(o, "up", false);
        set(o, "end", 0L);
        set(o, "rem", 0L);
        set(o, "tot", 0L);
        set(o, "fs", 0L);
        set(o, "fe", 0L);
        set(o, "mode", "casual");
        set(o, "label", "Ready");
        set(o, "task", "");
        set(o, "tid", "");
        set(o, "brk", 5);
        set(o, "sel", 0);
        set(o, "flow", true);
        set(o, "pm", "pro");
        set(o, "reason", "");
        set(o, "ul", false);
        set(o, "wtot", 0L);
        try {
            set(o, "pre", new JSONArray("[[25,5],[50,10],[35,7]]"));
        } catch (Exception e) {
            // ignore
        }
        return o;
    }

    /** Builds a new state from what the web app sent. Keeps the native change counter. */
    static JSONObject fromJs(JSONObject d, JSONObject cur) {
        JSONObject n = fresh();
        set(n, "seq", cur.optLong("seq", 0L));
        set(n, "ph", d.optString("ph", "idle"));
        set(n, "run", d.optBoolean("run", false));
        set(n, "up", d.optBoolean("up", false));
        set(n, "end", d.optLong("end", 0L));
        set(n, "rem", d.optLong("rem", 0L));
        set(n, "tot", d.optLong("tot", 0L));
        set(n, "fs", d.optLong("fs", 0L));
        set(n, "fe", d.optLong("fe", 0L));
        set(n, "mode", d.optString("mode", "casual"));
        set(n, "label", d.optString("label", ""));
        set(n, "task", d.optString("task", ""));
        set(n, "tid", d.optString("tid", ""));
        set(n, "brk", Math.max(1, d.optInt("brk", 5)));
        set(n, "sel", d.optInt("sel", 0));
        set(n, "flow", d.optBoolean("flow", true));
        set(n, "pm", d.optString("pm", "pro"));
        JSONArray pre = d.optJSONArray("pre");
        if (pre != null && pre.length() > 0) set(n, "pre", pre);
        return n;
    }

    static void toIdle(JSONObject o, String reason) {
        set(o, "ph", "idle");
        set(o, "run", false);
        set(o, "up", false);
        set(o, "end", 0L);
        set(o, "rem", 0L);
        set(o, "reason", reason);
        bump(o);
    }

    /** Moves a timer that ran out while the app was closed on to its next step. */
    static boolean reconcile(JSONObject o) {
        long now = System.currentTimeMillis();
        boolean changed = false;
        String ph = o.optString("ph", "idle");
        boolean timed = o.optBoolean("run", false) && !o.optBoolean("up", false);
        if (ph.equals("work") && timed && now >= o.optLong("end", 0L)) {
            long we = o.optLong("end", 0L);
            set(o, "wtot", o.optLong("tot", 0L));
            set(o, "ul", true);
            set(o, "ph", "wait");
            set(o, "end", we + 60000L);
            set(o, "tot", 60000L);
            set(o, "reason", "end");
            bump(o);
            changed = true;
            ph = "wait";
        }
        if (ph.equals("wait") && timed && now >= o.optLong("end", 0L)) {
            toIdle(o, "missed");
            changed = true;
        } else if (ph.equals("break") && timed && now >= o.optLong("end", 0L)) {
            toIdle(o, "end");
            changed = true;
        }
        return changed;
    }

    /** Runs a button press from the notification or the widget. Returns true if the state changed. */
    static boolean command(JSONObject o, String a, int idx) {
        long now = System.currentTimeMillis();
        String ph = o.optString("ph", "idle");
        boolean run = o.optBoolean("run", false);
        boolean up = o.optBoolean("up", false);

        if (a.equals(A_TOGGLE)) {
            if (!ph.equals("work") && !ph.equals("break")) return false;
            if (run) {
                if (up) {
                    set(o, "fe", now - o.optLong("fs", now));
                } else {
                    set(o, "rem", Math.max(0L, o.optLong("end", now) - now));
                }
                set(o, "run", false);
                set(o, "reason", "pause");
            } else {
                if (up) {
                    set(o, "fs", now - o.optLong("fe", 0L));
                } else {
                    set(o, "end", now + o.optLong("rem", 0L));
                }
                set(o, "run", true);
                set(o, "reason", "resume");
            }
            bump(o);
            return true;
        }

        if (a.equals(A_RESET)) {
            if (ph.equals("idle")) return false;
            if (run && (ph.equals("work") || ph.equals("break"))) {
                if (up) {
                    set(o, "fe", now - o.optLong("fs", now));
                } else {
                    set(o, "rem", Math.max(0L, o.optLong("end", now) - now));
                }
            }
            set(o, "run", false);
            set(o, "ph", "idle");
            set(o, "reason", "reset");
            bump(o);
            return true;
        }

        if (a.equals(A_START)) {
            if (!ph.equals("idle")) return false;
            JSONArray pre = o.optJSONArray("pre");
            JSONArray p = pre == null ? null : pre.optJSONArray(idx);
            int w = p == null ? 25 : p.optInt(0, 25);
            int b = p == null ? 5 : p.optInt(1, 5);
            long tot = Math.max(1, w) * 60000L;
            set(o, "ph", "work");
            set(o, "run", true);
            set(o, "up", false);
            set(o, "tot", tot);
            set(o, "end", now + tot);
            set(o, "rem", tot);
            set(o, "brk", Math.max(1, b));
            set(o, "sel", idx);
            set(o, "mode", o.optString("pm", "pro"));
            set(o, "label", "Focus");
            set(o, "ul", false);
            set(o, "reason", "start");
            bump(o);
            return true;
        }

        if (a.equals(A_FLOW)) {
            if (!ph.equals("idle")) return false;
            set(o, "ph", "work");
            set(o, "run", true);
            set(o, "up", true);
            set(o, "fs", now);
            set(o, "fe", 0L);
            set(o, "tot", 1L);
            set(o, "end", 0L);
            set(o, "mode", "flow");
            set(o, "label", "Focus");
            set(o, "ul", false);
            set(o, "reason", "startflow");
            bump(o);
            return true;
        }

        if (a.equals(A_BREAK)) {
            if (!ph.equals("wait")) return false;
            long tot = Math.max(1, o.optInt("brk", 5)) * 60000L;
            set(o, "ph", "break");
            set(o, "run", true);
            set(o, "up", false);
            set(o, "tot", tot);
            set(o, "end", now + tot);
            set(o, "rem", tot);
            set(o, "label", "Break");
            set(o, "reason", "breakstart");
            bump(o);
            return true;
        }

        if (a.equals(A_SKIP)) {
            if (!ph.equals("wait")) return false;
            toIdle(o, "skip");
            return true;
        }

        return false;
    }
}

package __APP_ID__;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import org.json.JSONObject;

/** Handles the notification buttons, the widget buttons and the end-of-timer alarm. */
public class PomoActionReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent in) {
        String a = in == null ? null : in.getAction();
        if (a == null) return;
        JSONObject o = PomoStore.get(c);
        boolean changed = PomoStore.reconcile(o);
        boolean isEnd = a.equals(PomoStore.A_END);
        if (!isEnd) {
            if (PomoStore.command(o, a, in.getIntExtra("i", 0))) changed = true;
            PomoUi.cancelAlert(c);
        }
        if (changed) PomoStore.put(c, o);
        PomoUi.apply(c, o);
        if (isEnd && changed && !PomoStore.foreground) {
            try {
                PomoUi.alert(c, o);
            } catch (Exception e) {
                // ignore
            }
        }
    }
}

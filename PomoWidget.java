package __APP_ID__;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import org.json.JSONObject;

public class PomoWidget extends AppWidgetProvider {
    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        JSONObject o = PomoStore.get(context);
        if (PomoStore.reconcile(o)) PomoStore.put(context, o);
        try {
            for (int id : appWidgetIds) {
                appWidgetManager.updateAppWidget(id, PomoUi.widgetViews(context, o));
            }
        } catch (Exception e) {
            // ignore
        }
        try {
            PomoUi.alarm(context, o);
        } catch (Exception e) {
            // ignore
        }
    }
}

package ph.juantools.widget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.RemoteViews;
import java.util.ArrayList;
import java.util.Collections;
import java.util.GregorianCalendar;
import java.util.List;
import java.util.TimeZone;
import org.json.JSONArray;
import org.json.JSONObject;

public class JuanWidget extends AppWidgetProvider {
    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        for (int id : ids) manager.updateAppWidget(id, views(context));
    }

    static void refresh(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        for (int id : manager.getAppWidgetIds(new ComponentName(context, JuanWidget.class))) {
            manager.updateAppWidget(id, views(context));
        }
    }

    private static RemoteViews views(Context context) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget);
        String deadlines = "No deadlines", tasks = "Tap \"Update widget\" in JuanTools", goals = "";
        String saved = context.getSharedPreferences("widget", Context.MODE_PRIVATE).getString("data", null);
        if (saved != null) {
            try {
                JSONObject data = new JSONObject(saved);
                deadlines = deadlines(data.optJSONArray("d"));
                JSONArray list = data.optJSONArray("t");
                StringBuilder text = new StringBuilder();
                for (int i = 0; list != null && i < Math.min(3, list.length()); i++) {
                    if (i > 0) text.append('\n');
                    text.append("\u2022 ").append(list.getString(i));
                }
                tasks = text.length() > 0 ? text.toString() : "All tasks done";
                JSONArray goal = data.optJSONArray("g");
                if (goal != null && goal.optInt(1) > 0) goals = "Goals " + goal.optInt(0) + "/" + goal.optInt(1);
            } catch (Exception ignored) { }
        }
        views.setTextViewText(R.id.deadlines, deadlines);
        views.setTextViewText(R.id.tasks, tasks);
        views.setTextViewText(R.id.goals, goals);
        Intent open = new Intent(Intent.ACTION_VIEW, Uri.parse(UpdateActivity.SITE));
        views.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(context, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        return views;
    }

    /** The two nearest deadlines. Days are counted again on every refresh. */
    static String deadlines(JSONArray list) {
        if (list == null) return "No deadlines";
        GregorianCalendar now = new GregorianCalendar();
        long today = day(now.get(GregorianCalendar.YEAR), now.get(GregorianCalendar.MONTH) + 1, now.get(GregorianCalendar.DAY_OF_MONTH));
        List<String[]> upcoming = new ArrayList<>();
        for (int i = 0; i < list.length(); i++) {
            try {
                JSONArray item = list.getJSONArray(i);
                String[] date = item.getString(1).split("-");
                long left = day(Integer.parseInt(date[0]), Integer.parseInt(date[1]), Integer.parseInt(date[2])) - today;
                if (left >= 0) upcoming.add(new String[] { String.format("%08d", left), item.getString(0) });
            } catch (Exception ignored) { }
        }
        Collections.sort(upcoming, (a, b) -> a[0].compareTo(b[0]));
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < Math.min(2, upcoming.size()); i++) {
            int left = Integer.parseInt(upcoming.get(i)[0]);
            if (i > 0) text.append('\n');
            text.append(left == 0 ? "Today" : left == 1 ? "Tomorrow" : left + " days").append(" \u00b7 ").append(upcoming.get(i)[1]);
        }
        return text.length() > 0 ? text.toString() : "No deadlines";
    }

    private static long day(int year, int month, int date) {
        GregorianCalendar c = new GregorianCalendar(TimeZone.getTimeZone("UTC"));
        c.clear();
        c.set(year, month - 1, date);
        return c.getTimeInMillis() / 86400000L;
    }
}

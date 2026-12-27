package ph.juantools.widget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.view.View;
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
        String deadlines = "No deadlines", goals = "Goals 0/0";
        String[] tasks = { "Tap \"Add to widget\" in JuanTools", "", "" };
        JSONObject data = data(context);
        if (data != null) {
            deadlines = deadlines(data.optJSONArray("d"));
            JSONArray list = data.optJSONArray("t");
            for (int i = 0; i < 3; i++) {
                String text = list == null ? "" : list.optString(i, "");
                tasks[i] = text.isEmpty() ? "" : "\u25CB  " + text;
            }
            if (tasks[0].isEmpty()) tasks[0] = "All tasks done";
            JSONArray goal = data.optJSONArray("g");
            if (goal != null) goals = "Goals " + goal.optInt(0) + "/" + goal.optInt(1);
        }
        String[] due = deadlines.split("\n", 2);
        line(views, R.id.d1, due[0]);
        line(views, R.id.d2, due.length > 1 ? due[1] : "");
        int[] ids = { R.id.t1, R.id.t2, R.id.t3 };
        for (int i = 0; i < 3; i++) line(views, ids[i], tasks[i]);
        views.setTextViewText(R.id.goals, goals);
        views.setOnClickPendingIntent(R.id.root, open(context));
        return views;
    }

    static void line(RemoteViews views, int id, String text) {
        views.setTextViewText(id, text);
        views.setViewVisibility(id, text.isEmpty() ? View.GONE : View.VISIBLE);
    }

    static JSONObject data(Context context) {
        String saved = context.getSharedPreferences("widget", Context.MODE_PRIVATE).getString("data", null);
        if (saved == null) return null;
        try { return new JSONObject(saved); } catch (Exception e) { return null; }
    }

    static PendingIntent open(Context context) {
        Intent open = new Intent(Intent.ACTION_VIEW, Uri.parse(UpdateActivity.SITE));
        return PendingIntent.getActivity(context, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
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

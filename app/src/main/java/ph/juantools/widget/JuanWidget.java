package ph.juantools.widget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.graphics.Typeface;
import android.text.SpannableString;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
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
        for (int id : ids) manager.updateAppWidget(id, views(context, height(manager, id)));
    }

    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager manager, int id, Bundle options) {
        manager.updateAppWidget(id, views(context, height(manager, id)));
    }

    /** Height of the widget on the home screen in dp (portrait). */
    static int height(AppWidgetManager manager, int id) {
        int h = manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT);
        return h > 0 ? h : 300;

    }

    static void refresh(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        for (int id : manager.getAppWidgetIds(new ComponentName(context, JuanWidget.class))) {
            manager.updateAppWidget(id, views(context, height(manager, id)));
        }
    }

    private static RemoteViews views(Context context, int height) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget);
        String deadlines = "No deadlines", goals = "Goals 0/0";
        List<String> tasks = new ArrayList<>();
        JSONObject data = data(context);
        if (data != null) {
            deadlines = deadlines(data.optJSONArray("d"));
            JSONArray list = data.optJSONArray("t");
            for (int i = 0; list != null && i < Math.min(6, list.length()); i++) tasks.add(list.optString(i));
            if (tasks.isEmpty()) tasks.add("All tasks done");
            JSONArray goal = data.optJSONArray("g");
            if (goal != null) goals = "Goals " + goal.optInt(0) + "/" + goal.optInt(1);
        } else {
            tasks.add("Tap \"Add to widget\" in JuanTools");
        }
        // Show only what fits. Rough heights in dp: header and labels 90, deadline 36, task 24.
        String[] due = deadlines.split("\n");
        int room = height - 100;
        int dueCount = Math.max(1, Math.min(due.length, room / 40));
        room -= dueCount * 40;
        int taskCount = Math.max(0, Math.min(tasks.size(), room / 26));
        int[] dueIds = { R.id.d1, R.id.d2, R.id.d3, R.id.d4 };
        for (int i = 0; i < dueIds.length; i++) line(views, dueIds[i], i < dueCount ? styleDue(due[i]) : "");
        int[] taskIds = { R.id.t1, R.id.t2, R.id.t3, R.id.t4, R.id.t5, R.id.t6 };
        for (int i = 0; i < taskIds.length; i++) line(views, taskIds[i], i < taskCount ? tasks.get(i) : "");
        views.setViewVisibility(R.id.tasks_label, taskCount > 0 ? View.VISIBLE : View.GONE);
        views.setTextViewText(R.id.goals, goals);
        views.setTextViewText(R.id.head_title, title(context));
        views.setOnClickPendingIntent(R.id.card_box, open(context));
        return views;
    }

    static void line(RemoteViews views, int id, CharSequence text) {
        views.setTextViewText(id, text);
        views.setViewVisibility(id, text.length() == 0 ? View.GONE : View.VISIBLE);
    }

    /** "Juan" in ink, "Tools" in the brand colour. */
    static CharSequence title(Context context) {
        SpannableString title = new SpannableString("JuanTools");
        title.setSpan(new ForegroundColorSpan(context.getColor(R.color.brand)), 4, 9, 0);
        return title;
    }

    /** "3 days · Name" becomes a big 3, a small "days" and a bold name. */
    static CharSequence styleDue(String line) {
        String[] part = line.split(" \u00b7 ", 2);
        if (part.length < 2) return line;
        boolean counted = part[0].endsWith(" days");
        String when = counted ? part[0].substring(0, part[0].length() - 5) : part[0];
        String unit = counted ? " days" : "";
        SpannableString text = new SpannableString(when + unit + "    " + part[1]);
        text.setSpan(new StyleSpan(Typeface.BOLD), 0, when.length(), 0);
        if (counted) {
            text.setSpan(new RelativeSizeSpan(1.3f), 0, when.length(), 0);
            text.setSpan(new RelativeSizeSpan(0.8f), when.length(), when.length() + unit.length(), 0);
        }
        text.setSpan(new StyleSpan(Typeface.BOLD), text.length() - part[1].length(), text.length(), 0);
        return text;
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
        for (int i = 0; i < Math.min(4, upcoming.size()); i++) {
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

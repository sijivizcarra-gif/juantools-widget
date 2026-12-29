package ph.juantools.widget;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.style.ForegroundColorSpan;
import android.view.View;
import android.widget.RemoteViews;
import java.util.ArrayList;
import java.util.Collections;
import java.util.GregorianCalendar;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** Deadlines, tasks and goals. Scrolls when they don't fit. */
public class JuanWidget extends AppWidgetProvider {
    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        for (int id : ids) update(context, manager, id);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager manager, int id, Bundle options) {
        update(context, manager, id);
    }

    static void refresh(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        for (int id : manager.getAppWidgetIds(new ComponentName(context, JuanWidget.class))) update(context, manager, id);
    }

    private static void update(Context context, AppWidgetManager manager, int id) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget);
        JSONObject data = data(context);
        JSONArray goal = data == null ? null : data.optJSONArray("g");
        views.setTextViewText(R.id.goals, goal == null ? "Goals 0/0" : "Goals " + goal.optInt(0) + "/" + goal.optInt(1));
        views.setTextViewText(R.id.head_title, title(context));
        views.setOnClickPendingIntent(R.id.card_box, open(context));
        // Hanggang 2 deadline ang nakapirmi; kapag higit, may sariling scroll.
        List<Row> due = dueRows(context);
        boolean many = due.size() > 2;
        views.removeAllViews(R.id.body);
        if (!many) for (Row row : due) views.addView(R.id.body, row.views);
        views.setViewVisibility(R.id.due_list, many ? View.VISIBLE : View.GONE);
        views.setViewVisibility(R.id.more, many ? View.VISIBLE : View.GONE);
        if (many) {
            adapter(context, views, id, R.id.due_list, "due");
            views.setTextViewText(R.id.more, "I-scroll para sa " + (due.size() - 2) + " pa \u2195");
        }
        JSONArray tasks = data == null ? null : data.optJSONArray("t");
        int count = tasks == null ? 0 : tasks.length();
        views.setTextViewText(R.id.tasks_label, count > 5 ? "TASKS \u00b7 " + count : "TASKS");
        list(context, views, id, "tasks");
        manager.updateAppWidget(id, views);
        schedule(context);
        manager.notifyAppWidgetViewDataChanged(id, R.id.list);
        if (many) manager.notifyAppWidgetViewDataChanged(id, R.id.due_list);
    }

    /** Gigisingin ang widget kapag nagbago ang bilang ng oras. Hindi ginigising ang naka-sleep na phone. */
    static void schedule(Context context) {
        JSONObject data = data(context);
        JSONArray list = data == null ? null : data.optJSONArray("d");
        long now = System.currentTimeMillis(), next = Long.MAX_VALUE;
        for (int i = 0; list != null && i < list.length(); i++) {
            long left = due(list.optJSONArray(i)) - now;
            // Kada minuto sa huling oras, kada oras kapag mas malayo pa.
            if (left > 0) next = Math.min(next, now + (left - 1) % (left > 3600000L ? 3600000L : 60000L) + 500);
        }
        if (next == Long.MAX_VALUE) return;
        int[] ids = AppWidgetManager.getInstance(context).getAppWidgetIds(new ComponentName(context, JuanWidget.class));
        Intent update = new Intent(context, JuanWidget.class).setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids);
        AlarmManager alarms = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        PendingIntent tick = PendingIntent.getBroadcast(context, 2, update,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        // Exact para hindi ma-late ang minuto. RTC: hindi ginigising ang phone.
        if (Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()) alarms.setExact(AlarmManager.RTC, next, tick);
        else alarms.set(AlarmManager.RTC, next, tick);
    }

    /** Oras ng deadline sa millis. Kapag walang oras, katapusan ng araw. 0 kapag sira. */
    static long due(JSONArray item) {
        try {
            String[] date = item.getString(1).split("-");
            String time = item.optString(2);
            String[] at = (time.isEmpty() ? "23:59" : time).split(":");
            return new GregorianCalendar(Integer.parseInt(date[0]), Integer.parseInt(date[1]) - 1, Integer.parseInt(date[2]),
                    Integer.parseInt(at[0]), Integer.parseInt(at[1])).getTimeInMillis();
        } catch (Exception e) {
            return 0;
        }
    }

    /** One line of the widget and its rough height in dp. */
    static final class Row {
        final RemoteViews views;
        final int height;
        Row(RemoteViews views, int height) { this.views = views; this.height = height; }
    }

    /** A text row. Its height follows the phone's font size. */
    static Row row(Context context, int layout, CharSequence text, int background, int height) {
        RemoteViews views = new RemoteViews(context.getPackageName(), layout);
        views.setTextViewText(R.id.text, text);
        if (background != 0) views.setInt(R.id.text, "setBackgroundResource", background);
        views.setOnClickFillInIntent(R.id.item, new Intent());
        float scale = Math.max(1f, context.getResources().getConfiguration().fontScale);
        return new Row(views, Math.round(height * scale));
    }

    /** Pangalan sa kaliwa, natitirang oras sa kanan. Pula ang pinakamalapit. */
    static List<Row> dueRows(Context context) {
        List<Row> rows = new ArrayList<>();
        JSONObject data = data(context);
        String[] due = deadlines(data == null ? null : data.optJSONArray("d")).split("\n");
        for (int i = 0; i < due.length; i++) {
            String[] part = due[i].split(" \u00b7 ", 2);
            boolean real = part.length == 2;
            Row row = row(context, R.layout.item_due, real ? part[1] : due[i], 0, 46);
            row.views.setTextViewText(R.id.time, real ? part[0] : "");
            row.views.setTextColor(R.id.time, context.getColor(i == 0 ? R.color.due_red : R.color.due_amber));
            row.views.setInt(R.id.card, "setBackgroundResource", i == 0 ? R.drawable.chip_pink : R.drawable.chip_cream);
            rows.add(row);
        }
        return rows;
    }

    static List<Row> rows(Context context) {
        List<Row> rows = new ArrayList<>();
        JSONObject data = data(context);
        JSONArray tasks = data == null ? null : data.optJSONArray("t");
        if (data == null) rows.add(row(context, R.layout.item_todo, "Tap \"Add to widget\" in JuanTools", 0, 24));
        else if (tasks == null || tasks.length() == 0) rows.add(row(context, R.layout.item_todo, "All tasks done", 0, 24));
        else for (int i = 0; i < tasks.length(); i++) rows.add(row(context, R.layout.item_todo, tasks.optString(i), 0, 24));
        return rows;
    }

    /** Fills the ListView through ListService; a tap on a row opens JuanTools. */
    static void list(Context context, RemoteViews views, int id, String kind) {
        adapter(context, views, id, R.id.list, kind);
    }

    static void adapter(Context context, RemoteViews views, int id, int view, String kind) {
        Intent service = new Intent(context, ListService.class)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                .putExtra("kind", kind);
        service.setData(Uri.parse(service.toUri(Intent.URI_INTENT_SCHEME)));
        views.setRemoteAdapter(view, service);
        Intent tap = new Intent(context, UpdateActivity.class).setAction(UpdateActivity.OPEN);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
        views.setPendingIntentTemplate(view, PendingIntent.getActivity(context, 1, tap, flags));
    }

    /** Height of the widget on the home screen in dp. */
    static int height(Context context, AppWidgetManager manager, int id) {
        boolean wide = context.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        int h = manager.getAppWidgetOptions(id).getInt(wide
                ? AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT : AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT);
        return h > 0 ? h : 250;
    }

    /** "Juan" in ink, "Tools" in the brand colour. */
    static CharSequence title(Context context) {
        SpannableString title = new SpannableString("JuanTools");
        title.setSpan(new ForegroundColorSpan(context.getColor(R.color.brand)), 4, 9, 0);
        return title;
    }

    /** "2 days 5 hrs", "13 hrs" or "3 days". */
    static String left(long hours) {
        long days = hours / 24, rest = hours % 24;
        String d = days + (days == 1 ? " day" : " days"), h = rest + (rest == 1 ? " hr" : " hrs");
        if (days == 0) return h;
        return rest == 0 ? d : d + " " + h;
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

    /** The nearest deadlines. Hours are counted again on every refresh. */
    static String deadlines(JSONArray list) {
        if (list == null) return "No deadlines";
        long now = System.currentTimeMillis();
        List<Object[]> upcoming = new ArrayList<>();
        for (int i = 0; i < list.length(); i++) {
            JSONArray item = list.optJSONArray(i);
            if (item == null) continue;
            long left = due(item) - now;
            if (left > 0) upcoming.add(new Object[] { left, item.optString(0) });
        }
        Collections.sort(upcoming, (a, b) -> Long.compare((Long) a[0], (Long) b[0]));
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < Math.min(30, upcoming.size()); i++) {
            long ms = (Long) upcoming.get(i)[0];
            long mins = (ms + 59999L) / 60000L;
            String time = mins < 60 ? mins + (mins == 1 ? " min" : " mins") : left((ms + 3599999L) / 3600000L);
            if (i > 0) text.append('\n');
            text.append(time).append(" \u00b7 ").append(upcoming.get(i)[1]);
        }
        return text.length() > 0 ? text.toString() : "No deadlines";
    }
}

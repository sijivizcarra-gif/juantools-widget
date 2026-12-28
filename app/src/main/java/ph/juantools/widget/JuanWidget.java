package ph.juantools.widget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.widget.RemoteViews;
import java.util.ArrayList;
import java.util.Collections;
import java.util.GregorianCalendar;
import java.util.List;
import java.util.TimeZone;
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
        List<Row> rows = rows(context);
        int need = 72; // header and bottom padding
        for (Row row : rows) need += row.height;
        boolean scroll = need > height(context, manager, id);
        RemoteViews views = new RemoteViews(context.getPackageName(), scroll ? R.layout.widget_scroll : R.layout.widget);
        JSONObject data = data(context);
        JSONArray goal = data == null ? null : data.optJSONArray("g");
        views.setTextViewText(R.id.goals, goal == null ? "Goals 0/0" : "Goals " + goal.optInt(0) + "/" + goal.optInt(1));
        views.setTextViewText(R.id.head_title, title(context));
        views.setOnClickPendingIntent(R.id.card_box, open(context));
        if (scroll) {
            list(context, views, id, "tasks");
        } else {
            views.removeAllViews(R.id.body);
            for (Row row : rows) views.addView(R.id.body, row.views);
        }
        manager.updateAppWidget(id, views);
        if (scroll) manager.notifyAppWidgetViewDataChanged(id, R.id.list);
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

    static List<Row> rows(Context context) {
        List<Row> rows = new ArrayList<>();
        JSONObject data = data(context);
        rows.add(row(context, R.layout.item_label, "DEADLINES", 0, 24));
        int[] chips = { R.drawable.chip_pink, R.drawable.chip_cream, R.drawable.chip_mint, R.drawable.chip_lilac };
        String[] due = deadlines(data == null ? null : data.optJSONArray("d")).split("\n");
        for (int i = 0; i < due.length; i++) rows.add(row(context, R.layout.item_chip, styleDue(due[i]), chips[i % 4], 38));
        rows.add(row(context, R.layout.item_label, "TASKS", 0, 24));
        JSONArray tasks = data == null ? null : data.optJSONArray("t");
        if (data == null) rows.add(row(context, R.layout.item_task, "Tap \"Add to widget\" in JuanTools", 0, 24));
        else if (tasks == null || tasks.length() == 0) rows.add(row(context, R.layout.item_task, "All tasks done", 0, 24));
        else for (int i = 0; i < tasks.length(); i++) rows.add(row(context, R.layout.item_task, tasks.optString(i), 0, 24));
        return rows;
    }

    /** Fills the ListView through ListService; a tap on a row opens JuanTools. */
    static void list(Context context, RemoteViews views, int id, String kind) {
        Intent service = new Intent(context, ListService.class)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                .putExtra("kind", kind);
        service.setData(Uri.parse(service.toUri(Intent.URI_INTENT_SCHEME)));
        views.setRemoteAdapter(R.id.list, service);
        Intent tap = new Intent(context, UpdateActivity.class).setAction(UpdateActivity.OPEN);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
        views.setPendingIntentTemplate(R.id.list, PendingIntent.getActivity(context, 1, tap, flags));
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

    /** The nearest deadlines. Days are counted again on every refresh. */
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
                if (left >= 0) upcoming.add(new String[] { String.format(java.util.Locale.US, "%08d", left), item.getString(0) });
            } catch (Exception ignored) { }
        }
        Collections.sort(upcoming, (a, b) -> a[0].compareTo(b[0]));
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < Math.min(30, upcoming.size()); i++) {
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

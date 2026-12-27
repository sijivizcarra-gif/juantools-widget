package ph.juantools.widget;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.os.Bundle;
import android.graphics.Typeface;
import android.text.SpannableString;
import android.text.style.StyleSpan;
import android.view.View;
import android.widget.RemoteViews;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.GregorianCalendar;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;

/** This month, with a dot on days that have a deadline or a note. */
public class CalendarWidget extends AppWidgetProvider {
    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        for (int id : ids) manager.updateAppWidget(id, views(context, JuanWidget.height(manager, id)));
    }

    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager manager, int id, Bundle options) {
        manager.updateAppWidget(id, views(context, JuanWidget.height(manager, id)));
    }

    static void refresh(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        for (int id : manager.getAppWidgetIds(new ComponentName(context, CalendarWidget.class))) {
            manager.updateAppWidget(id, views(context, JuanWidget.height(manager, id)));
        }
    }

    private static RemoteViews views(Context context, int height) {
        String pack = context.getPackageName();
        Calendar mo = new GregorianCalendar();
        mo.set(Calendar.DAY_OF_MONTH, 1);
        boolean small = height < 90 + (mo.get(Calendar.DAY_OF_WEEK) - 1 + mo.getActualMaximum(Calendar.DAY_OF_MONTH) + 6) / 7 * 34;
        RemoteViews views = new RemoteViews(pack, small ? R.layout.widget_cal_small : R.layout.widget_cal);
        JSONObject data = JuanWidget.data(context);
        JSONObject notes = data == null ? null : data.optJSONObject("c");
        JSONArray deadlines = data == null ? null : data.optJSONArray("d");
        Set<String> due = new HashSet<>();
        for (int i = 0; deadlines != null && i < deadlines.length(); i++) {
            JSONArray item = deadlines.optJSONArray(i);
            if (item != null) due.add(item.optString(1));
        }

        Calendar now = new GregorianCalendar();
        int year = now.get(Calendar.YEAR), month = now.get(Calendar.MONTH), today = now.get(Calendar.DAY_OF_MONTH);
        views.setTextViewText(R.id.head_title, JuanWidget.title(context));
        views.setTextViewText(R.id.month, now.getDisplayName(Calendar.MONTH, Calendar.LONG, Locale.US) + " " + year);
        Calendar first = new GregorianCalendar(year, month, 1);
        int blank = first.get(Calendar.DAY_OF_WEEK) - 1;
        int days = first.getActualMaximum(Calendar.DAY_OF_MONTH);

        views.removeAllViews(R.id.grid);
        for (int start = 0; start < blank + days; start += 7) {
            RemoteViews row = new RemoteViews(pack, small ? R.layout.cal_row_small : R.layout.cal_row);
            for (int i = start; i < start + 7; i++) {
                RemoteViews cell = new RemoteViews(pack, R.layout.cal_cell);
                int day = i - blank + 1;
                String key = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, day);
                boolean real = day >= 1 && day <= days;
                cell.setTextViewText(R.id.num, real ? String.valueOf(day) : "");
                if (real && day == today) {
                    cell.setInt(R.id.cell, "setBackgroundResource", R.drawable.today);
                    cell.setTextColor(R.id.num, context.getColor(R.color.card));
                }
                int dot = 0;
                if (real && due.contains(key)) dot = context.getColor(R.color.due);
                else if (real && notes != null && notes.has(key)) dot = context.getColor(R.color.brand);
                if (real && day == today && dot != 0) dot = context.getColor(R.color.card);
                cell.setTextColor(R.id.dot, dot);
                row.addView(R.id.row, cell);
            }
            views.addView(R.id.grid, row);
        }

        String todayKey = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, today);
        List<String> upcoming = new ArrayList<>();
        if (notes != null) {
            for (Iterator<String> keys = notes.keys(); keys.hasNext(); ) {
                String key = keys.next();
                if (key.compareTo(todayKey) >= 0) upcoming.add(key);
            }
        }
        Collections.sort(upcoming);
        CharSequence[] lines = { "No upcoming notes", "", "", "" };
        for (int i = 0; i < Math.min(4, upcoming.size()); i++) {
            String[] date = upcoming.get(i).split("-");
            try {
                Calendar c = new GregorianCalendar(Integer.parseInt(date[0]), Integer.parseInt(date[1]) - 1, Integer.parseInt(date[2]));
                String when = c.getDisplayName(Calendar.MONTH, Calendar.SHORT, Locale.US) + " " + c.get(Calendar.DAY_OF_MONTH);
                SpannableString line = new SpannableString(when + "   " + notes.optString(upcoming.get(i)).replace('\n', ' '));
                line.setSpan(new StyleSpan(Typeface.BOLD), 0, when.length(), 0);
                lines[i] = line;
            } catch (Exception ignored) { }
        }
        // Header, weekdays and label take about 90dp, each week 34dp, each note 34dp.
        int room = height - 90 - (blank + days + 6) / 7 * 34;
        int count = Math.max(0, Math.min(4, room / 34));
        int[] ids = { R.id.n1, R.id.n2, R.id.n3, R.id.n4 };
        for (int i = 0; i < ids.length; i++) JuanWidget.line(views, ids[i], i < count ? lines[i] : "");
        views.setViewVisibility(R.id.notes_label, count > 0 ? View.VISIBLE : View.GONE);
        views.setOnClickPendingIntent(R.id.card_box, JuanWidget.open(context));
        return views;
    }
}

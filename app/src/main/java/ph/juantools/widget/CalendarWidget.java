package ph.juantools.widget;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.style.StyleSpan;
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

/** This month and its notes. Big: only the notes scroll. Small: dates and notes scroll together. */
public class CalendarWidget extends AppWidgetProvider {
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
        for (int id : manager.getAppWidgetIds(new ComponentName(context, CalendarWidget.class))) update(context, manager, id);
    }

    private static void update(Context context, AppWidgetManager manager, int id) {
        List<JuanWidget.Row> weeks = weeks(context);
        List<JuanWidget.Row> notes = notes(context);
        int top = 92; // header, weekdays and bottom padding
        for (JuanWidget.Row row : weeks) top += row.height;
        int all = top;
        for (JuanWidget.Row row : notes) all += row.height;
        int height = JuanWidget.height(context, manager, id);
        boolean scroll = all > height;
        // Room for the whole month plus the label and one note.
        boolean monthFits = top + 58 <= height;

        RemoteViews views = new RemoteViews(context.getPackageName(), scroll ? R.layout.widget_cal_scroll : R.layout.widget_cal);
        Calendar now = new GregorianCalendar();
        views.setTextViewText(R.id.head_title, JuanWidget.title(context));
        views.setTextViewText(R.id.month, now.getDisplayName(Calendar.MONTH, Calendar.LONG, Locale.US) + " " + now.get(Calendar.YEAR));
        views.setOnClickPendingIntent(R.id.card_box, JuanWidget.open(context));
        views.removeAllViews(R.id.body);
        if (!scroll || monthFits) for (JuanWidget.Row row : weeks) views.addView(R.id.body, row.views);
        if (!scroll) for (JuanWidget.Row row : notes) views.addView(R.id.body, row.views);
        else JuanWidget.list(context, views, id, monthFits ? "notes" : "month");
        manager.updateAppWidget(id, views);
        if (scroll) manager.notifyAppWidgetViewDataChanged(id, R.id.list);
    }

    static List<JuanWidget.Row> weeks(Context context) {
        String pack = context.getPackageName();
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
        Calendar first = new GregorianCalendar(year, month, 1);
        int blank = first.get(Calendar.DAY_OF_WEEK) - 1;
        int days = first.getActualMaximum(Calendar.DAY_OF_MONTH);
        float scale = Math.max(1f, context.getResources().getConfiguration().fontScale);

        List<JuanWidget.Row> weeks = new ArrayList<>();
        for (int start = 0; start < blank + days; start += 7) {
            RemoteViews row = new RemoteViews(pack, R.layout.cal_row);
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
            row.setOnClickFillInIntent(R.id.row, new Intent());
            weeks.add(new JuanWidget.Row(row, Math.round(34 * scale)));
        }
        return weeks;
    }

    static List<JuanWidget.Row> notes(Context context) {
        JSONObject data = JuanWidget.data(context);
        JSONObject notes = data == null ? null : data.optJSONObject("c");
        String today = String.format(Locale.US, "%1$tY-%1$tm-%1$td", new GregorianCalendar());
        List<String> upcoming = new ArrayList<>();
        if (notes != null) {
            for (Iterator<String> keys = notes.keys(); keys.hasNext(); ) {
                String key = keys.next();
                if (key.compareTo(today) >= 0) upcoming.add(key);
            }
        }
        Collections.sort(upcoming);

        List<JuanWidget.Row> rows = new ArrayList<>();
        rows.add(JuanWidget.row(context, R.layout.item_label, "NOTES", 0, 24));
        int[] chips = { R.drawable.chip_mint, R.drawable.chip_lilac, R.drawable.chip_cream, R.drawable.chip_pink };
        for (String key : upcoming) {
            String[] date = key.split("-");
            try {
                Calendar c = new GregorianCalendar(Integer.parseInt(date[0]), Integer.parseInt(date[1]) - 1, Integer.parseInt(date[2]));
                String when = c.getDisplayName(Calendar.MONTH, Calendar.SHORT, Locale.US) + " " + c.get(Calendar.DAY_OF_MONTH);
                SpannableString line = new SpannableString(when + "   " + notes.optString(key).replace('\n', ' '));
                line.setSpan(new StyleSpan(Typeface.BOLD), 0, when.length(), 0);
                rows.add(JuanWidget.row(context, R.layout.item_note, line, chips[(rows.size() - 1) % 4], 34));
            } catch (Exception ignored) { }
        }
        if (rows.size() == 1) rows.add(JuanWidget.row(context, R.layout.item_note, "No upcoming notes", chips[0], 34));
        return rows;
    }
}

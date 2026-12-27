package ph.juantools.widget;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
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
        for (int id : ids) manager.updateAppWidget(id, views(context));
    }

    static void refresh(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        for (int id : manager.getAppWidgetIds(new ComponentName(context, CalendarWidget.class))) {
            manager.updateAppWidget(id, views(context));
        }
    }

    private static RemoteViews views(Context context) {
        String pack = context.getPackageName();
        RemoteViews views = new RemoteViews(pack, R.layout.widget_cal);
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
        views.setTextViewText(R.id.month, now.getDisplayName(Calendar.MONTH, Calendar.LONG, Locale.US) + " " + year);
        Calendar first = new GregorianCalendar(year, month, 1);
        int blank = first.get(Calendar.DAY_OF_WEEK) - 1;
        int days = first.getActualMaximum(Calendar.DAY_OF_MONTH);

        views.removeAllViews(R.id.grid);
        for (int start = 0; start < blank + days; start += 7) {
            RemoteViews row = new RemoteViews(pack, R.layout.cal_row);
            for (int i = start; i < start + 7; i++) {
                RemoteViews cell = new RemoteViews(pack, R.layout.cal_cell);
                int day = i - blank + 1;
                String key = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, day);
                boolean real = day >= 1 && day <= days;
                cell.setTextViewText(R.id.num, real ? String.valueOf(day) : "");
                if (real && day == today) {
                    cell.setInt(R.id.num, "setBackgroundResource", R.drawable.today);
                    cell.setTextColor(R.id.num, context.getColor(R.color.card));
                }
                int dot = 0;
                if (real && due.contains(key)) dot = context.getColor(R.color.due);
                else if (real && notes != null && notes.has(key)) dot = context.getColor(R.color.brand);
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
        String[] lines = { "No upcoming notes", "" };
        for (int i = 0; i < Math.min(2, upcoming.size()); i++) {
            String[] date = upcoming.get(i).split("-");
            try {
                Calendar c = new GregorianCalendar(Integer.parseInt(date[0]), Integer.parseInt(date[1]) - 1, Integer.parseInt(date[2]));
                lines[i] = c.getDisplayName(Calendar.MONTH, Calendar.SHORT, Locale.US) + " " + c.get(Calendar.DAY_OF_MONTH)
                        + "  " + notes.optString(upcoming.get(i)).replace('\n', ' ');
            } catch (Exception ignored) { }
        }
        JuanWidget.line(views, R.id.n1, lines[0]);
        JuanWidget.line(views, R.id.n2, lines[1]);
        views.setOnClickPendingIntent(R.id.root, JuanWidget.open(context));
        return views;
    }
}

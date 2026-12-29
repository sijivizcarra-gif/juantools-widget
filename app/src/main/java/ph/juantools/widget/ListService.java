package ph.juantools.widget;

import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;
import java.util.ArrayList;
import java.util.List;

/** Gives the scrolling part of both widgets its rows. */
public class ListService extends RemoteViewsService {
    @Override
    public RemoteViewsFactory onGetViewFactory(Intent intent) {
        final Context context = getApplicationContext();
        final String kind = intent.getStringExtra("kind");
        return new RemoteViewsFactory() {
            private List<JuanWidget.Row> rows = new ArrayList<>();

            private void load() {
                List<JuanWidget.Row> next = new ArrayList<>();
                if ("tasks".equals(kind)) {
                    next.addAll(JuanWidget.rows(context));
                } else if ("due".equals(kind)) {
                    next.addAll(JuanWidget.dueRows(context));
                } else {
                    if ("month".equals(kind)) next.addAll(CalendarWidget.weeks(context));
                    next.addAll(CalendarWidget.notes(context));
                }
                rows = next;
            }

            @Override public void onCreate() { }
            @Override public void onDataSetChanged() { load(); }
            @Override public void onDestroy() { rows.clear(); }
            @Override public int getCount() { return rows.size(); }
            @Override public RemoteViews getViewAt(int i) { return i < rows.size() ? rows.get(i).views : null; }
            @Override public RemoteViews getLoadingView() { return null; }
            // label, chip, note, task and week rows
            @Override public int getViewTypeCount() { return 5; }
            @Override public long getItemId(int i) { return i; }
            @Override public boolean hasStableIds() { return false; }
        };
    }
}

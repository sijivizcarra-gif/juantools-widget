package ph.juantools.widget;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.Base64;
import android.widget.Toast;
import org.json.JSONObject;

/** Saves what the web app sends and closes again. Opened by hand, it opens JuanTools. */
public class UpdateActivity extends Activity {
    static final String OPEN = "ph.juantools.widget.OPEN";
    static final String SITE = "https://juantools.vercel.app";

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (OPEN.equals(getIntent().getAction())) { // a tap on a scrolling row
            try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(SITE))); } catch (Exception ignored) { }
            finish();
            return;
        }
        Uri uri = getIntent().getData();
        if (uri == null) {
            // Opened by hand: offer the widget right away if there is none yet.
            if (!pin(JuanWidget.class)) {
                Toast.makeText(this, R.string.how_to, Toast.LENGTH_LONG).show();
                try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(SITE))); } catch (Exception ignored) { }
            }
        } else {
            boolean saved = save(uri);
            String want = uri.getQueryParameter("pin");
            boolean asked = saved && want != null && pin("cal".equals(want) ? CalendarWidget.class : JuanWidget.class);
            if (!asked) Toast.makeText(this, saved ? R.string.updated : R.string.failed, Toast.LENGTH_SHORT).show();
        }
        finish();
    }

    /** Asks Android to show its "Add to home screen" popup. False if the widget is already there or it can't. */
    private boolean pin(Class<?> widget) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false;
        AppWidgetManager manager = AppWidgetManager.getInstance(this);
        ComponentName name = new ComponentName(this, widget);
        if (manager.getAppWidgetIds(name).length > 0 || !manager.isRequestPinAppWidgetSupported()) return false;
        return manager.requestPinAppWidget(name, null, null);
    }

    private boolean save(Uri uri) {
        try {
            String data = uri.getQueryParameter("d");
            if (data == null || data.length() > 16000) return false;
            String json = new String(Base64.decode(data, Base64.URL_SAFE), "UTF-8");
            new JSONObject(json); // only keep readable data
            getSharedPreferences("widget", MODE_PRIVATE).edit().putString("data", json).apply();
            JuanWidget.refresh(this);
            CalendarWidget.refresh(this);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}

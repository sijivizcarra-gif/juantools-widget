package ph.juantools.widget;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.Base64;
import android.widget.Toast;
import org.json.JSONObject;

/** Saves what the web app sends and closes again. Opened by hand, it opens JuanTools. */
public class UpdateActivity extends Activity {
    static final String SITE = "https://juantools.vercel.app";

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Uri uri = getIntent().getData();
        if (uri == null) {
            Toast.makeText(this, R.string.how_to, Toast.LENGTH_LONG).show();
            try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(SITE))); } catch (Exception ignored) { }
        } else {
            Toast.makeText(this, save(uri) ? R.string.updated : R.string.failed, Toast.LENGTH_SHORT).show();
        }
        finish();
    }

    private boolean save(Uri uri) {
        try {
            String data = uri.getQueryParameter("d");
            if (data == null || data.length() > 8000) return false;
            String json = new String(Base64.decode(data, Base64.URL_SAFE), "UTF-8");
            new JSONObject(json); // only keep readable data
            getSharedPreferences("widget", MODE_PRIVATE).edit().putString("data", json).apply();
            JuanWidget.refresh(this);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}

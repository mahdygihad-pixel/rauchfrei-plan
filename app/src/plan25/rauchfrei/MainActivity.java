package plan25.rauchfrei;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import java.time.LocalDateTime;
import java.util.Objects;

/** Zeigt die mitgelieferte index.html und gibt ihr Speicher und Wecker. */
public class MainActivity extends Activity {
    private WebView web;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Alarm.kanal(this);
        ueberSperre(getIntent());
        web = new WebView(this);
        web.setBackgroundColor(getColor(R.color.band));
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setAllowFileAccess(false); // die mitgelieferten Dateien gehen trotzdem
        web.addJavascriptInterface(new Bruecke(), "Android");
        web.setWebViewClient(new WebViewClient() {
            // Links (Packungsbeilage, Telefon) nie in der App öffnen, sondern im Browser oder Telefon.
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                String art = r.getUrl().getScheme();
                try {
                    if ("tel".equals(art)) startActivity(new Intent(Intent.ACTION_DIAL, r.getUrl()));
                    else if ("https".equals(art)) startActivity(new Intent(Intent.ACTION_VIEW, r.getUrl()));
                } catch (ActivityNotFoundException e) { /* kein passendes Programm vorhanden */ }
                return true;
            }
        });
        setContentView(web);
        web.loadUrl("file:///android_asset/index.html");
    }

    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); ueberSperre(i); }
    @Override protected void onResume() { super.onResume(); web.onResume(); frage(); }
    @Override protected void onPause() { super.onPause(); web.onPause(); }
    @Override protected void onDestroy() { web.destroy(); super.onDestroy(); }

    private void frage() { web.evaluateJavascript("self.zurueck&&zurueck()", null); }

    /** Nur wenn der Wecker die App öffnet, erscheint sie über dem Sperrbildschirm. */
    private void ueberSperre(Intent i) {
        boolean an = i.getBooleanExtra("alarm", false);
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(an); setTurnScreenOn(an); }
        else if (an) getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
    }

    @Override public void onRequestPermissionsResult(int nr, String[] was, int[] ergebnis) {
        if (ergebnis.length > 0 && ergebnis[0] != PackageManager.PERMISSION_GRANTED) einstellungen();
        frage();
    }

    private void einstellungen() {
        startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
    }

    private class Bruecke {
        @JavascriptInterface public String lies() { return Alarm.daten(MainActivity.this).getString("stand", ""); }
        @JavascriptInterface public void schreib(String s) { Alarm.daten(MainActivity.this).edit().putString("stand", s).commit(); }

        @JavascriptInterface public void alarme(String neu) {
            LocalDateTime jetzt = LocalDateTime.now();
            String vorher = Alarm.faellig(Alarm.fenster(MainActivity.this), jetzt);
            Alarm.daten(MainActivity.this).edit().putString("fenster", neu).commit();
            // Ruhe nur, wenn die fällige Tablette abgehakt wurde. Dass sich die Liste ändert, reicht nicht: Das tut sie auch an jedem neuen Tag.
            if (!Objects.equals(vorher, Alarm.faellig(Alarm.fenster(MainActivity.this), jetzt)))
                getSystemService(NotificationManager.class).cancel(Alarm.MELDUNG);
            Alarm.stelle(MainActivity.this);
        }

        @JavascriptInterface public void probe() { Alarm.probe(MainActivity.this); }
        @JavascriptInterface public boolean meldungenAn() { return getSystemService(NotificationManager.class).areNotificationsEnabled(); }

        @JavascriptInterface public void meldungen() {
            runOnUiThread(() -> {
                if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
                    requestPermissions(new String[] {Manifest.permission.POST_NOTIFICATIONS}, 1);
                else einstellungen();
            });
        }
    }
}

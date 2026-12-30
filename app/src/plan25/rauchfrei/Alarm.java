package plan25.rauchfrei;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.net.Uri;
import android.util.Log;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Stellt den nächsten Wecker und klingelt. Wann geklingelt wird, berechnet index.html (fenster()). */
public class Alarm extends BroadcastReceiver {
    static final String KLINGELN = "plan25.KLINGELN", PROBE = "plan25.PROBE";
    static final int ALLE_MINUTEN = 10, MELDUNG = 1;
    private static final String KANAL = "tabletten", TAG = "Plan25";

    static SharedPreferences daten(Context c) { return c.getSharedPreferences("plan", Context.MODE_PRIVATE); }

    @Override public void onReceive(Context c, Intent i) {
        if (PROBE.equals(i.getAction())) { melde(c, "Probealarm", "So klingelt es, wenn eine Tablette fällig ist."); return; }
        if (KLINGELN.equals(i.getAction())) {
            String titel = faellig(fenster(c), LocalDateTime.now());
            if (titel != null) melde(c, titel, "Jetzt mit Wasser nehmen und in der App abhaken.");
        }
        stelle(c); // auch nach Neustart, Update, Uhr- oder Zeitzonenwechsel
    }

    static JSONArray fenster(Context c) {
        try { return new JSONArray(daten(c).getString("fenster", "[]")); } catch (JSONException e) { return new JSONArray(); }
    }

    static String faellig(JSONArray fenster, LocalDateTime jetzt) {
        for (int n = 0; n < fenster.length(); n++) {
            JSONObject f = fenster.optJSONObject(n);
            LocalDateTime von = LocalDateTime.parse(f.optString("von")), bis = LocalDateTime.parse(f.optString("bis"));
            if (!jetzt.isBefore(von) && jetzt.isBefore(bis.plusMinutes(1))) return f.optString("titel");
        }
        return null;
    }

    /** Nächstes Klingeln nach jetzt: Beginn eines Fensters oder darin im 10-Minuten-Raster. */
    static LocalDateTime naechstes(JSONArray fenster, LocalDateTime jetzt) {
        for (int n = 0; n < fenster.length(); n++) {
            JSONObject f = fenster.optJSONObject(n);
            LocalDateTime von = LocalDateTime.parse(f.optString("von")), bis = LocalDateTime.parse(f.optString("bis"));
            if (jetzt.isBefore(von)) return von;
            LocalDateTime t = von.plusMinutes((Duration.between(von, jetzt).toMinutes() / ALLE_MINUTEN + 1) * ALLE_MINUTEN);
            if (!t.isAfter(bis)) return t;
        }
        return null;
    }

    static void stelle(Context c) {
        PendingIntent pi = sendung(c, KLINGELN);
        LocalDateTime t = naechstes(fenster(c), LocalDateTime.now());
        if (t == null) { c.getSystemService(AlarmManager.class).cancel(pi); Log.i(TAG, "kein Wecker"); return; }
        wecke(c, t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), pi);
        Log.i(TAG, "Wecker gestellt: " + t);
    }

    static void probe(Context c) { wecke(c, System.currentTimeMillis() + 60_000, sendung(c, PROBE)); }

    private static void wecke(Context c, long wann, PendingIntent pi) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        try { am.setAlarmClock(new AlarmManager.AlarmClockInfo(wann, oeffne(c, false)), pi); }
        catch (SecurityException e) { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, wann, pi); }
    }

    private static PendingIntent sendung(Context c, String aktion) {
        return PendingIntent.getBroadcast(c, aktion.hashCode(), new Intent(c, Alarm.class).setAction(aktion), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static PendingIntent oeffne(Context c, boolean alarm) {
        Intent i = new Intent(c, MainActivity.class).putExtra("alarm", alarm).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return PendingIntent.getActivity(c, alarm ? 1 : 0, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static void kanal(Context c) {
        NotificationChannel k = new NotificationChannel(KANAL, "Tabletten-Alarm", NotificationManager.IMPORTANCE_HIGH);
        k.setSound(Uri.parse("android.resource://" + c.getPackageName() + "/raw/klingel"), new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
        k.enableVibration(true);
        k.setVibrationPattern(new long[] {0, 500, 300, 500, 300, 500, 1000, 500, 300, 500, 300, 500});
        k.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        c.getSystemService(NotificationManager.class).createNotificationChannel(k);
    }

    private static void melde(Context c, String titel, String text) {
        kanal(c);
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        nm.cancel(MELDUNG); // neu statt aktualisiert, damit jedes Mal wieder geklingelt wird
        nm.notify(MELDUNG, new Notification.Builder(c, KANAL).setSmallIcon(R.drawable.hinweis).setContentTitle(titel).setContentText(text)
            .setCategory(Notification.CATEGORY_ALARM).setVisibility(Notification.VISIBILITY_PUBLIC).setColor(0xFFB8134F)
            .setContentIntent(oeffne(c, true)).setFullScreenIntent(oeffne(c, true), true)
            .setTimeoutAfter(ALLE_MINUTEN * 60_000 - 5_000) // „Jetzt nehmen“ darf nie veraltet stehen bleiben
            .build());
        Log.i(TAG, "klingelt: " + titel);
    }
}

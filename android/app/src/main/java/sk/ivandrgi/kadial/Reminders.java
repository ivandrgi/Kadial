package sk.ivandrgi.kadial;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Pripomienky pre jednu cestu: nové nahradia staré. */
final class Reminders {

    private static final int MAX = 20;
    private static final int BASE = 1000;

    private Reminders() {
    }

    static String schedule(Context c, JSONArray list) throws JSONException {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        cancelAll(c);
        boolean exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms();
        long now = System.currentTimeMillis();
        int n = Math.min(list.length(), MAX);
        for (int i = 0; i < n; i++) {
            JSONObject o = list.getJSONObject(i);
            long at = Math.max(now + 2000, (long) o.getDouble("at"));
            Intent it = new Intent(c, AlarmReceiver.class)
                    .putExtra("id", i)
                    .putExtra("title", o.optString("title", "Kadiaľ"))
                    .putExtra("text", o.optString("text", ""))
                    .putExtra("url", o.optString("url", ""));
            PendingIntent p = PendingIntent.getBroadcast(c, BASE + i, it,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p);
            else {
                // Bez povolenia presného času: okno ±5 min okolo požadovaného času (Android ho nedovolí kratšie).
                long start = Math.max(now + 2000, at - 4 * 60_000L);
                am.setWindow(AlarmManager.RTC_WAKEUP, start, 10 * 60_000L, p);
            }
        }
        prefs(c).edit().putInt("n", n).apply();
        return exact ? "ok" : "inexact";
    }

    static void cancelAll(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        int old = prefs(c).getInt("n", 0);
        for (int i = 0; i < Math.max(old, MAX); i++) {
            PendingIntent p = PendingIntent.getBroadcast(c, BASE + i, new Intent(c, AlarmReceiver.class),
                    PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
            if (p != null) {
                am.cancel(p);
                p.cancel();
            }
        }
        prefs(c).edit().putInt("n", 0).apply();
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("kadial", Context.MODE_PRIVATE);
    }
}

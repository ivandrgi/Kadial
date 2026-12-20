package sk.ivandrgi.kadial;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

/** Zobrazí pripomienku; ťuknutie otvorí tabuľu zastávky v appke. */
public class AlarmReceiver extends BroadcastReceiver {

    static final String CHANNEL = "odchody";

    @Override
    public void onReceive(Context c, Intent it) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) return;

        NotificationManager nm = c.getSystemService(NotificationManager.class);
        NotificationChannel ch = new NotificationChannel(CHANNEL, "Kedy vyraziť a overiť meškanie",
                NotificationManager.IMPORTANCE_HIGH);
        ch.setDescription("Pripomienky k uloženej ceste: pred nástupom a pred prestupom.");
        nm.createNotificationChannel(ch);

        int id = it.getIntExtra("id", 0);
        String title = it.getStringExtra("title");
        String text = it.getStringExtra("text");
        String url = it.getStringExtra("url");

        Intent open = (url != null && !url.isEmpty())
                ? new Intent(c, BoardActivity.class).putExtra(BoardActivity.EXTRA_URL, url)
                : new Intent(c, MainActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent pi = PendingIntent.getActivity(c, 2000 + id, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification n = new Notification.Builder(c, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat)
                .setColor(0xFFC2410C)
                .setContentTitle(title == null ? "Kadiaľ" : title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setContentIntent(pi)
                .setAutoCancel(true)
                .setCategory(Notification.CATEGORY_REMINDER)
                .setWhen(System.currentTimeMillis())
                .setShowWhen(true)
                .build();
        nm.notify(3000 + id, n);
    }
}

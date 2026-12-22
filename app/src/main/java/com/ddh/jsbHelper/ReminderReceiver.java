package com.ddh.jsbHelper;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** 到期提醒接收器：显示系统通知，点击打开助手。 */
public class ReminderReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null || intent == null) return;
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        String id = intent.getStringExtra("taskId");
        String title = intent.getStringExtra("title");
        if (title == null || title.isEmpty()) title = "待完成头条";
        Intent open = new Intent(context, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pi = PendingIntent.getActivity(context, 2201, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = new Notification.Builder(context, App.CHANNEL_DUE)
                .setSmallIcon(R.drawable.ic_stat_note)
                .setContentTitle("头条还有 1 小时到期")
                .setContentText(title)
                .setStyle(new Notification.BigTextStyle().bigText(title))
                .setAutoCancel(true)
                .setContentIntent(pi)
                .setCategory(Notification.CATEGORY_REMINDER);
        int nid = id == null ? 2201 : id.hashCode();
        try { nm.notify(nid, b.build()); } catch (SecurityException ignored) {}
    }
}

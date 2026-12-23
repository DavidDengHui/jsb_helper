package com.ddh.jsbHelper;

import android.app.AlarmManager;
import android.app.Application;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import androidx.appcompat.app.AppCompatDelegate;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Date;

/** 应用入口：主题、通知渠道、登录/退出广播与到期提醒。 */
public class App extends Application {
    public static final String ACTION_LOGIN = "com.ddh.jsbHelper.LOGIN";
    public static final String ACTION_LOGOUT = "com.ddh.jsbHelper.LOGOUT";
    public static final String ACTION_REFRESH = "com.ddh.jsbHelper.REFRESH";
    public static final String CHANNEL_DUE = "nb_due";
    public static final String CHANNEL_NEW = "nb_new";
    private static App inst;

    public static App get() { return inst; }

    @Override
    public void onCreate() {
        super.onCreate();
        inst = this;
        applyAppearance(this);
        NotificationChannel ch = new NotificationChannel(CHANNEL_DUE, "到期提醒", NotificationManager.IMPORTANCE_HIGH);
        ch.setDescription("头条截止前 1 小时通知");
        ch.enableVibration(true);
        NotificationChannel ch2 = new NotificationChannel(CHANNEL_NEW, "新头条提醒", NotificationManager.IMPORTANCE_DEFAULT);
        ch2.setDescription("发现新发布头条时通知");
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm != null) { nm.createNotificationChannel(ch); nm.createNotificationChannel(ch2); }
    }

    public static void applyAppearance(Context c) {
        int m = Prefs.appearance(c);
        int mode = m == 1 ? AppCompatDelegate.MODE_NIGHT_NO : m == 2 ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
        if (AppCompatDelegate.getDefaultNightMode() != mode) AppCompatDelegate.setDefaultNightMode(mode);
    }

    public static void broadcast(Context c, String action) {
        Intent i = new Intent(action).setPackage(c.getPackageName());
        c.sendBroadcast(i);
    }

    public static void refresh() { broadcast(inst, ACTION_REFRESH); }

    /** 新头条提醒：需要通知权限；点击打开助手。 */
    public static void notifyNewTasks(Context c, int count) {
        if (count <= 0) return;
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        Intent open = new Intent(c, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pi = PendingIntent.getActivity(c, 2301, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        android.app.Notification.Builder b = new android.app.Notification.Builder(c, CHANNEL_NEW)
                .setSmallIcon(R.drawable.ic_stat_note)
                .setContentTitle("发现 " + count + " 条新头条")
                .setContentText("点开查看并及时完成")
                .setAutoCancel(true)
                .setContentIntent(pi)
                .setCategory(android.app.Notification.CATEGORY_SOCIAL);
        try { nm.notify(2301, b.build()); } catch (SecurityException ignored) {}
    }

    /** 清会话与缓存，保留账号簿、密码与本地偏好。 */
    public static void logout(Context c) {
        Prefs.clearSession(c);
        Prefs.clearAllCaches(c);
        cancelReminders(c);
        broadcast(c, ACTION_LOGOUT);
    }

    public static void cancelReminders(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        String s = Prefs.str(c, "nb.reminder.ids", "[]");
        try {
            JSONArray ids = new JSONArray(s);
            for (int i = 0; i < ids.length(); i++) {
                String id = ids.optString(i);
                PendingIntent pi = PendingIntent.getBroadcast(c, id.hashCode(), new Intent(c, ReminderReceiver.class),
                        PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
                if (pi != null) {
                    if (am != null) am.cancel(pi);
                    pi.cancel();
                }
            }
        } catch (Exception ignored) {}
        Prefs.put(c, "nb.reminder.ids", "[]");
    }

    /** 到期前 1 小时的本地提醒；无精确闹钟权限时由系统按省电策略稍后送达。 */
    public static void scheduleReminders(Context c, JSONArray tasks) {
        if (!Prefs.remindOn(c) || Prefs.token(c).isEmpty()) return;
        cancelReminders(c);
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        JSONArray ids = new JSONArray();
        long now = System.currentTimeMillis();
        for (int i = 0; i < tasks.length(); i++) {
            JSONObject it = tasks.optJSONObject(i);
            if (it == null || Util.allDone(it)) continue;
            Date d = Util.parseDate(Util.s(it, "expireAt"));
            if (d == null) continue;
            long fire = d.getTime() - 3600000L;
            if (fire - now < 5000L) continue;
            String id = Util.s(it, "id");
            if (id.isEmpty()) continue;
            Intent bi = new Intent(c, ReminderReceiver.class)
                    .putExtra("taskId", id).putExtra("title", Util.taskTitle(it));
            PendingIntent pi = PendingIntent.getBroadcast(c, id.hashCode(), bi,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            if (Build.VERSION.SDK_INT >= 23) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, fire, pi);
            else am.set(AlarmManager.RTC_WAKEUP, fire, pi);
            ids.put(id);
        }
        Prefs.put(c, "nb.reminder.ids", ids.toString());
    }
}

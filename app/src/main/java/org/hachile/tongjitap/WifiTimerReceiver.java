package org.hachile.tongjitap;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.SystemClock;
import android.provider.Settings;

/** A single user-requested timer. There is no ongoing service or periodic alarm. */
public final class WifiTimerReceiver extends BroadcastReceiver {
    private static final String ALARM = "org.hachile.tongjitap.WIFI_TIMER";
    private static final String CHANNEL = "wifi_timer";
    private static final int NOTICE = 1200;
    static final boolean NEEDS_CONFIRMATION = Build.VERSION.SDK_INT >= 29;

    @Override public void onReceive(Context context, Intent intent) {
        Context localized = AppPreferences.wrap(context);
        String action = intent.getAction();
        if (ALARM.equals(action)) {
            fireIfDue(localized);
        } else if (Intent.ACTION_BOOT_COMPLETED.equals(action)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            restore(localized);
        }
    }

    static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("wifi_timer", Context.MODE_PRIVATE);
    }

    private static PendingIntent alarm(Context context) {
        Intent intent = new Intent(context, WifiTimerReceiver.class).setAction(ALARM);
        return PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_IMMUTABLE);
    }

    private static int bootId(Context context) {
        return Settings.Global.getInt(context.getContentResolver(), Settings.Global.BOOT_COUNT, -1);
    }

    static void start(Context context, int minutes, boolean enable) {
        long delay = minutes * 60_000L;
        prefs(context).edit().putInt("minutes", minutes).putBoolean("enable", enable)
                .putLong("epoch", System.currentTimeMillis() + delay).remove("result").apply();
        context.getSystemService(NotificationManager.class).cancel(NOTICE);
        arm(context, SystemClock.elapsedRealtime() + delay);
    }

    // Use the monotonic clock while the phone is running. Only a reboot needs the wall-clock backup.
    static void restore(Context context) {
        SharedPreferences state = prefs(context);
        long deadline = state.getLong("deadline", 0);
        if (deadline == 0) return;
        if (state.getInt("boot", -1) != bootId(context)) {
            long delay = state.getLong("epoch", 0) - System.currentTimeMillis();
            if (delay <= 0) {
                finish(context, "missed");
                return;
            }
            deadline = SystemClock.elapsedRealtime() + delay;
        }
        arm(context, deadline);
        fireIfDue(context);
    }

    private static void arm(Context context, long deadline) {
        try {
            context.getSystemService(AlarmManager.class).setAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP, deadline, alarm(context));
            prefs(context).edit().putLong("deadline", deadline).putInt("boot", bootId(context)).apply();
        } catch (SecurityException | IllegalStateException e) {
            finish(context, "failed");
        }
    }

    static void cancel(Context context) {
        finish(context, null);
    }

    private static void finish(Context context, String result) {
        prefs(context).edit().remove("deadline").remove("epoch").remove("boot").putString("result", result).apply();
        context.getSystemService(AlarmManager.class).cancel(alarm(context));
    }

    // The UI and alarm receiver both run on the main thread. A canceled or stale alarm is harmless.
    @SuppressWarnings("deprecation")
    static void fireIfDue(Context context) {
        SharedPreferences state = prefs(context);
        long deadline = state.getLong("deadline", 0);
        if (deadline == 0 || deadline > SystemClock.elapsedRealtime()) return;
        boolean enable = state.getBoolean("enable", false);
        String result = "failed";
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                if (canNotify(context)) {
                    notifyUser(context, enable);
                    result = "notified";
                } else {
                    result = "blocked";
                }
            } else {
                WifiManager wifi = context.getApplicationContext().getSystemService(WifiManager.class);
                if (wifi != null && wifi.setWifiEnabled(enable)) result = "requested";
            }
        } catch (SecurityException | IllegalStateException e) {
            // Users can revoke access while the timer is running. Show the failed request in the app.
        }
        finish(context, result);
    }

    static boolean canNotify(Context context) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        NotificationChannel channel = manager.getNotificationChannel(CHANNEL);
        return manager.areNotificationsEnabled()
                && (channel == null || channel.getImportance() != NotificationManager.IMPORTANCE_NONE);
    }

    static Intent notificationSettings(Context context) {
        boolean enabled = context.getSystemService(NotificationManager.class).areNotificationsEnabled();
        Intent intent = new Intent(enabled ? Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS
                : Settings.ACTION_APP_NOTIFICATION_SETTINGS);
        return intent.putExtra(Settings.EXTRA_APP_PACKAGE, context.getPackageName())
                .putExtra(Settings.EXTRA_CHANNEL_ID, CHANNEL);
    }

    static Intent panel(Context context) {
        if (Build.VERSION.SDK_INT >= 29) {
            Intent panel = new Intent(Settings.Panel.ACTION_WIFI);
            if (panel.resolveActivity(context.getPackageManager()) != null) return panel;
        }
        return new Intent(Settings.ACTION_WIFI_SETTINGS);
    }

    @android.annotation.SuppressLint("MissingPermission") // canNotify also checks the runtime notification grant.
    private static void notifyUser(Context context, boolean enable) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel(CHANNEL,
                context.getString(R.string.wt_reminder), NotificationManager.IMPORTANCE_DEFAULT));
        Intent settings = panel(context).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent open = PendingIntent.getActivity(context, NOTICE, settings, PendingIntent.FLAG_IMMUTABLE);
        Notification notification = new Notification.Builder(context, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle(context.getString(enable ? R.string.wt_enable : R.string.wt_disable))
                .setContentText(context.getString(R.string.wt_confirm))
                .setAutoCancel(true).setContentIntent(open).build();
        manager.notify(NOTICE, notification);
    }
}

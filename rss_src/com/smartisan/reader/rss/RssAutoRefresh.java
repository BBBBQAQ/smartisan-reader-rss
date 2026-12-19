package com.smartisan.reader.rss;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.SystemClock;

/**
 * v5.5.7: background auto refresh scheduling. Uses an inexact repeating RTC alarm
 * (ELAPSED_REALTIME_WAKEUP) that fires {@link RssRefreshReceiver}; the chosen interval is
 * stored in {@link RssPrefs#KEY_AUTO_REFRESH_MINUTES} (0 = off, the default).
 */
public final class RssAutoRefresh {

    public static final String ACTION_TICK = "com.smartisan.reader.rss.action.AUTO_REFRESH";
    private static final int REQUEST_CODE = 0x525353;
    /** Supported intervals in minutes (0 = disabled). */
    public static final int[] INTERVALS_MIN = {0, 30, 60, 360, 1440};
    public static final String[] LABELS = {"关闭", "每 30 分钟", "每 1 小时", "每 6 小时", "每 24 小时"};

    private RssAutoRefresh() {
    }

    public static int intervalIndex(int minutes) {
        for (int i = 0; i < INTERVALS_MIN.length; i++) {
            if (INTERVALS_MIN[i] == minutes) return i;
        }
        return 0;
    }

    /** Pure label lookup for the stored interval (unknown values behave as "关闭"). */
    public static String labelForMinutes(int minutes) {
        int idx = intervalIndex(minutes);
        return LABELS[idx < 0 || idx >= LABELS.length ? 0 : idx];
    }

    private static PendingIntent pendingIntent(Context ctx) {
        Intent i = new Intent(ctx, RssRefreshReceiver.class);
        i.setAction(ACTION_TICK);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getBroadcast(ctx, REQUEST_CODE, i, flags);
    }

    /** Arms or cancels the repeating alarm to match the saved interval (idempotent). */
    public static void schedule(Context ctx) {
        if (ctx == null) return;
        try {
            Context app = ctx.getApplicationContext();
            AlarmManager am = (AlarmManager) app.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            PendingIntent pi = pendingIntent(app);
            int minutes = RssPrefs.autoRefreshMinutes(app);
            if (intervalIndex(minutes) == 0) {
                am.cancel(pi);
                return;
            }
            long interval = minutes * 60L * 1000L;
            am.setInexactRepeating(AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    SystemClock.elapsedRealtime() + interval, interval, pi);
        } catch (Throwable ignored) {
        }
    }
}

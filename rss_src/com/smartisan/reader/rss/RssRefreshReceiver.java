package com.smartisan.reader.rss;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkInfo;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

/**
 * v5.5.7: receives the repeating alarm from {@link RssAutoRefresh}, refreshes all feeds in
 * the background (conditional GET / 304 aware) and records when the run finished so the
 * settings page can show it.
 * v5.5.8: checks for an active internet connection first — an offline tick is recorded as
 * skipped instead of writing network errors onto every feed.
 */
public class RssRefreshReceiver extends BroadcastReceiver {

    /**
     * v5.5.8: true when an internet-capable network is active. Fails open (true) when the
     * connectivity service cannot be queried, so a service glitch never blocks a refresh.
     */
    public static boolean isNetworkAvailable(Context ctx) {
        if (ctx == null) return false;
        try {
            ConnectivityManager cm = (ConnectivityManager) ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return true;
            if (Build.VERSION.SDK_INT >= 23) {
                Network n = cm.getActiveNetwork();
                if (n == null) return false;
                NetworkCapabilities caps = cm.getNetworkCapabilities(n);
                return caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
            }
            NetworkInfo ni = cm.getActiveNetworkInfo();
            return ni != null && ni.isConnected();
        } catch (Throwable t) {
            return true;
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null) return;
        final Context app = context.getApplicationContext();
        if (RssAutoRefresh.intervalIndex(RssPrefs.autoRefreshMinutes(app)) == 0) {
            RssAutoRefresh.schedule(app);
            return;
        }
        final PendingResult pending = goAsync();
        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    if (!isNetworkAvailable(app)) {
                        RssPrefs.setLastAutoRefresh(app, System.currentTimeMillis());
                        RssPrefs.setLastAutoRefreshSummary(app, "未联网，已跳过");
                        return;
                    }
                    final RssService.RefreshResult res = RssService.refreshAll(app, 0);
                    RssPrefs.setLastAutoRefresh(app, System.currentTimeMillis());
                    String summary = "更新 " + (res == null ? 0 : res.newCount) + " 篇";
                    if (res != null && res.failedFeeds > 0) {
                        summary += "，失败 " + res.failedFeeds + " 个源";
                    }
                    RssPrefs.setLastAutoRefreshSummary(app, summary);
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            try {
                                RssBus.notifyFeedsChanged();
                                RssBus.notifyArticlesChanged();
                            } catch (Throwable ignored) {
                            }
                        }
                    });
                } catch (Throwable ignored) {
                } finally {
                    try {
                        pending.finish();
                    } catch (Throwable ignored) {
                    }
                }
            }
        }, "rss-auto-refresh").start();
    }
}

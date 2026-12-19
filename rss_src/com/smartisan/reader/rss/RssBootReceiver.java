package com.smartisan.reader.rss;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * v5.5.8: re-arms the background auto refresh schedule after a reboot (the system drops
 * all alarms on reboot) or an app update (the package is force-stopped and its alarms are
 * cleared). Scheduling itself stays idempotent in {@link RssAutoRefresh#schedule(Context)}:
 * a disabled ("关闭") interval just cancels whatever is pending.
 */
public class RssBootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null || intent == null) return;
        String action = intent.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(action)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)
                || "android.intent.action.QUICKBOOT_POWERON".equals(action)) {
            try {
                RssAutoRefresh.schedule(context.getApplicationContext());
            } catch (Throwable ignored) {
            }
        }
    }
}

package com.smartisan.reader.rss;

import android.app.Activity;

/** Handles the home title bar buttons (patched call site in ComponentActivity.a(II)). */
public class RssTitleBar {

    /**
     * @param activity host activity
     * @param mode     fragment mode (0 = home)
     * @param action   title bar action code
     * @return true if handled (caller should stop the original handling)
     */
    public static boolean handle(final Activity activity, int mode, int action) {
        if (activity == null || mode != 0) return false;
        switch (action) {
            case 1:
                // left button: subscription management
                RssManageActivity.open(activity);
                return true;
            case 3:
                // right button 0 (far right, gear icon): settings page (slides in from the right)
                RssSettingsActivity.open(activity);
                return true;
            case 4:
                // right button 1 (plus icon): add subscription
                RssDialogs.showAddFeedDialog(activity, new Runnable() {
                    @Override
                    public void run() {
                        RssBus.notifyFeedsChanged();
                    }
                });
                return true;
            case 5:
                // v5.5.5: right button 1 (search icon): search articles on the home list
                RssDialogs.showSearchDialog(activity, RssBus.searchKeyword(), new RssDialogs.KeywordCallback() {
                    @Override
                    public void onKeyword(String keyword) {
                        RssBus.notifySearchRequested(keyword);
                    }
                });
                return true;
            default:
                return false;
        }
    }
}

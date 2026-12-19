package com.smartisan.reader.rss;

import android.content.Context;
import android.widget.ScrollView;

/**
 * v5.6.27: ScrollView that restores a saved scroll offset during its first layout pass.
 *
 * Calling {@code scrollTo()} before the content is measured is clamped to 0, and posting it
 * makes the first frame draw at the top before jumping back (the visible "jitter" when the
 * settings page swapped themes). Applying the pending offset at the end of {@code onLayout}
 * happens before the draw pass of the same frame, so the very first frame is already correct.
 */
public class RssScrollView extends ScrollView {

    private int pendingScrollY = -1;
    private int pendingAttempts;

    public RssScrollView(Context context) {
        super(context);
    }

    /** Restores the view to {@code y} on the next layout pass (before the next draw). */
    public void restoreScrollY(int y) {
        if (y <= 0) {
            pendingScrollY = -1;
            return;
        }
        pendingScrollY = y;
        pendingAttempts = 10;
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        if (pendingScrollY < 0) return;
        int contentH = getChildCount() > 0 ? getChildAt(0).getHeight() : 0;
        if (contentH <= 0) {
            if (pendingAttempts-- > 0) return;
            pendingScrollY = -1;
            return;
        }
        int y = pendingScrollY;
        pendingScrollY = -1;
        int viewport = (b - t) - getPaddingTop() - getPaddingBottom();
        int max = Math.max(0, contentH - viewport);
        scrollTo(0, Math.min(y, max));
    }
}

package com.smartisan.reader.rss;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/**
 * v7.1r: compact filter icon pinned at the right edge of the home tab bar, replacing the
 * old "未读" text toggle. Opens the 全部 / 未读 / 已读 filter sheet; muted while unfiltered,
 * accent while a read-state filter is active.
 *
 * v7.1r4: redrawn as three centred rounded bars of decreasing length (full / 70% / 30%),
 * matching the reference funnel-lines glyph.
 */
public class RssFilterButton extends View {

    /** Icon geometry in a 24-unit design box. */
    private static final float[] BAR_Y = {6f, 12f, 18f};
    private static final float[] BAR_W = {24f, 16.8f, 7.2f};
    private static final float BAR_SW = 3.3f;
    private static final float BOX_UNITS = 24f;

    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pressPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF pressRect = new RectF();

    private boolean active;
    private int iconColor;
    private int accentColor;
    private int barBg;
    private int pressedBg;

    public RssFilterButton(Context context) {
        super(context);
        setClickable(true);
        setFocusable(true);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        refreshPalette();
    }

    /** Re-resolves theme colours (also called after an in-place day / night switch). */
    public void refreshPalette() {
        Context ctx = getContext();
        iconColor = RssColors.tabText(ctx);
        accentColor = RssColors.accentText(ctx);
        barBg = RssColors.titleBarBg(ctx);
        pressedBg = RssColors.pressedBg(ctx);
        invalidate();
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean on) {
        if (active == on) return;
        active = on;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;
        float d = getResources().getDisplayMetrics().density;
        canvas.drawColor(barBg);
        if (isPressed()) {
            pressRect.set(d * 4, d * 4, w - d * 4, h - d * 4);
            pressPaint.setColor(pressedBg);
            canvas.drawRoundRect(pressRect, d * 12, d * 12, pressPaint);
        }
        // icon box: 24dp scaled to fit the button (v7.1r5: 0.36 + thicker strokes so the
        // glyph reads compact and bolder next to the category tabs)
        float box = Math.min(w, h) * 0.36f;
        float s = box / BOX_UNITS;
        float left = (w - box) / 2f;
        float top = (h - box) / 2f;
        int color = active ? accentColor : iconColor;
        stroke.setColor(color);
        float sw = BAR_SW * s;
        stroke.setStrokeWidth(sw);
        float half = sw / 2f;
        for (int i = 0; i < BAR_Y.length; i++) {
            float cy = top + BAR_Y[i] * s;
            float total = BAR_W[i] * s;
            float inset = (box - total) / 2f;
            // round caps extend past the endpoints by half the stroke, so inset by it
            float x1 = left + inset + half;
            float x2 = left + box - inset - half;
            canvas.drawLine(x1, cy, x2, cy, stroke);
        }
    }
}

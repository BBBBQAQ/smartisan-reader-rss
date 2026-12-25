package com.smartisan.reader.rss;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.View;

/**
 * v7.2: compact line icon button used by the landscape sidebar (subscribe / search /
 * settings) and the article pane header (fullscreen / exit fullscreen). Drawn in the same
 * restrained 24-unit stroke style as {@link RssFilterButton}; the pressed state uses the
 * shared pressed-background token, so it follows day / night without bitmap assets.
 *
 * v7.2b: the sidebar buttons can switch to the app's own title-bar icons through
 * {@link #setResIcon(int)} (home_account / home_search / home_customize), so the sidebar
 * looks exactly like the portrait title bar — same glyphs, same pressed state, same night
 * variants. Only the fullscreen button keeps the hand-drawn glyph.
 */
public class RssSideIcon extends View {

    public static final int ICON_SUBSCRIBE = 0;
    public static final int ICON_SEARCH = 1;
    public static final int ICON_SETTINGS = 2;
    public static final int ICON_FULLSCREEN = 3;
    public static final int ICON_EXIT_FULLSCREEN = 4;

    private static final float BOX_UNITS = 24f;

    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pressPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF pressRect = new RectF();
    private final Path path = new Path();

    private int icon;
    private boolean active;
    private int iconColor;
    private int activeColor;
    private int pressedBg;

    /** v7.2b: resource-backed glyph (stock title-bar icon); 0 means use the drawn glyph. */
    private int resIcon;
    private Drawable glyph;
    /** v7.2q: scales the stock glyph inside its box (1 = stock 36dp title-bar size). */
    private float glyphScale = 1f;

    public RssSideIcon(Context context) {
        this(context, ICON_SUBSCRIBE);
    }

    public RssSideIcon(Context context, int icon) {
        super(context);
        this.icon = icon;
        setClickable(true);
        setFocusable(true);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        refreshPalette();
    }

    public void setIcon(int icon) {
        if (this.icon == icon) return;
        this.icon = icon;
        // switching the glyph during a click must not leave the pressed pill behind
        setPressed(false);
        jumpDrawablesToCurrentState();
        invalidate();
    }

    /** v7.2b: uses a stock drawable (selector with pressed / night variants) as the glyph. */
    public void setResIcon(int resId) {
        resIcon = resId;
        loadGlyph();
        invalidate();
    }

    public int getResIcon() {
        return resIcon;
    }

    /**
     * v7.2q: lets the lightweight article toolbar draw its stock glyphs slightly smaller
     * than the portrait title bar (the sidebar keeps the default 1.0 scale).
     */
    public void setGlyphScale(float scale) {
        glyphScale = scale > 0f ? scale : 1f;
        invalidate();
    }

    private void loadGlyph() {
        if (resIcon == 0) {
            glyph = null;
            return;
        }
        glyph = RssTheme.drawable(getContext(), resIcon);
        if (glyph != null) {
            glyph.setState(getDrawableState());
            glyph.setCallback(null);
        }
    }

    @Override
    protected void drawableStateChanged() {
        super.drawableStateChanged();
        if (glyph != null) glyph.setState(getDrawableState());
    }

    public int getIcon() {
        return icon;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean on) {
        if (active == on) return;
        active = on;
        invalidate();
    }

    public void refreshPalette() {
        Context ctx = getContext();
        iconColor = RssColors.tabText(ctx);
        activeColor = RssColors.accentText(ctx);
        pressedBg = RssColors.pressedBg(ctx);
        if (resIcon != 0) loadGlyph();
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;
        if (glyph != null) {
            drawStockGlyph(canvas, w, h);
            return;
        }
        float d = getResources().getDisplayMetrics().density;
        if (isPressed()) {
            pressRect.set(d * 4, d * 4, w - d * 4, h - d * 4);
            pressPaint.setColor(pressedBg);
            canvas.drawRoundRect(pressRect, d * 12, d * 12, pressPaint);
        }
        // v7.2f: fullscreen / exit glyphs share the visual footprint of 36dp stock icons
        boolean isFs = icon == ICON_FULLSCREEN || icon == ICON_EXIT_FULLSCREEN;
        float box = isFs ? Math.min(w, h) * 0.50f : Math.min(w, h) * 0.42f;
        float s = box / BOX_UNITS;
        float ox = (w - box) / 2f;
        float oy = (h - box) / 2f;
        int col = active ? activeColor : iconColor;
        stroke.setColor(col);
        fill.setColor(col);
        // v7.2ad: the floating article toolbar matches the portrait title bar — stock 36dp
        // glyphs keep their natural size and ~1.5dp stroke, so the hand-drawn fullscreen
        // corners use the same 1.5dp weight (the old 1.9dp+ stroke read heavier than the
        // portrait icons next to it).
        stroke.setStrokeWidth(isFs ? 1.5f * d : Math.max(1.4f * d, 1.75f * s));

        switch (icon) {
            case ICON_SEARCH:
                canvas.drawCircle(ox + 10.2f * s, oy + 10.2f * s, 6.2f * s, stroke);
                canvas.drawLine(ox + 14.8f * s, oy + 14.8f * s, ox + 20f * s, oy + 20f * s, stroke);
                break;
            case ICON_SETTINGS:
                canvas.drawCircle(ox + 12f * s, oy + 12f * s, 5.6f * s, stroke);
                canvas.drawCircle(ox + 12f * s, oy + 12f * s, 2.2f * s, stroke);
                for (int i = 0; i < 8; i++) {
                    double a = Math.PI * i / 4.0;
                    float c = (float) Math.cos(a), sn = (float) Math.sin(a);
                    canvas.drawLine(ox + (12f + 6.6f * c) * s, oy + (12f + 6.6f * sn) * s,
                            ox + (12f + 8.9f * c) * s, oy + (12f + 8.9f * sn) * s, stroke);
                }
                break;
            case ICON_FULLSCREEN:
                corner(canvas, ox, oy, s, 3.4f, 3.4f, 8.6f, 3.4f, 3.4f, 8.6f);
                corner(canvas, ox, oy, s, 20.6f, 3.4f, 15.4f, 3.4f, 20.6f, 8.6f);
                corner(canvas, ox, oy, s, 20.6f, 20.6f, 15.4f, 20.6f, 20.6f, 15.4f);
                corner(canvas, ox, oy, s, 3.4f, 20.6f, 8.6f, 20.6f, 3.4f, 15.4f);
                break;
            case ICON_EXIT_FULLSCREEN:
                corner(canvas, ox, oy, s, 8.6f, 3.4f, 8.6f, 8.6f, 3.4f, 8.6f);
                corner(canvas, ox, oy, s, 15.4f, 3.4f, 15.4f, 8.6f, 20.6f, 8.6f);
                corner(canvas, ox, oy, s, 15.4f, 20.6f, 15.4f, 15.4f, 20.6f, 15.4f);
                corner(canvas, ox, oy, s, 8.6f, 20.6f, 8.6f, 15.4f, 3.4f, 15.4f);
                break;
            case ICON_SUBSCRIBE:
            default:
                // RSS mark: origin dot + two quarter arcs opening to the upper right
                canvas.drawCircle(ox + 6.2f * s, oy + 17.8f * s, 1.9f * s, fill);
                RectF r1 = new RectF(ox + (6.2f - 7.2f) * s, oy + (17.8f - 7.2f) * s,
                        ox + (6.2f + 7.2f) * s, oy + (17.8f + 7.2f) * s);
                canvas.drawArc(r1, -90f, 90f, false, stroke);
                RectF r2 = new RectF(ox + (6.2f - 12.6f) * s, oy + (17.8f - 12.6f) * s,
                        ox + (6.2f + 12.6f) * s, oy + (17.8f + 12.6f) * s);
                canvas.drawArc(r2, -90f, 90f, false, stroke);
                break;
        }
    }

    /** v7.2b: paints the stock title-bar icon centred at its natural (density-scaled) size. */
    private void drawStockGlyph(Canvas canvas, float w, float h) {
        glyph.setState(getDrawableState());
        int iw = glyph.getIntrinsicWidth();
        int ih = glyph.getIntrinsicHeight();
        if (iw <= 0 || ih <= 0) {
            float d = getResources().getDisplayMetrics().density;
            iw = ih = Math.round(d * 36f);
        }
        // keep the stock aspect inside a 36dp box (the portrait title-bar icon size)
        float d = getResources().getDisplayMetrics().density;
        float box = d * 36f * glyphScale;
        float scale = Math.min(1f, Math.min(box / iw, box / ih));
        int dw = Math.round(iw * scale), dh = Math.round(ih * scale);
        int left = Math.round((w - dw) / 2f), top = Math.round((h - dh) / 2f);
        glyph.setBounds(left, top, left + dw, top + dh);
        glyph.draw(canvas);
    }

    private void corner(Canvas canvas, float ox, float oy, float s,
                        float x1, float y1, float x2, float y2, float x3, float y3) {
        path.reset();
        path.moveTo(ox + x1 * s, oy + y1 * s);
        path.lineTo(ox + x2 * s, oy + y2 * s);
        path.lineTo(ox + x3 * s, oy + y3 * s);
        canvas.drawPath(path, stroke);
    }
}

package com.smartisan.reader.rss;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.util.TypedValue;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.Interpolator;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;

import com.smartisan.reader.R;

/**
 * v5.6.21: restrained home category tab strip.
 *
 * Keeps the original look verbatim — the stock 9-patch chip (white / #3A3A3A) and the stock
 * press overlay — and only adds motion:
 *  - the selected chip glides between tabs (220 ms ease-out cubic, no overshoot),
 *  - the label colours cross-fade (180 ms): muted grey for unselected, accent for selected,
 *  - pressing a tab eases the stock press overlay in / out (90 ms in, 160 ms out) along the
 *    same ease-out cubic curve; moving the finger off the tab releases it, sliding back on
 *    restores it, and lifting / cancelling fades it out. One frame pump drives all curves.
 *
 * No gradients, borders, custom shadows or bouncy curves. The original RadioGroup id and
 * layout params are preserved by RssFragment.replaceTabStrip().
 *
 * v5.6.45: label colours always tween from their current value, so a tap mid-fade stays
 * continuous without a colour jump.
 */
public class RssTabStrip extends RadioGroup {

    private static final long SLIDE_MS = 220L;
    private static final long COLOR_MS = 180L;
    private static final long PRESS_IN_MS = 90L;
    private static final long PRESS_OUT_MS = 160L;

    private final Interpolator ease = new Interpolator() {
        @Override
        public float getInterpolation(float t) {
            return RssMotion.easeOutCubic(t);
        }
    };

    private Drawable chip;
    private Drawable press;

    private final Rect chipRect = new Rect();
    private final Rect fromRect = new Rect();
    private final Rect toRect = new Rect();
    private final Rect pressRect = new Rect();

    private boolean hasChip;
    private boolean suppressSlide;

    private boolean sliding;
    private long slideStart;
    private final Rect slideFrom = new Rect();
    private final Rect slideTo = new Rect();

    private boolean colorAnimating;
    private long colorStart;
    private int[] colorStartValues;

    private int pressedIndex = -1;
    /** Tab currently under the finger while it is down, or -1. */
    private int touchIndex = -1;
    private float pressAlpha;
    private boolean pressAnimating;
    private long pressStart;
    private float pressFrom;
    private float pressTo;

    private int textNormal;
    private int textSelected;

    /** True while a frame callback is already queued (prevents double-stepping the curves). */
    private boolean frameScheduled;

    private final Runnable frame = new Runnable() {
        @Override
        public void run() {
            frameScheduled = false;
            boolean more = step();
            invalidate();
            if (more) scheduleFrame();
        }
    };

    /** Queues exactly one animation frame. */
    private void scheduleFrame() {
        if (frameScheduled) return;
        frameScheduled = true;
        postOnAnimation(frame);
    }

    public RssTabStrip(Context context) {
        super(context);
        // The original RadioGroup declared android:orientation="horizontal" in XML.
        setOrientation(HORIZONTAL);
        setWillNotDraw(false);
        setClipChildren(false);
        setClipToPadding(false);
        refreshPalette();
    }

    /** Loads the theme drawables and colours (also re-run when the view is attached or rethemed). */
    public void refreshPalette() {
        Context ctx = getContext();
        // v5.6.27: resolve the stock chip / press drawables against the current app theme so
        // this also works after an in-place theme switch (Activity Resources stay stale).
        Context ui = RssPrefs.themedContext(ctx);
        chip = ui.getResources().getDrawable(R.drawable.explore_category_btn_selected);
        press = ui.getResources().getDrawable(R.drawable.explore_category_btn_press);
        textNormal = RssColors.tabText(ctx);
        textSelected = RssColors.tabSelectedText(ctx);
        if (getChildCount() > 0) snapColors();
        invalidate();
    }

    /** Jumps the chip onto the checked tab without animating. */
    public void snapChip() {
        View checked = checkedChild();
        if (checked == null) {
            hasChip = false;
            invalidate();
            return;
        }
        chipBoundsFor(checked, chipRect);
        hasChip = true;
        sliding = false;
        invalidate();
    }

    /** Called when the checked tab changes; animates the chip and the label colours. */
    public void onSelectionChanged(boolean animate) {
        View checked = checkedChild();
        if (checked == null) {
            hasChip = false;
            invalidate();
            return;
        }
        chipBoundsFor(checked, toRect);
        if (!animate || suppressSlide || !hasChip) {
            chipRect.set(toRect);
            hasChip = true;
            sliding = false;
            snapColors();
            invalidate();
            return;
        }
        slideFrom.set(chipRect);
        slideTo.set(toRect);
        sliding = true;
        slideStart = System.currentTimeMillis();
        startColorFade(checked);
        scheduleFrame();
        invalidate();
    }

    /** Forces the chip onto the checked tab (e.g. after the layout pass or a rebuild). */
    public void onTabsRebuilt() {
        suppressSlide = true;
        snapChip();
        snapColors();
        suppressSlide = false;
    }

    private void snapColors() {
        colorAnimating = false;
        colorStartValues = null;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (!(child instanceof RadioButton)) continue;
            RadioButton rb = (RadioButton) child;
            rb.setTextColor(rb.isChecked() ? textSelected : textNormal);
        }
    }

    private void startColorFade(View newChecked) {
        // v5.6.45: tween from every label's *current* colour, so a second tap mid-fade
        // settles without a colour jump.
        int n = getChildCount();
        if (colorStartValues == null || colorStartValues.length != n) colorStartValues = new int[n];
        for (int i = 0; i < n; i++) {
            View child = getChildAt(i);
            if (child instanceof RadioButton) {
                colorStartValues[i] = ((RadioButton) child).getCurrentTextColor();
            }
        }
        colorAnimating = true;
        colorStart = System.currentTimeMillis();
        scheduleFrame();
    }

    /** Advances every running animation; returns true while another frame is needed. */
    private boolean step() {
        long now = System.currentTimeMillis();
        boolean more = false;

        if (sliding) {
            float t = RssMotion.clamp01((now - slideStart) / (float) SLIDE_MS);
            float e = ease.getInterpolation(t);
            chipRect.set(
                    Math.round(RssMotion.lerp(slideFrom.left, slideTo.left, e)),
                    Math.round(RssMotion.lerp(slideFrom.top, slideTo.top, e)),
                    Math.round(RssMotion.lerp(slideFrom.right, slideTo.right, e)),
                    Math.round(RssMotion.lerp(slideFrom.bottom, slideTo.bottom, e)));
            if (t >= 1f) {
                chipRect.set(slideTo);
                sliding = false;
            } else {
                more = true;
            }
        }

        if (colorAnimating) {
            float t = RssMotion.clamp01((now - colorStart) / (float) COLOR_MS);
            float e = ease.getInterpolation(t);
            for (int i = 0; i < getChildCount(); i++) {
                View child = getChildAt(i);
                if (!(child instanceof RadioButton)) continue;
                RadioButton rb = (RadioButton) child;
                int target = rb.isChecked() ? textSelected : textNormal;
                int from = (colorStartValues != null && i < colorStartValues.length)
                        ? colorStartValues[i] : target;
                rb.setTextColor(RssMotion.blendColor(from, target, e));
            }
            if (t >= 1f) {
                colorAnimating = false;
                snapColors();
            } else {
                more = true;
            }
        }

        if (pressAnimating) {
            long dur = pressTo > pressFrom ? PRESS_IN_MS : PRESS_OUT_MS;
            float t = RssMotion.clamp01((now - pressStart) / (float) dur);
            pressAlpha = RssMotion.easeLerp(pressFrom, pressTo, t);
            if (t >= 1f) {
                pressAnimating = false;
                pressAlpha = pressTo;
                if (pressTo == 0f) pressedIndex = -1;
            } else {
                more = true;
            }
        }
        return more;
    }

    private View checkedChild() {
        int id = getCheckedRadioButtonId();
        if (id == -1) return null;
        return findViewById(id);
    }

    private float dp(float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        if (!sliding && !hasChip) snapChip();
        if (!sliding && hasChip) {
            View checked = checkedChild();
            if (checked != null) chipBoundsFor(checked, chipRect);
        }
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        if (hasChip && chip != null) {
            chip.setBounds(chipRect);
            chip.draw(canvas);
        }
        if (pressedIndex >= 0 && pressedIndex < getChildCount() && press != null && pressAlpha > 0f) {
            View child = getChildAt(pressedIndex);
            chipBoundsFor(child, pressRect);
            int save = canvas.save();
            press.setAlpha(Math.round(255 * RssMotion.clamp01(pressAlpha)));
            press.setBounds(pressRect);
            press.draw(canvas);
            canvas.restoreToCount(save);
        }
        super.dispatchDraw(canvas);
    }

    /**
     * v7.2g: the chip bubble style matches portrait (same stock 9-patch white / dark pill,
     * same rounded corners, same soft shadow, same blue selected label). Only the outer
     * frame matters for the 9-patch: a 48dp outer height yields portrait's ~23.3dp white
     * body regardless of stretch width, and horizontal stretching only extends the flat
     * middle section without altering corners. Width stays adaptive to the tag column
     * width (column width minus proportional dp side insets), so all selected pills share
     * a consistent column-fitting width on any device. The slide animation interpolates
     * this frame directly so switching tabs glides smoothly.
     */
    private void chipBoundsFor(View child, Rect out) {
        if (child == null) return;
        if (getOrientation() != LinearLayout.VERTICAL) {
            out.set(child.getLeft(), child.getTop(), child.getRight(), child.getBottom());
            return;
        }
        android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        float d = dm.density;
        float shortDp = Math.min(dm.widthPixels, dm.heightPixels) / (d > 0f ? d : 1f);
        float wPx = verticalChipFrameWidthPx(child.getWidth(), d, shortDp);
        float hPx = verticalChipFrameHeightDp() * d;
        float cx = (child.getLeft() + child.getRight()) * 0.5f;
        float cy = (child.getTop() + child.getBottom()) * 0.5f;
        int l = Math.round(cx - wPx * 0.5f);
        int t = Math.round(cy - hPx * 0.5f);
        out.set(l, t, l + Math.round(wPx), t + Math.round(hPx));
    }

    /** Stock chip outer frame height in dp — keeps the pill body height identical to portrait. */
    static float verticalChipFrameHeightDp() {
        return 48f;
    }

    /**
     * v7.2m: chip outer width in px = column width minus only two tiny side pads, so the
     * selected pill keeps its full v7.2k width (never shrunk) while the column hugs it
     * tightly against the left icon rail. Always centred symmetrically, never crooked.
     */
    static float verticalChipFrameWidthPx(float childWidthPx, float density, float shortDp) {
        if (childWidthPx <= 0f) return 0f;
        float d = density > 0f ? density : 1f;
        float padPx = RssLandscape.verticalChipSidePadDp(shortDp) * d;
        return Math.max(0f, childWidthPx - 2f * padPx);
    }

    /** Starts fading the press overlay on {@code index} towards {@code target}. */
    private void animatePress(int index, float target) {
        if (index >= 0) pressedIndex = index;
        if (pressedIndex < 0) return;
        pressFrom = pressAlpha;
        pressTo = target;
        pressStart = System.currentTimeMillis();
        pressAnimating = true;
        scheduleFrame();
        invalidate();
    }

    private boolean insideTab(int index, float x, float y) {
        if (index < 0 || index >= getChildCount()) return false;
        View child = getChildAt(index);
        float slop = dp(6f);
        return x >= child.getLeft() - slop && x <= child.getRight() + slop
                && y >= child.getTop() - slop && y <= child.getBottom() + slop;
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        int action = ev.getActionMasked();
        float x = ev.getX();
        float y = ev.getY();
        if (action == MotionEvent.ACTION_DOWN) {
            int idx = indexAt(x, y);
            touchIndex = idx;
            if (idx >= 0) {
                // If another tab was still fading out, drop it and start from zero.
                if (pressedIndex >= 0 && pressedIndex != idx && pressAlpha > 0f) {
                    pressAlpha = 0f;
                    pressedIndex = -1;
                }
                animatePress(idx, 1f);
            }
        } else if (action == MotionEvent.ACTION_MOVE) {
            // Finger slid off the tab: release the press like a cancel; sliding back on
            // restores it, so a wobbly touch neither leaves the overlay stuck nor flickers.
            if (touchIndex >= 0) {
                boolean inside = insideTab(touchIndex, x, y);
                if (!inside && pressTo > 0f) {
                    animatePress(-1, 0f);
                } else if (inside && pressTo <= 0f) {
                    animatePress(touchIndex, 1f);
                }
            }
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            touchIndex = -1;
            if (pressedIndex >= 0 && pressTo > 0f) animatePress(-1, 0f);
        }
        return super.dispatchTouchEvent(ev);
    }

    private int indexAt(float x, float y) {
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (x >= child.getLeft() && x < child.getRight() && y >= child.getTop() && y < child.getBottom()) {
                return i;
            }
        }
        return -1;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        refreshPalette();
        if (sliding || colorAnimating || pressAnimating) scheduleFrame();
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(frame);
        frameScheduled = false;
        super.onDetachedFromWindow();
    }
}

package com.smartisan.reader.rss;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.Interpolator;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;

/**
 * v5.6.20: home category strip with a tactile, skeuomorphic selected pill.
 *
 * <p>Instead of swapping a flat 9-patch, the strip paints one raised capsule (vertical gloss
 * gradient + hairline bevel + soft layered shadow) and moves it between tabs with a spring
 * ease-out while the labels cross-fade colour. Pressing any tab sinks it with a quick
 * scale / translation dip and releases with a light spring back; the selected pill switches
 * to a recessed gradient while held.</p>
 */
public class RssTabStrip extends RadioGroup {

    private static final long PRESS_DOWN_MS = 90L;
    private static final long PRESS_UP_MS = 300L;
    private static final long SLIDE_MS = 280L;
    private static final long COLOR_MS = 220L;

    /** Vertical inset of the capsule inside the 48dp tab row (leaves room for its shadow). */
    private static final float PILL_INSET_DP = 5.5f;
    /** Horizontal inset so neighbouring capsules never touch. */
    private static final float PILL_SIDE_DP = 1.5f;
    private static final float PRESS_SCALE = 0.94f;
    private static final float PRESS_DIP_DP = 1.0f;
    private static final float SLIDE_OVERSHOOT = 0.85f;
    private static final float RELEASE_OVERSHOOT = 1.35f;

    private float density;

    // cached palette (resolved when attached; night mode restarts the activity)
    private int pillTop;
    private int pillBottom;
    private int pillBorder;
    private int pressTop;
    private int pressBottom;
    private int pressBorder;
    private int pillHighlight;
    private int shadowColor;
    private int textNormal;
    private int textSelected;

    private Paint pillPaint;
    private Paint borderPaint;
    private Paint shadowPaint;
    private Paint linePaint;

    private final RectF pillRect = new RectF();
    private final RectF animFrom = new RectF();
    private final RectF animTo = new RectF();
    private final RectF tmpRect = new RectF();
    private final RectF shadowRect = new RectF();
    private View selectedChild;
    private View pressedChild;
    private boolean hasPill;
    private ValueAnimator slideAnim;
    private ValueAnimator colorAnim;

    public RssTabStrip(Context context) {
        this(context, null);
    }

    public RssTabStrip(Context context, AttributeSet attrs) {
        super(context, attrs);
        density = context.getResources().getDisplayMetrics().density;
        setWillNotDraw(false);
        setClipChildren(false);
        setClipToPadding(false);
        setOrientation(HORIZONTAL);
        setGravity(android.view.Gravity.CENTER_VERTICAL);
        pillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        borderPaint.setStyle(Paint.Style.STROKE);
        shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        shadowPaint.setStyle(Paint.Style.FILL);
        linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        linePaint.setStyle(Paint.Style.STROKE);
        resolvePalette(context);
    }

    private void resolvePalette(Context ctx) {
        if (ctx == null) return;
        pillTop = RssColors.tabPillTop(ctx);
        pillBottom = RssColors.tabPillBottom(ctx);
        pillBorder = RssColors.tabPillBorder(ctx);
        pressTop = RssColors.tabPillPressTop(ctx);
        pressBottom = RssColors.tabPillPressBottom(ctx);
        pressBorder = RssColors.tabPillPressBorder(ctx);
        pillHighlight = RssColors.tabPillHighlight(ctx);
        shadowColor = RssColors.tabShadow(ctx);
        textNormal = RssColors.tabText(ctx);
        textSelected = RssColors.tabSelectedText(ctx);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        resolvePalette(getContext());
    }

    private float dp(float value) {
        return value * density;
    }

    // ------------------------------------------------------------------ touch / press

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        int action = ev.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            setPressedChild(tabAt(ev.getX(), ev.getY()));
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            setPressedChild(null);
        }
        return super.dispatchTouchEvent(ev);
    }

    private View tabAt(float x, float y) {
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() != VISIBLE) continue;
            if (x >= child.getLeft() && x < child.getRight()
                    && y >= child.getTop() && y < child.getBottom()) {
                return child;
            }
        }
        return null;
    }

    private void setPressedChild(View child) {
        if (pressedChild == child) return;
        if (pressedChild != null) releasePress(pressedChild);
        pressedChild = child;
        if (child != null) {
            child.animate().cancel();
            child.animate()
                    .scaleX(PRESS_SCALE).scaleY(PRESS_SCALE)
                    .translationY(dp(PRESS_DIP_DP))
                    .setDuration(PRESS_DOWN_MS)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
        }
        invalidate();
    }

    private void releasePress(final View child) {
        child.animate().cancel();
        child.animate()
                .scaleX(1f).scaleY(1f).translationY(0f)
                .setDuration(PRESS_UP_MS)
                .setInterpolator(new Interpolator() {
                    @Override
                    public float getInterpolation(float t) {
                        return RssMotion.easeOutBack(t, RELEASE_OVERSHOOT);
                    }
                })
                .start();
    }

    // ------------------------------------------------------------------ selection

    /**
     * Called by the fragment when the checked tab changes (or right after a rebuild with
     * {@code animate = false}). Slides the raised pill and fades the label colours.
     */
    public void onTabSelected(View child, boolean animate) {
        if (child == null) {
            selectedChild = null;
            hasPill = false;
            cancelSlide();
            cancelColorAnim();
            invalidate();
            return;
        }
        if (child == selectedChild && hasPill) {
            if (slideAnim == null) snapColors(child);
            return;
        }
        selectedChild = child;
        targetRect(child, tmpRect);
        boolean ready = child.getWidth() > 0 && child.getHeight() > 0
                && tmpRect.width() > 0f && tmpRect.height() > 0f;
        cancelSlide();
        if (!animate || !hasPill || !ready) {
            pillRect.set(tmpRect);
            hasPill = ready;
            snapColors(child);
            invalidate();
            return;
        }
        animFrom.set(pillRect);
        animTo.set(tmpRect);
        slideAnim = ValueAnimator.ofFloat(0f, 1f);
        slideAnim.setDuration(SLIDE_MS);
        slideAnim.setInterpolator(new Interpolator() {
            @Override
            public float getInterpolation(float t) {
                return RssMotion.easeOutBack(t, SLIDE_OVERSHOOT);
            }
        });
        slideAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                float v = ((Float) animation.getAnimatedValue()).floatValue();
                float raw = animation.getAnimatedFraction();
                // a small vertical squeeze mid-flight makes the pill feel like soft material
                float squeeze = (float) Math.sin(Math.PI * RssMotion.clamp01(raw)) * dp(0.8f);
                pillRect.left = RssMotion.lerp(animFrom.left, animTo.left, v);
                pillRect.right = RssMotion.lerp(animFrom.right, animTo.right, v);
                pillRect.top = RssMotion.lerp(animFrom.top, animTo.top, v) + squeeze;
                pillRect.bottom = RssMotion.lerp(animFrom.bottom, animTo.bottom, v) - squeeze;
                invalidate();
            }
        });
        slideAnim.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (slideAnim == animation) {
                    pillRect.set(animTo);
                    slideAnim = null;
                    invalidate();
                }
            }
        });
        slideAnim.start();
        animateColors(child);
    }

    /** Snaps the pill to the checked tab without animation (initial build / tab rebuild). */
    public void jumpTo(View child) {
        onTabSelected(child, false);
    }

    @Override
    public void removeAllViews() {
        cancelSlide();
        cancelColorAnim();
        if (pressedChild != null) {
            pressedChild.animate().cancel();
            pressedChild = null;
        }
        selectedChild = null;
        hasPill = false;
        pillRect.setEmpty();
        super.removeAllViews();
        invalidate();
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        if (selectedChild == null) return;
        targetRect(selectedChild, tmpRect);
        if (slideAnim == null) {
            pillRect.set(tmpRect);
            hasPill = tmpRect.width() > 0f && tmpRect.height() > 0f;
        } else {
            animTo.set(tmpRect);
        }
        invalidate();
    }

    @Override
    protected void onDetachedFromWindow() {
        cancelSlide();
        cancelColorAnim();
        super.onDetachedFromWindow();
    }

    private void targetRect(View child, RectF out) {
        float inset = Math.max(dp(PILL_INSET_DP), (child.getHeight() - dp(37f)) / 2f);
        out.set(
                child.getLeft() + dp(PILL_SIDE_DP),
                child.getTop() + inset,
                child.getRight() - dp(PILL_SIDE_DP),
                child.getBottom() - inset);
    }

    // ------------------------------------------------------------------ colour cross-fade

    private void snapColors(View selected) {
        cancelColorAnim();
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child instanceof TextView) {
                ((TextView) child).setTextColor(child == selected ? textSelected : textNormal);
            }
        }
    }

    private void animateColors(View selected) {
        cancelColorAnim();
        int n = getChildCount();
        final View[] kids = new View[n];
        final int[] from = new int[n];
        final int[] to = new int[n];
        int count = 0;
        for (int i = 0; i < n; i++) {
            View child = getChildAt(i);
            if (!(child instanceof TextView)) continue;
            kids[count] = child;
            from[count] = ((TextView) child).getCurrentTextColor();
            to[count] = child == selected ? textSelected : textNormal;
            count++;
        }
        final int total = count;
        colorAnim = ValueAnimator.ofFloat(0f, 1f);
        colorAnim.setDuration(COLOR_MS);
        colorAnim.setInterpolator(new DecelerateInterpolator(1.6f));
        colorAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                float t = ((Float) animation.getAnimatedValue()).floatValue();
                for (int i = 0; i < total; i++) {
                    ((TextView) kids[i]).setTextColor(RssMotion.blendColor(from[i], to[i], t));
                }
            }
        });
        colorAnim.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (colorAnim == animation) {
                    for (int i = 0; i < total; i++) {
                        if (kids[i] != null) ((TextView) kids[i]).setTextColor(to[i]);
                    }
                    colorAnim = null;
                }
            }
        });
        colorAnim.start();
    }

    private void cancelSlide() {
        if (slideAnim != null) {
            ValueAnimator a = slideAnim;
            slideAnim = null;
            a.cancel();
        }
    }

    private void cancelColorAnim() {
        if (colorAnim != null) {
            ValueAnimator a = colorAnim;
            colorAnim = null;
            a.cancel();
        }
    }

    // ------------------------------------------------------------------ drawing

    @Override
    protected void dispatchDraw(Canvas canvas) {
        if (selectedChild != null) {
            if (!hasPill && selectedChild.getWidth() > 0) {
                targetRect(selectedChild, pillRect);
                hasPill = pillRect.width() > 0f && pillRect.height() > 0f;
            }
            if (hasPill && !pillRect.isEmpty()) {
                drawSelectedPill(canvas, pressedChild == selectedChild);
            }
        }
        if (pressedChild != null && pressedChild != selectedChild) {
            drawPressedCapsule(canvas, pressedChild);
        }
        super.dispatchDraw(canvas);
    }

    private void drawSelectedPill(Canvas canvas, boolean pressed) {
        tmpRect.set(pillRect);
        if (pressed) tmpRect.inset(dp(1f), dp(1f));
        float radius = tmpRect.height() / 2f;
        if (!pressed) drawSoftShadow(canvas, tmpRect, radius);
        int top = pressed ? pressTop : pillTop;
        int bottom = pressed ? pressBottom : pillBottom;
        int border = pressed ? pressBorder : pillBorder;

        pillPaint.setShader(new LinearGradient(
                tmpRect.left, tmpRect.top, tmpRect.left, tmpRect.bottom,
                top, bottom, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(tmpRect, radius, radius, pillPaint);
        pillPaint.setShader(null);

        borderPaint.setStrokeWidth(Math.max(1f, dp(1f)));
        borderPaint.setColor(border);
        canvas.drawRoundRect(tmpRect, radius, radius, borderPaint);

        // top inner highlight (light pill is already pure white; night gets a soft rim light)
        if (Color.alpha(pillHighlight) > 0) {
            linePaint.setStrokeWidth(dp(1f));
            linePaint.setColor(pillHighlight);
            float pad = radius * 0.78f;
            float y = tmpRect.top + dp(1.4f);
            canvas.drawLine(tmpRect.left + pad, y, tmpRect.right - pad, y, linePaint);
        }
        if (pressed) {
            // recessed top inner shade so the pressed capsule reads as pressed into the tray
            linePaint.setStrokeWidth(dp(1f));
            linePaint.setColor(Color.argb(0x16, 0, 0, 0));
            float pad = radius * 0.78f;
            float y = tmpRect.top + dp(1.1f);
            canvas.drawLine(tmpRect.left + pad, y, tmpRect.right - pad, y, linePaint);
        }
    }

    private void drawPressedCapsule(Canvas canvas, View child) {
        tmpRect.set(child.getLeft() + dp(PILL_SIDE_DP), child.getTop(),
                child.getRight() - dp(PILL_SIDE_DP), child.getBottom());
        float inset = Math.max(dp(PILL_INSET_DP), (child.getHeight() - dp(37f)) / 2f);
        tmpRect.top += inset;
        tmpRect.bottom -= inset;
        tmpRect.inset(dp(1f), dp(1f));
        float radius = tmpRect.height() / 2f;
        pillPaint.setShader(new LinearGradient(
                tmpRect.left, tmpRect.top, tmpRect.left, tmpRect.bottom,
                pressTop, pressBottom, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(tmpRect, radius, radius, pillPaint);
        pillPaint.setShader(null);
        borderPaint.setStrokeWidth(Math.max(1f, dp(1f)));
        borderPaint.setColor(pressBorder);
        canvas.drawRoundRect(tmpRect, radius, radius, borderPaint);
    }

    private void drawSoftShadow(Canvas canvas, RectF r, float radius) {
        int a = Color.alpha(shadowColor);
        int red = Color.red(shadowColor);
        int green = Color.green(shadowColor);
        int blue = Color.blue(shadowColor);
        for (int i = 3; i >= 1; i--) {
            float e = dp(0.9f) * i;
            shadowRect.set(r.left - e, r.top - e + dp(1.4f), r.right + e, r.bottom + e + dp(1.4f));
            shadowPaint.setColor(Color.argb(a / (i * 2 + 1), red, green, blue));
            canvas.drawRoundRect(shadowRect, radius + e, radius + e, shadowPaint);
        }
    }

    // ------------------------------------------------------------------ static drawables

    /**
     * Category strip background: a subtle vertical surface gradient plus a 1dp bottom hairline
     * (and a faint top rim in the dark palette) so the bar reads as a milled tray.
     */
    public static Drawable barBackground(final Context ctx) {
        return new Drawable() {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

            @Override
            public void draw(Canvas canvas) {
                Rect b = getBounds();
                if (b.width() <= 0 || b.height() <= 0) return;
                float d = ctx.getResources().getDisplayMetrics().density;
                float line = Math.max(1f, d);
                paint.setStyle(Paint.Style.FILL);
                paint.setShader(new LinearGradient(
                        b.left, b.top, b.left, b.bottom,
                        RssColors.tabBarTop(ctx), RssColors.tabBarBottom(ctx),
                        Shader.TileMode.CLAMP));
                canvas.drawRect(b, paint);
                paint.setShader(null);
                int topRim = RssColors.tabBarHighlight(ctx);
                if (Color.alpha(topRim) > 0) {
                    paint.setColor(topRim);
                    canvas.drawRect(b.left, b.top, b.right, b.top + line, paint);
                }
                paint.setColor(RssColors.tabBarLine(ctx));
                canvas.drawRect(b.left, b.bottom - line, b.right, b.bottom, paint);
            }

            @Override
            public void setAlpha(int alpha) {
            }

            @Override
            public void setColorFilter(ColorFilter colorFilter) {
            }

            @Override
            public int getOpacity() {
                return PixelFormat.TRANSLUCENT;
            }
        };
    }

    /**
     * Inset capsule behind the pinned "未读" toggle: debossed light pill when off, accent
     * raised pill (accent → pressed accent, white label) when on.
     */
    public static Drawable toggleBackground(Context ctx, boolean on) {
        float d = ctx.getResources().getDisplayMetrics().density;
        GradientDrawable capsule = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                on ? new int[]{RssColors.accent(ctx), RssColors.accentPressed(ctx)}
                        : new int[]{RssColors.tabPillTop(ctx), RssColors.tabPillBottom(ctx)});
        capsule.setCornerRadius(15f * d);
        capsule.setStroke(Math.max(1, Math.round(d)),
                on ? RssColors.accentPressed(ctx) : RssColors.tabPillBorder(ctx));
        // The toggle sits in the narrowed right gutter of the bar; paint the same strip
        // surface underneath so the gradient / hairline run continuously behind it.
        LayerDrawable layer = new LayerDrawable(
                new Drawable[]{barBackground(ctx), capsule});
        layer.setLayerInset(1, Math.round(5f * d), Math.round(9f * d),
                Math.round(5f * d), Math.round(9f * d));
        return layer;
    }
}

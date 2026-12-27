package com.smartisan.reader.rss;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.text.InputType;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.smartisan.reader.R;

/**
 * Smartisan-style dialogs (alert / input / action menu) with a code-drawn rounded
 * card (12dp radius + soft shadow + hairline border) that adapts to light and dark.
 */
public final class RssDialog {

    /** v7.2c: true when the dialog is hosted by the narrow phone-shaped overlay panel. */
    static boolean isPanel(Context ctx) {
        return ctx instanceof Activity && RssLandscape.isLeftPanel((Activity) ctx);
    }

    /** v7.2d: compact dialog text metrics only when the panel itself is <330dp wide. */
    static boolean isCompactPanel(Context ctx) {
        return ctx instanceof Activity && RssLandscape.isCompactPanel((Activity) ctx);
    }

    public interface OnConfirm {
        void onConfirm();
    }

    public interface OnInput {
        void onPositive(String text);

        void onNeutral();
    }

    public interface OnMenu {
        void onItem(int which);
    }

    /** v4.4: callback for multi-field dialogs (feed editor / category picker). */
    public interface OnFields {
        void onFields(String[] values);
    }

    /** v4.6: multi-field dialog with an optional trailing checkbox row. */
    public interface OnFieldsChecked {
        void onFields(String[] values, boolean checked);
    }

    /** v4.7: lets a field row update its own displayed value from outside the dialog. */
    public interface FieldSetter {
        void set(String value);
    }

    /** v4.7: a field row that opens a picker instead of the keyboard (e.g. 分类). */
    public interface OnFieldClick {
        void onClick(int index, FieldSetter setter);
    }

    private RssDialog() {
    }

    static int dp(Context ctx, float v) {
        return (int) (ctx.getResources().getDisplayMetrics().density * v + 0.5f);
    }

    static StateListDrawable pressBg(Context ctx, int radiusDp) {
        float r = dp(ctx, radiusDp);
        GradientDrawable pressed = new GradientDrawable();
        pressed.setColor(RssColors.dialogItemPressed(ctx));
        pressed.setCornerRadius(r);
        GradientDrawable normal = new GradientDrawable();
        normal.setColor(0x00000000);
        normal.setCornerRadius(r);
        StateListDrawable sd = new StateListDrawable();
        sd.addState(new int[]{android.R.attr.state_pressed}, pressed);
        sd.addState(new int[]{android.R.attr.state_focused}, pressed);
        sd.addState(new int[]{}, normal);
        return sd;
    }

    /**
     * Card background: rounded rect (v5.6.19: shared 14dp card radius) + hairline border from
     * the dialog surface / divider tokens. Hairline only: the soft halo is painted by the
     * dialog's outer HaloFrame, see {@link #wrapInMargin}.
     */
    private static Drawable cardBg(Context ctx) {
        float d = ctx.getResources().getDisplayMetrics().density;
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setCornerRadius(14f * d);
        gd.setColor(RssColors.dialogBg(ctx));
        gd.setStroke(Math.max(1, Math.round(0.5f * d)), RssColors.divider(ctx));
        return gd;
    }

    static LinearLayout card(Context ctx) {
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundDrawable(cardBg(ctx));
        // v5.6.40: compact shared dialog metrics — every dialog uses the same 16dp side
        // gutter and 12dp top/bottom so titles, copy, inputs, dividers and actions line up.
        // v7.2c: inside the narrow overlay panel the gutter tightens to 12dp.
        int hpad = dp(ctx, isCompactPanel(ctx) ? 12 : 16);
        int vpad = dp(ctx, 12);
        card.setPadding(hpad, vpad, hpad, vpad);
        return card;
    }

    static TextView titleView(Context ctx, String title, boolean centered) {
        TextView tv = new TextView(ctx);
        tv.setText(title);
        tv.setTextSize(17f);
        tv.setTextColor(RssColors.dialogTitle(ctx));
        tv.getPaint().setFakeBoldText(true);
        if (centered) {
            tv.setGravity(Gravity.CENTER);
            tv.setMaxLines(2);
            tv.setEllipsize(TextUtils.TruncateAt.END);
            tv.setPadding(dp(ctx, 4), dp(ctx, 2), dp(ctx, 4), dp(ctx, 10));
        } else {
            tv.setPadding(dp(ctx, 0), dp(ctx, 2), dp(ctx, 0), dp(ctx, 8));
        }
        return tv;
    }

    private static TextView messageView(Context ctx, String message) {
        TextView tv = new TextView(ctx);
        tv.setText(message);
        tv.setTextSize(15f);
        tv.setTextColor(RssColors.dialogMessage(ctx));
        tv.setLineSpacing(dp(ctx, 3), 1f);
        tv.setPadding(dp(ctx, 0), dp(ctx, 0), dp(ctx, 0), dp(ctx, 12));
        return tv;
    }

    static EditText inputView(Context ctx, String hint, String initial, int inputType) {
        EditText et = new EditText(ctx);
        et.setHint(hint);
        et.setText(initial == null ? "" : initial);
        et.setSingleLine(true);
        et.setInputType(inputType);
        et.setTextSize(15f);
        et.setTextColor(RssColors.dialogInputText(ctx));
        et.setHintTextColor(RssColors.dialogInputHint(ctx));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(RssColors.dialogInputBg(ctx));
        bg.setCornerRadius(dp(ctx, 8));
        et.setBackgroundDrawable(bg);
        et.setPadding(dp(ctx, 12), dp(ctx, 9), dp(ctx, 12), dp(ctx, 9));
        if (Build.VERSION.SDK_INT >= 21) {
            et.setShowSoftInputOnFocus(true);
        }
        return et;
    }

    static LinearLayout buttonRow(Context ctx) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        row.setPadding(dp(ctx, 0), dp(ctx, 6), dp(ctx, 0), dp(ctx, 2));
        return row;
    }

    static TextView button(Context ctx, String text, int color) {
        TextView b = new TextView(ctx);
        b.setText(text);
        // v7.2c: narrow panel — three-action rows (确定 / 取消 / 搜索订阅源) keep every
        // label on one line with a slightly smaller label and tighter side padding.
        boolean compact = isCompactPanel(ctx);
        b.setTextSize(compact ? 13.5f : 15f);
        b.setSingleLine(true);
        b.setGravity(Gravity.CENTER);
        b.setTextColor(color);
        b.setPadding(dp(ctx, compact ? 8 : 12), dp(ctx, 7), dp(ctx, compact ? 8 : 12), dp(ctx, 7));
        b.setMinHeight(dp(ctx, 32));
        b.setClickable(true);
        b.setFocusable(true);
        b.setBackgroundDrawable(pressBg(ctx, 8));
        return b;
    }

    static View divider(Context ctx, int left, int right) {
        View v = new View(ctx);
        v.setBackgroundColor(RssColors.dialogDivider(ctx));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(ctx, 0.5f)));
        lp.leftMargin = dp(ctx, left);
        lp.rightMargin = dp(ctx, right);
        v.setLayoutParams(lp);
        return v;
    }

    static Dialog show(Activity activity, View content, boolean withKeyboard) {
        return show(activity, content, withKeyboard, 0.45f);
    }

    /**
     * v5.6.45: same builder with a caller-chosen dim amount, used by the large feed home
     * sheet (a slightly deeper dim so the card reads as a floating sheet above the page).
     *
     * v7.2aq: every dialog is centred on the whole display in landscape, including dialogs
     * hosted by a left-edge landscape panel (manage / settings / feed sheet): the old
     * left-panel x offset is gone, so menus, confirmations, editors and the add-subscription
     * card all appear in the same place — the middle of the interface — while panel-hosted
     * cards keep their portrait-like width (the panel width).
     */
    public static Dialog show(Activity activity, View content, boolean withKeyboard, float dimAmount) {
        Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(content);
        dialog.setCanceledOnTouchOutside(true);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(0));
            window.setFormat(android.graphics.PixelFormat.TRANSLUCENT);
            window.setGravity(Gravity.CENTER);
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            WindowManager.LayoutParams lp = window.getAttributes();
            // v7.2b: keep the dialog at its portrait width in landscape — the window is
            // capped to the screen's short edge and centred, so cards are not stretched
            // across a wide landscape screen (portrait width is unchanged).
            int cap = 0;
            try {
                DisplayMetrics dm = activity.getResources().getDisplayMetrics();
                if (RssLandscape.isLeftPanel(activity)) {
                    // v7.2c: inside the phone-shaped overlay panel a dialog matches the panel
                    // width; v7.2aq: it stays centred on the screen (x = 0) like every other
                    // landscape dialog instead of being shifted onto the left panel.
                    cap = RssLandscape.panelWidth(activity);
                } else {
                    cap = Math.min(dm.widthPixels, dm.heightPixels);
                }
            } catch (Throwable ignored) {
            }
            lp.width = cap > 0 ? cap : WindowManager.LayoutParams.MATCH_PARENT;
            lp.x = 0;
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            lp.dimAmount = dimAmount;
            window.setAttributes(lp);
            if (withKeyboard) {
                window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                        | WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
            }
        }
        dialog.show();
        return dialog;
    }

    /**
     * v7.2ak: centred card like {@link #show(Activity, View, boolean)}, but the soft keyboard
     * stays down on open and only rises when the user taps a field. The add-feed dialog uses
     * this so its curated recommendation list is fully visible instead of half hidden by the
     * IME; the window still resizes above the keyboard once typing starts.
     */
    static Dialog showKeyboardOnDemand(Activity activity, View content) {
        Dialog dialog = show(activity, content, false, 0.45f);
        try {
            Window w = dialog.getWindow();
            if (w != null) {
                w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            }
        } catch (Throwable ignored) {
        }
        return dialog;
    }

    /**
     * v5.6.39: wrapper that keeps the dialog's side gutter and paints the card's soft halo
     * itself instead of relying on the platform elevation shadow. The platform shadow is
     * tied to the card RenderNode and gets clipped into a hard straight edge by the
     * WRAP_CONTENT dialog window, and its light falls almost only to the bottom/right, so the
     * transition looked abrupt. Here the halo is rendered once into a half-resolution bitmap
     * on a software canvas (where setShadowLayer works) and drawn under the card, matching
     * the settings-page CardBox recipe — a soft, even spread on all four sides.
     */
    private static final class HaloFrame extends FrameLayout {
        private static final int HALO_BLUR = 16;        // dp blur spread
        private static final int HALO_DY = 3;           // dp downward bias
        private static final int HALO_LIGHT = 0x30000000; // 19% black (light)
        private static final int HALO_DARK = 0x66000000;  // 40% black (night)

        private final Paint haloPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final RectF rect = new RectF();
        private final float radius;
        private final int surfaceColor;
        private final int shadowColor;
        private final float blur;
        private final float drop;
        private Bitmap haloCache;
        private int cacheW, cacheH;

        HaloFrame(Context ctx) {
            super(ctx);
            radius = dp(ctx, 14);
            surfaceColor = RssColors.dialogBg(ctx);
            shadowColor = RssColors.isNight(ctx) ? HALO_DARK : HALO_LIGHT;
            blur = dp(ctx, HALO_BLUR);
            drop = dp(ctx, HALO_DY);
            setWillNotDraw(false);
        }

        private Bitmap buildHalo(int w, int h, int pl, int pt, int pr, int pb) {
            float s = 0.5f;
            int bw = Math.max(1, (int) Math.ceil(w * s));
            int bh = Math.max(1, (int) Math.ceil(h * s));
            Bitmap bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            c.scale(bw / (float) w, bh / (float) h);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(surfaceColor);
            // v5.6.41: this is a software Canvas (it works on every API level), so no
            // API 21 guard — the halo is no longer lost on Android 4.x (minSdk 17).
            p.setShadowLayer(blur, 0f, drop, shadowColor);
            rect.set(pl, pt, w - pr, h - pb);
            c.drawRoundRect(rect, radius, radius, p);
            // v5.6.45: keep only the soft shadow in the wrapper. The opaque surface fill was
            // only the seed for setShadowLayer; leaving it under the card made a light
            // under-fill peek out along anti-aliased edges (e.g. a pale fringe on a photo
            // cover's rounded corners). The card paints its own surface on top.
            p.clearShadowLayer();
            p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
            c.drawRoundRect(rect, radius, radius, p);
            return bmp;
        }

        @Override
        protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            if (haloCache != null) {
                haloCache.recycle();
                haloCache = null;
            }
        }

        @Override
        protected void onDraw(Canvas c) {
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            if (haloCache == null || cacheW != w || cacheH != h) {
                if (haloCache != null) haloCache.recycle();
                haloCache = buildHalo(w, h, getPaddingLeft(), getPaddingTop(),
                        getPaddingRight(), getPaddingBottom());
                cacheW = w;
                cacheH = h;
            }
            c.drawBitmap(haloCache, null, new RectF(0, 0, w, h), haloPaint);
        }
    }

    public static View wrapInMargin(Context ctx, View card, float marginDp) {
        HaloFrame outer = new HaloFrame(ctx);
        // v7.2c: inside the narrow phone-shaped overlay panel the 24dp side gutter is
        // halved so dialogs keep a comfortable text column instead of wrapping every item.
        if (marginDp > 12f && isPanel(ctx)) {
            marginDp = 12f;
        }
        // Visible card edge keeps the 24dp side gutter; the vertical padding gives the halo
        // (16dp blur + 3dp drop) room to fade out completely inside the dialog window.
        int hpad = dp(ctx, marginDp);
        int vpad = dp(ctx, 22);
        outer.setPadding(hpad, vpad, hpad, vpad);
        outer.setClipToPadding(false);
        outer.setClipChildren(false);
        outer.addView(card, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return outer;
    }

    /** Title + message + [cancel] [positive]. */
    public static Dialog showConfirm(final Activity activity, String title, String message,
                                     String positiveText, String negativeText, boolean danger,
                                     final OnConfirm callback) {
        if (activity == null || activity.isFinishing()) return null;
        LinearLayout card = card(activity);
        if (!TextUtils.isEmpty(title)) card.addView(titleView(activity, title, false));
        if (!TextUtils.isEmpty(message)) card.addView(messageView(activity, message));

        final Dialog[] holder = new Dialog[1];
        LinearLayout row = buttonRow(activity);
        if (!TextUtils.isEmpty(negativeText)) {
            TextView cancel = button(activity, negativeText, RssColors.dialogMessage(activity));
            cancel.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (holder[0] != null) holder[0].dismiss();
                }
            });
            row.addView(cancel);
        }
        TextView ok = button(activity, TextUtils.isEmpty(positiveText) ? "确定" : positiveText,
                danger ? RssColors.danger(activity) : RssColors.dialogAction(activity));
        ok.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
                if (callback != null) callback.onConfirm();
            }
        });
        row.addView(ok);
        card.addView(row);
        holder[0] = show(activity, wrapInMargin(activity, card, 24f), false);
        return holder[0];
    }

    /** Title + input + [neutral] [cancel] [positive]. */
    public static Dialog showInput(final Activity activity, String title, String hint,
                                   String initial, int inputType, String positiveText,
                                   String neutralText, final OnInput callback) {
        return showInputInternal(activity, title, hint, initial, inputType, positiveText,
                neutralText, callback, false);
    }

    /**
     * v4.3: multi-line variant used for the AI summary prompt: roomy EditText that wraps
     * long Chinese text, keeps the keyboard open, and scrolls inside the dialog.
     */
    public static Dialog showLongInput(final Activity activity, String title, String hint,
                                       String initial, String positiveText, String neutralText,
                                       final OnInput callback) {
        return showInputInternal(activity, title, hint, initial, InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE, positiveText, neutralText, callback, true);
    }

    private static Dialog showInputInternal(final Activity activity, String title, String hint,
                                            String initial, int inputType, String positiveText,
                                            String neutralText, final OnInput callback, boolean multiline) {
        if (activity == null || activity.isFinishing()) return null;
        LinearLayout card = card(activity);
        card.addView(titleView(activity, title, false));

        final EditText et = inputView(activity, hint, initial, inputType);
        if (multiline) {
            et.setSingleLine(false);
            et.setInputType(inputType);
            et.setMinLines(4);
            et.setMaxLines(8);
            et.setGravity(Gravity.TOP | Gravity.START);
            et.setLineSpacing(dp(activity, 3), 1f);
            et.setVerticalScrollBarEnabled(true);
        }
        LinearLayout inputWrap = new LinearLayout(activity);
        inputWrap.setOrientation(LinearLayout.VERTICAL);
        inputWrap.setPadding(0, dp(activity, 2), 0, dp(activity, 8));
        inputWrap.addView(et, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        card.addView(inputWrap);

        LinearLayout row = buttonRow(activity);
        final Dialog[] holder = new Dialog[1];
        if (!TextUtils.isEmpty(neutralText)) {
            TextView neutral = button(activity, neutralText, RssColors.dialogMessage(activity));
            neutral.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (holder[0] != null) holder[0].dismiss();
                    if (callback != null) callback.onNeutral();
                }
            });
            row.addView(neutral);
        }
        TextView cancel = button(activity, activity.getString(R.string.cancel),
                RssColors.dialogMessage(activity));
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
            }
        });
        row.addView(cancel);
        TextView ok = button(activity, TextUtils.isEmpty(positiveText)
                ? activity.getString(R.string.confirm) : positiveText, RssColors.dialogAction(activity));
        ok.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
                String text = et.getText() == null ? "" : et.getText().toString().trim();
                if (callback != null) callback.onPositive(text);
            }
        });
        row.addView(ok);
        card.addView(row);

        Dialog dialog = show(activity, wrapInMargin(activity, card, 24f), true);
        holder[0] = dialog;
        et.requestFocus();
        if (et.getText() != null) {
            try {
                et.setSelection(et.getText().length());
            } catch (Throwable ignored) {
            }
        }
        return dialog;
    }

    /**
     * v4.4: multi-field form (label + single-line input per row), e.g. editing a feed's
     * title, URL and category in one Smartisan-style card.
     */
    public static Dialog showFields(final Activity activity, String title, String[] labels,
                                    String[] hints, String[] initial, int[] inputTypes,
                                    String positiveText, String neutralText, final OnFields callback) {
        return showFieldsChecked(activity, title, labels, hints, initial, inputTypes, null, false,
                positiveText, neutralText, callback == null ? null : new OnFieldsChecked() {
                    @Override
                    public void onFields(String[] values, boolean checked) {
                        callback.onFields(values);
                    }
                });
    }

    /**
     * v4.6: multi-field form with an optional checkbox row at the bottom.
     */
    public static Dialog showFieldsChecked(final Activity activity, String title, String[] labels,
                                           String[] hints, String[] initial, int[] inputTypes,
                                           String checkLabel, boolean checkInitial,
                                           String positiveText, String neutralText,
                                           final OnFieldsChecked callback) {
        return showFieldsChecked(activity, title, labels, hints, initial, inputTypes, checkLabel, checkInitial,
                positiveText, neutralText, callback, null);
    }

    /**
     * v4.7: same as above with per-field click hooks. A field that has a click hook is shown
     * as a read-only row (no keyboard) and reports taps to {@code fieldClick}.
     */
    public static Dialog showFieldsChecked(final Activity activity, String title, String[] labels,
                                           String[] hints, String[] initial, int[] inputTypes,
                                           String checkLabel, boolean checkInitial,
                                           String positiveText, String neutralText,
                                           final OnFieldsChecked callback,
                                           final OnFieldClick fieldClick) {
        if (activity == null || activity.isFinishing() || labels == null) return null;
        LinearLayout card = card(activity);
        if (!TextUtils.isEmpty(title)) card.addView(titleView(activity, title, false));

        final int n = labels.length;
        final EditText[] edits = new EditText[n];
        LinearLayout wrap = new LinearLayout(activity);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(0, dp(activity, 2), 0, dp(activity, 8));
        for (int i = 0; i < n; i++) {
            TextView label = new TextView(activity);
            label.setText(labels[i]);
            label.setTextSize(12.5f);
            label.setTextColor(RssColors.meta(activity));
            LinearLayout.LayoutParams lpLabel = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) lpLabel.topMargin = dp(activity, 8);
            wrap.addView(label, lpLabel);

            String init = initial != null && i < initial.length ? initial[i] : null;
            String hint = hints != null && i < hints.length ? hints[i] : null;
            int type = inputTypes != null && i < inputTypes.length ? inputTypes[i] : InputType.TYPE_CLASS_TEXT;
            EditText et = inputView(activity, hint, init, type);
            edits[i] = et;
            LinearLayout.LayoutParams lpEdit = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lpEdit.topMargin = dp(activity, 4);
            wrap.addView(et, lpEdit);
        }
        // v4.7: tap-to-pick rows (e.g. 分类) replace the free-text input with a read-only row
        final FieldSetter[] setters = new FieldSetter[n];
        if (fieldClick != null) {
            for (int i = 0; i < n; i++) {
                final int idx = i;
                final EditText et = edits[i];
                final FieldSetter setter = new FieldSetter() {
                    @Override
                    public void set(String value) {
                        if (et != null) {
                            et.setText(value == null ? "" : value);
                            if (et.getText() != null) {
                                try {
                                    et.setSelection(et.getText().length());
                                } catch (Throwable ignored) {
                                }
                            }
                        }
                    }
                };
                setters[i] = setter;
                // The picker row keeps an EditText underneath so the value round-trips through
                // the same values[] array, but taps open the picker instead of the keyboard.
                final boolean[] isPick = new boolean[]{false};
                et.setFocusable(false);
                et.setFocusableInTouchMode(false);
                et.setClickable(true);
                et.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        fieldClick.onClick(idx, setter);
                    }
                });
                // only fields that actually react become non-editable; the rest keep normal input
                if (idx == 2 && labels.length >= 3) {
                    et.setCursorVisible(false);
                } else {
                    et.setFocusable(true);
                    et.setFocusableInTouchMode(true);
                    et.setCursorVisible(true);
                    et.setOnClickListener(null);
                }
            }
        }
        card.addView(wrap);

        final boolean[] checked = new boolean[]{checkInitial};
        if (!TextUtils.isEmpty(checkLabel)) {
            final LinearLayout checkRow = new LinearLayout(activity);
            checkRow.setOrientation(LinearLayout.HORIZONTAL);
            checkRow.setGravity(Gravity.CENTER_VERTICAL);
            checkRow.setPadding(dp(activity, 10), dp(activity, 6), dp(activity, 10), dp(activity, 6));
            checkRow.setClickable(true);
            checkRow.setFocusable(true);
            checkRow.setBackgroundDrawable(pressBg(activity, 8));

            final TextView box = new TextView(activity);
            box.setTextSize(15f);
            box.setGravity(Gravity.CENTER);
            box.setWidth(dp(activity, 26));
            box.setHeight(dp(activity, 26));
            final Runnable paint = new Runnable() {
                @Override
                public void run() {
                    GradientDrawable g = new GradientDrawable();
                    g.setCornerRadius(dp(activity, 8));
                    if (checked[0]) {
                        g.setColor(RssColors.accent(activity));
                        box.setText("✓");
                        box.setTextColor(0xffffffff);
                    } else {
                        g.setColor(0x00000000);
                        g.setStroke(Math.max(1, dp(activity, 1)), RssColors.dialogInputHint(activity));
                        box.setText("");
                    }
                    box.setBackgroundDrawable(g);
                }
            };
            paint.run();
            checkRow.addView(box, new LinearLayout.LayoutParams(dp(activity, 26), dp(activity, 26)));

            TextView label = new TextView(activity);
            label.setText(checkLabel);
            label.setTextSize(14.5f);
            label.setTextColor(RssColors.dialogTitle(activity));
            LinearLayout.LayoutParams lpLabel = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lpLabel.leftMargin = dp(activity, 12);
            checkRow.addView(label, lpLabel);

            checkRow.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    checked[0] = !checked[0];
                    paint.run();
                }
            });
            LinearLayout.LayoutParams lpCheck = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            card.addView(checkRow, lpCheck);
        }

        LinearLayout row = buttonRow(activity);
        final Dialog[] holder = new Dialog[1];
        if (!TextUtils.isEmpty(neutralText)) {
            TextView neutral = button(activity, neutralText, RssColors.dialogMessage(activity));
            neutral.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (holder[0] != null) holder[0].dismiss();
                    if (callback != null) {
                        String[] out = new String[n];
                        for (int i = 0; i < n; i++) out[i] = edits[i].getText() == null ? "" : edits[i].getText().toString().trim();
                        callback.onFields(out, checked[0]);
                    }
                }
            });
            row.addView(neutral);
        }
        TextView cancel = button(activity, activity.getString(R.string.cancel), RssColors.dialogMessage(activity));
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
            }
        });
        row.addView(cancel);
        TextView ok = button(activity, TextUtils.isEmpty(positiveText)
                ? activity.getString(R.string.confirm) : positiveText, RssColors.dialogAction(activity));
        ok.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
                if (callback != null) {
                    String[] out = new String[n];
                    for (int i = 0; i < n; i++) out[i] = edits[i].getText() == null ? "" : edits[i].getText().toString().trim();
                    callback.onFields(out, checked[0]);
                }
            }
        });
        row.addView(ok);
        card.addView(row);

        Dialog dialog = show(activity, wrapInMargin(activity, card, 24f), true);
        holder[0] = dialog;
        if (n > 0 && edits[0] != null && edits[0].isFocusable()) {
            edits[0].requestFocus();
            if (edits[0].getText() != null) {
                try {
                    edits[0].setSelection(edits[0].getText().length());
                } catch (Throwable ignored) {
                }
            }
        }
        return dialog;
    }

    /** v4.4: single-choice menu with a leading check mark on the selected entry. */
    public static Dialog showMenuChecked(final Activity activity, String title, final String[] items,
                                         int checkedIndex, final OnMenu callback) {
        if (activity == null || activity.isFinishing() || items == null || items.length == 0) return null;
        LinearLayout card = card(activity);
        if (!TextUtils.isEmpty(title)) {
            card.addView(titleView(activity, title, true));
            card.addView(divider(activity, 0, 0));
        }
        final Dialog[] holder = new Dialog[1];
        for (int i = 0; i < items.length; i++) {
            final int which = i;
            TextView item = new TextView(activity);
            item.setText((i == checkedIndex ? "✓  " : "") + items[i]);
            boolean compact = isCompactPanel(activity);
            item.setTextSize(compact ? 15f : 16f);
            item.setGravity(Gravity.CENTER);
            item.setTextColor(i == checkedIndex ? RssColors.dialogAction(activity) : RssColors.dialogTitle(activity));
            item.setPadding(dp(activity, compact ? 10 : 16), dp(activity, 12),
                    dp(activity, compact ? 10 : 16), dp(activity, 12));
            item.setClickable(true);
            item.setFocusable(true);
            item.setBackgroundDrawable(pressBg(activity, 0));
            item.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (holder[0] != null) holder[0].dismiss();
                    if (callback != null) callback.onItem(which);
                }
            });
            card.addView(item, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            if (i < items.length - 1) card.addView(divider(activity, 0, 0));
        }

        Dialog dialog = show(activity, wrapInMargin(activity, card, 24f), false);
        holder[0] = dialog;
        return dialog;
    }

    /** Smartisan action sheet: centered title, then stacked full-width items. */
    public static Dialog showMenu(final Activity activity, String title, final String[] items,
                                  int dangerIndex, final OnMenu callback) {
        if (activity == null || activity.isFinishing() || items == null || items.length == 0) return null;
        LinearLayout card = card(activity);
        if (!TextUtils.isEmpty(title)) {
            card.addView(titleView(activity, title, true));
            card.addView(divider(activity, 0, 0));
        }
        final Dialog[] holder = new Dialog[1];
        for (int i = 0; i < items.length; i++) {
            final int which = i;
            TextView item = new TextView(activity);
            item.setText(items[i]);
            boolean compact = isCompactPanel(activity);
            item.setTextSize(compact ? 15f : 16f);
            item.setGravity(Gravity.CENTER);
            item.setTextColor(i == dangerIndex ? RssColors.danger(activity) : RssColors.dialogTitle(activity));
            item.setPadding(dp(activity, compact ? 10 : 16), dp(activity, 12),
                    dp(activity, compact ? 10 : 16), dp(activity, 12));
            item.setClickable(true);
            item.setFocusable(true);
            item.setBackgroundDrawable(pressBg(activity, 0));
            item.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (holder[0] != null) holder[0].dismiss();
                    if (callback != null) callback.onItem(which);
                }
            });
            card.addView(item, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            if (i < items.length - 1) card.addView(divider(activity, 0, 0));
        }

        Dialog dialog = show(activity, wrapInMargin(activity, card, 24f), false);
        holder[0] = dialog;
        return dialog;
    }
}

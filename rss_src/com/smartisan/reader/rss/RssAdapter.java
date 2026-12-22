package com.smartisan.reader.rss;

import android.content.Context;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.RelativeLayout;
import android.widget.TextView;

import com.smartisan.reader.R;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Adapter for the RSS article list; builds the item views in code to reuse the original styles. */
public class RssAdapter extends BaseAdapter {

    private final Context context;
    private final List<RssItem> items = new ArrayList<>();
    private final int thumbW;
    private final int thumbH;
    private final int marginLeft;
    private final int marginRightNoThumb;
    private final int marginRightWithThumb;
    /** v5.6.45: when true the meta line omits the feed title (used inside a feed's own page). */
    private boolean hideFeedTitle;

    public RssAdapter(Context context) {
        this.context = context;
        this.thumbW = dp(104);
        this.thumbH = dp(72);
        this.marginLeft = dp(18);
        this.marginRightNoThumb = dp(18);
        this.marginRightWithThumb = dp(15 + 104 + 15);
    }

    public void setItems(List<RssItem> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    /** v4.7: appends a page of older articles (pull-up load more). */
    public void appendItems(List<RssItem> list) {
        if (list == null || list.isEmpty()) return;
        items.addAll(list);
        notifyDataSetChanged();
    }

    public List<RssItem> getItems() {
        return items;
    }

    /** v5.6.45: omits the feed title from the meta line (single-feed home sheet). */
    public void setHideFeedTitle(boolean hide) {
        if (hideFeedTitle != hide) {
            hideFeedTitle = hide;
            notifyDataSetChanged();
        }
    }

    @Override
    public int getCount() {
        return items.size();
    }

    @Override
    public Object getItem(int position) {
        return items.get(position);
    }

    @Override
    public long getItemId(int position) {
        return items.get(position).id;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        float scale = RssPrefs.listFontScale(RssPrefs.listFontClass(context));
        boolean night = RssColors.isNight(context);
        Holder h;
        if (convertView == null) {
            convertView = buildView(scale, night);
            h = (Holder) convertView.getTag();
        } else {
            h = (Holder) convertView.getTag();
            // v5.6.27: rebuild the row when the font size OR the theme changed, since the
            // summary / meta colours, dot and row background are baked in at build time.
            if (h.scale != scale || h.night != night) {
                convertView = buildView(scale, night);
                h = (Holder) convertView.getTag();
            }
        }
        RssItem it = items.get(position);
        h.title.setText(it.title == null ? "" : it.title);
        h.title.setTextColor(it.read ? RssColors.titleRead(context) : RssColors.title(context));

        String sum = it.summary == null ? "" : it.summary.trim();
        if (sum.length() == 0 && !TextUtils.isEmpty(it.content)) {
            sum = RssParser.summaryFrom(it.content);
            it.summary = sum;
        }
        h.summary.setText(sum);
        h.summary.setVisibility(sum.length() > 0 ? View.VISIBLE : View.GONE);

        StringBuilder meta = new StringBuilder();
        if (!hideFeedTitle && !TextUtils.isEmpty(it.feedTitle)) meta.append(it.feedTitle);
        String when = formatTime(it.pubTime);
        if (when.length() > 0) {
            if (meta.length() > 0) meta.append(" · ");
            meta.append(when);
        }
        if (!TextUtils.isEmpty(it.author)) {
            if (meta.length() > 0) meta.append(" · ");
            meta.append(it.author);
        }
        h.meta.setText(meta.toString());

        boolean hasThumb = !TextUtils.isEmpty(it.image);
        int right = hasThumb ? marginRightWithThumb : marginRightNoThumb;
        ViewGroup.MarginLayoutParams lp1 = (ViewGroup.MarginLayoutParams) h.title.getLayoutParams();
        if (lp1.rightMargin != right) {
            lp1.rightMargin = right;
            h.title.setLayoutParams(lp1);
        }
        ViewGroup.MarginLayoutParams lp2 = (ViewGroup.MarginLayoutParams) h.summary.getLayoutParams();
        if (lp2.rightMargin != right) {
            lp2.rightMargin = right;
            h.summary.setLayoutParams(lp2);
        }
        ViewGroup.MarginLayoutParams lp3 = (ViewGroup.MarginLayoutParams) h.meta.getLayoutParams();
        if (lp3.rightMargin != right) {
            lp3.rightMargin = right;
            h.meta.setLayoutParams(lp3);
        }
        if (hasThumb) {
            h.thumb.setVisibility(View.VISIBLE);
            ImgLoader.get().load(h.thumb, it.image, thumbW, thumbH);
        } else {
            h.thumb.setVisibility(View.GONE);
            h.thumb.setTag(0x7e500001, null);
        }
        h.dot.setVisibility(it.read ? View.INVISIBLE : View.VISIBLE);
        return convertView;
    }

    private View buildView(float scale, boolean night) {
        RelativeLayout root = new RelativeLayout(context);
        root.setLayoutParams(new AbsListView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        // v5.6.27: resolve the row selector with the current theme (works after in-place switch)
        android.graphics.drawable.Drawable rowBg = RssTheme.drawable(context, R.drawable.list_background_selector);
        if (rowBg != null) {
            root.setBackgroundDrawable(rowBg);
        } else {
            android.graphics.drawable.StateListDrawable sd = new android.graphics.drawable.StateListDrawable();
            sd.addState(new int[]{android.R.attr.state_pressed},
                    new android.graphics.drawable.ColorDrawable(RssColors.pressedBg(context)));
            sd.addState(new int[]{}, new android.graphics.drawable.ColorDrawable(RssColors.pageBg(context)));
            root.setBackgroundDrawable(sd);
        }

        RelativeLayout body = new RelativeLayout(context);
        body.setPadding(marginLeft, dp(16), 0, dp(16));
        root.addView(body, new RelativeLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        ImageView thumb = new ImageView(context);
        thumb.setId(R.id.big_thumbnail);
        thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
        // v5.3.4: rounded corners on list thumbnails; the placeholder is rounded too so the
        // loading state matches the final look. v5.6.19: 8dp (shared control radius).
        // v5.6.19: shared 8dp control radius (matches the settings preview thumbnails).
        ImgLoader.round(thumb, dp(8));
        ImgLoader.roundPlaceholder(thumb, dp(8), RssColors.thumbPlaceholder(context));
        RelativeLayout.LayoutParams lpThumb = new RelativeLayout.LayoutParams(thumbW, thumbH);
        lpThumb.addRule(RelativeLayout.ALIGN_PARENT_RIGHT);
        lpThumb.addRule(RelativeLayout.ALIGN_PARENT_TOP);
        lpThumb.rightMargin = dp(15);
        body.addView(thumb, lpThumb);

        TextView title = new TextView(context);
        title.setId(R.id.title);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f * scale);
        title.setTextColor(RssColors.title(context));
        title.setMaxLines(2);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setLineSpacing(dp(5) * scale, 1f);
        title.setIncludeFontPadding(false);
        RelativeLayout.LayoutParams lpTitle = new RelativeLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpTitle.addRule(RelativeLayout.ALIGN_PARENT_LEFT);
        lpTitle.addRule(RelativeLayout.ALIGN_PARENT_TOP);
        lpTitle.rightMargin = marginRightNoThumb;
        body.addView(title, lpTitle);

        TextView summary = new TextView(context);
        summary.setId(R.id.content);
        summary.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f * scale);
        summary.setTextColor(RssColors.summary(context));
        summary.setMaxLines(2);
        summary.setEllipsize(TextUtils.TruncateAt.END);
        summary.setLineSpacing(dp(4) * scale, 1f);
        summary.setIncludeFontPadding(false);
        RelativeLayout.LayoutParams lpSum = new RelativeLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpSum.addRule(RelativeLayout.ALIGN_PARENT_LEFT);
        lpSum.addRule(RelativeLayout.BELOW, title.getId());
        lpSum.rightMargin = marginRightNoThumb;
        lpSum.topMargin = dp(6);
        body.addView(summary, lpSum);

        TextView meta = new TextView(context);
        meta.setId(R.id.author);
        meta.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f * scale);
        meta.setTextColor(RssColors.meta(context));
        meta.setSingleLine(true);
        meta.setEllipsize(TextUtils.TruncateAt.END);
        RelativeLayout.LayoutParams lpMeta = new RelativeLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpMeta.addRule(RelativeLayout.ALIGN_PARENT_LEFT);
        lpMeta.addRule(RelativeLayout.BELOW, summary.getId());
        lpMeta.rightMargin = marginRightNoThumb;
        lpMeta.topMargin = dp(8);
        body.addView(meta, lpMeta);

        View dot = new View(context);
        android.graphics.drawable.GradientDrawable gd = new android.graphics.drawable.GradientDrawable();
        gd.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        gd.setColor(RssColors.accent(context));
        dot.setBackgroundDrawable(gd);
        RelativeLayout.LayoutParams lpDot = new RelativeLayout.LayoutParams(dp(7), dp(7));
        lpDot.addRule(RelativeLayout.ALIGN_PARENT_LEFT);
        lpDot.addRule(RelativeLayout.BELOW, meta.getId());
        lpDot.leftMargin = 0;
        lpDot.topMargin = dp(8);
        body.addView(dot, lpDot);

        Holder h = new Holder();
        h.title = title;
        h.summary = summary;
        h.meta = meta;
        h.thumb = thumb;
        h.dot = dot;
        h.scale = scale;
        h.night = night;
        root.setTag(h);
        return root;
    }

    private static class Holder {
        TextView title;
        TextView summary;
        TextView meta;
        ImageView thumb;
        View dot;
        float scale;
        boolean night;
    }

    private int dp(float v) {
        return (int) (context.getResources().getDisplayMetrics().density * v + 0.5f);
    }

    private static final ThreadLocal<SimpleDateFormat[]> TIME_FORMATS = new ThreadLocal<SimpleDateFormat[]>() {
        @Override
        protected SimpleDateFormat[] initialValue() {
            return new SimpleDateFormat[]{
                    new SimpleDateFormat("HH:mm", Locale.CHINA),
                    new SimpleDateFormat("MM-dd HH:mm", Locale.CHINA),
                    new SimpleDateFormat("yyyy-MM-dd", Locale.CHINA)
            };
        }
    };

    private static final ThreadLocal<Calendar[]> CAL_PAIR = new ThreadLocal<Calendar[]>() {
        @Override
        protected Calendar[] initialValue() {
            return new Calendar[]{Calendar.getInstance(), Calendar.getInstance()};
        }
    };

    public static String formatTime(long t) {
        return formatTime(t, System.currentTimeMillis());
    }

    /** v5.6.16: explicit "now" overload so the home screen widget (and tests) can format deterministically. */
    public static String formatTime(long t, long now) {
        if (t <= 0) return "";
        long diff = now - t;
        if (diff < 0) diff = 0;
        long min = diff / 60000L;
        if (min < 1) return "刚刚";
        if (min < 60) return min + "分钟前";
        Calendar[] cals = CAL_PAIR.get();
        Calendar c1 = cals[0];
        Calendar c2 = cals[1];
        c1.setTimeInMillis(now);
        c2.setTimeInMillis(t);
        boolean sameYear = c1.get(Calendar.YEAR) == c2.get(Calendar.YEAR);
        boolean isSameDay = sameYear && c1.get(Calendar.DAY_OF_YEAR) == c2.get(Calendar.DAY_OF_YEAR);
        long hour = min / 60;
        if (hour < 24 && isSameDay) return hour + "小时前";
        SimpleDateFormat[] fmts = TIME_FORMATS.get();
        Date d = new Date(t);
        if (isSameDay) return fmts[0].format(d);
        if (sameYear) return fmts[1].format(d);
        return fmts[2].format(d);
    }
}

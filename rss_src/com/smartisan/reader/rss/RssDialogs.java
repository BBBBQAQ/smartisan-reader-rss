package com.smartisan.reader.rss;

import android.app.Activity;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Rect;
import android.net.Uri;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

import com.smartisan.reader.R;

/** Small dialogs used by the RSS UI (add feed, search, article menu, feed menu). */
public class RssDialogs {

    public interface KeywordCallback {
        void onKeyword(String keyword);
    }

    private static final int INPUT_URI = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI;
    private static final int INPUT_TEXT = InputType.TYPE_CLASS_TEXT;

    public static void showAddFeedDialog(final Activity activity, final Runnable onDone) {
        showAddFeedDialog(activity, null, onDone);
    }

    /**
     * v5.4: add a subscription; when {@code category} is non-null the new feed is placed in
     * that category folder directly (used by the folder header "+" action in manage page).
     *
     * v5.5: the dialog now has two modes in one card — paste an RSS / Atom link (the default),
     * or switch to "搜索订阅源" and search public feeds by keyword (Feedly feed search); tapping
     * a result subscribes to it directly into {@code category}.
     */
    public static void showAddFeedDialog(final Activity activity, final String category, final Runnable onDone) {
        if (activity == null || activity.isFinishing()) return;
        final String title = category == null ? "添加订阅" : ("添加到「" + RssStore.displayCategory(category) + "」");
        final Dialog[] holder = new Dialog[1];
        final boolean[] searching = new boolean[]{false};
        final RssFeedSearch.Result[] pendingPick = new RssFeedSearch.Result[]{null};
        final int[] searchSeq = new int[]{0};

        final LinearLayout card = RssDialog.card(activity);
        final View outer = RssDialog.wrapInMargin(activity, card, 24f);
        final TextView titleView = RssDialog.titleView(activity, title, false);
        card.addView(titleView);

        final LinearLayout body = new LinearLayout(activity);
        body.setOrientation(LinearLayout.VERTICAL);
        // v5.6.40: align with the shared 16dp card gutter (no extra 8dp inset).
        body.setPadding(0, RssDialog.dp(activity, 2), 0, RssDialog.dp(activity, 8));
        // v5.6.41: removed the never-populated modeRow (the mode switch lives in the button
        // row); it used to add an empty 8dp strip between the title and the input.

        final EditText input = RssDialog.inputView(activity, "输入 RSS / Atom 链接或网站地址", "",
                INPUT_URI);
        input.setImeOptions(EditorInfo.IME_ACTION_DONE);
        input.setId(0x7e500701);
        body.addView(input, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // v5.6.3: the single-line hint used to be truncated ("…或网站地址自"); keep the hint
        // short enough to show in full and move the auto-discovery explanation to its own line.
        final TextView urlTip = new TextView(activity);
        urlTip.setText("粘贴网站地址会自动发现订阅源");
        urlTip.setTextSize(12.5f);
        urlTip.setTextColor(RssColors.meta(activity));
        urlTip.setPadding(0, RssDialog.dp(activity, 6), 0, 0);
        body.addView(urlTip, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        final TextView searchStatus = new TextView(activity);
        searchStatus.setTextSize(13f);
        searchStatus.setTextColor(RssColors.meta(activity));
        searchStatus.setPadding(0, RssDialog.dp(activity, 8), 0, 0);
        searchStatus.setVisibility(View.GONE);
        body.addView(searchStatus, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        final LinearLayout resultBox = new LinearLayout(activity);
        resultBox.setOrientation(LinearLayout.VERTICAL);
        resultBox.setVisibility(View.GONE);
        final List<RssFeedSearch.Result> results = new ArrayList<RssFeedSearch.Result>();
        final ScrollView scroll = new ScrollView(activity);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(resultBox, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        final LinearLayout.LayoutParams lpScroll = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, RssDialog.dp(activity, 220));
        lpScroll.topMargin = RssDialog.dp(activity, 6);
        // v5.5.1: the result area only takes space when there are results — an empty dialog
        // collapses to title + input + status line + buttons instead of a 220dp blank block.
        scroll.setVisibility(View.GONE);
        body.addView(scroll, lpScroll);
        card.addView(body);
        final LinearLayout row = RssDialog.buttonRow(activity);

        final TextView modeBtn = RssDialog.button(activity, "搜索订阅源", RssColors.dialogAction(activity));
        modeBtn.setId(0x7e500702);
        final TextView cancel = RssDialog.button(activity, activity.getString(R.string.cancel),
                RssColors.dialogMessage(activity));
        final TextView ok = RssDialog.button(activity, activity.getString(R.string.confirm),
                RssColors.dialogAction(activity));
        ok.setId(0x7e500703);

        final Runnable subscribeUrl = new Runnable() {
            @Override
            public void run() {
                final String url = input.getText() == null ? "" : input.getText().toString().trim();
                if (url.length() == 0) {
                    Toast.makeText(activity, "请输入订阅链接", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (holder[0] != null) holder[0].dismiss();
                Toast.makeText(activity, "正在获取订阅…", Toast.LENGTH_SHORT).show();
                new Thread(new Runnable() {
                    @Override
                    public void run() {
                        String okFlag = "0";
                        String result;
                        try {
                            RssFeed f = RssService.addFeed(activity.getApplicationContext(), url, category);
                            okFlag = "1";
                            result = "订阅成功：" + f.title;
                        } catch (Exception e) {
                            String m = e.getMessage();
                            result = "订阅失败：" + (m == null || m.length() == 0 ? e.getClass().getSimpleName() : m);
                        }
                        final String msg = result;
                        final boolean ok = "1".equals(okFlag);
                        activity.runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                if (activity.isFinishing()) return;
                                Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show();
                                if (ok && onDone != null) onDone.run();
                                RssBus.notifyFeedsChanged();
                            }
                        });
                    }
                }).start();
            }
        };

        // v5.6.42: button order is 确定 / 取消 / 搜索订阅源(输入链接), left to right.
        // v5.6.41: keep the result list inside the dialog's actual room above the IME so the
        // action buttons ("确定 / 取消 / 搜索订阅源") keep their full height and can never be
        // squashed/clipped while the keyboard is up and a long result list is shown. When the
        // card is height-clamped, LinearLayout shrinks the last child (the button row) with
        // AT_MOST instead of letting it overflow, so we compute the row's natural height and
        // compare the desired content height with the window-clamped outer height.
        final Rect visibleFrame = new Rect();
        final int maxResultH = RssDialog.dp(activity, 220);
        final int minResultH = RssDialog.dp(activity, 80);
        final int[] lastVisH = new int[]{-1};
        final int[] lastWantH = new int[]{-1};
        final Runnable fitResults = new Runnable() {
            @Override
            public void run() {
                if (scroll.getVisibility() != View.VISIBLE || resultBox.getChildCount() == 0) {
                    lastVisH[0] = -1;
                    lastWantH[0] = -1;
                    return;
                }
                int outerH = outer.getHeight();
                if (outerH <= 0 || card.getHeight() <= 0) return;
                int naturalH = resultBox.getHeight();
                if (naturalH <= 0) return;
                int wantH = Math.min(maxResultH, naturalH);
                int visH;
                try {
                    activity.getWindow().getDecorView().getWindowVisibleDisplayFrame(visibleFrame);
                    visH = visibleFrame.height();
                } catch (Throwable t) {
                    visH = 0;
                }
                if (visH <= 0) visH = activity.getResources().getDisplayMetrics().heightPixels;
                if (Math.abs(visH - lastVisH[0]) > 1 || wantH != lastWantH[0]) {
                    lastVisH[0] = visH;
                    lastWantH[0] = wantH;
                    if (lpScroll.height != wantH) {
                        lpScroll.height = wantH;
                        scroll.setLayoutParams(lpScroll);
                        return;
                    }
                }
                int btnH = Math.max(RssDialog.dp(activity, 32),
                        ok.getLineHeight() + ok.getPaddingTop() + ok.getPaddingBottom());
                int rowH = row.getPaddingTop() + btnH + row.getPaddingBottom();
                int others = outer.getPaddingTop() + outer.getPaddingBottom()
                        + card.getPaddingTop() + card.getPaddingBottom()
                        + titleView.getHeight()
                        + body.getPaddingTop() + body.getPaddingBottom()
                        + input.getHeight()
                        + (urlTip.getVisibility() == View.VISIBLE ? urlTip.getHeight() : 0)
                        + (searchStatus.getVisibility() == View.VISIBLE ? searchStatus.getHeight() : 0)
                        + lpScroll.topMargin
                        + rowH;
                int deficit = others + lpScroll.height - outerH;
                if (deficit > 0 && lpScroll.height > minResultH) {
                    int newH = Math.max(minResultH, lpScroll.height - deficit - 1);
                    if (newH < lpScroll.height) {
                        lpScroll.height = newH;
                        scroll.setLayoutParams(lpScroll);
                    }
                }
            }
        };

        // A taller status line (e.g. a wrapping error text) must also re-fit the list.
        searchStatus.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                fitResults.run();
            }
        });

        // Renders the search results as tappable rows; tapping one subscribes to that feed.
        final Runnable renderResults = new Runnable() {
            @Override
            public void run() {
                resultBox.removeAllViews();
                if (results.isEmpty()) {
                    resultBox.setVisibility(View.GONE);
                    scroll.setVisibility(View.GONE);
                    return;
                }
                resultBox.setVisibility(View.VISIBLE);
                scroll.setVisibility(View.VISIBLE);
                for (int i = 0; i < results.size(); i++) {
                    final RssFeedSearch.Result r = results.get(i);
                    LinearLayout row = new LinearLayout(activity);
                    row.setOrientation(LinearLayout.VERTICAL);
                    row.setPadding(RssDialog.dp(activity, 10), RssDialog.dp(activity, 9),
                            RssDialog.dp(activity, 10), RssDialog.dp(activity, 9));
                    row.setClickable(true);
                    row.setFocusable(true);
                    row.setBackgroundDrawable(RssDialog.pressBg(activity, 8));

                    TextView t = new TextView(activity);
                    t.setText(r.title == null ? "" : r.title);
                    t.setTextSize(15f);
                    t.setTextColor(RssColors.dialogTitle(activity));
                    t.setSingleLine(true);
                    t.setEllipsize(TextUtils.TruncateAt.END);
                    row.addView(t, new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

                    TextView sub = new TextView(activity);
                    sub.setText(RssFeedSearch.subtitle(r));
                    sub.setTextSize(12f);
                    sub.setTextColor(RssColors.meta(activity));
                    sub.setSingleLine(true);
                    sub.setEllipsize(TextUtils.TruncateAt.END);
                    LinearLayout.LayoutParams lpSub = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    lpSub.topMargin = RssDialog.dp(activity, 3);
                    row.addView(sub, lpSub);

                    row.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            // v5.5.3: tapping a search result no longer subscribes right away;
                            // it opens the subscription editor (name / URL / folder) prefilled
                            // from the result, and the feed is only added after the user
                            // confirms the edited values.
                            if (pendingPick[0] != null) return;
                            pendingPick[0] = r;
                            showSubscribeEditDialog(activity, r.title, r.url, category, new Runnable() {
                                @Override
                                public void run() {
                                    pendingPick[0] = null;
                                    if (holder[0] != null) holder[0].dismiss();
                                    if (onDone != null) onDone.run();
                                }
                            }, new Runnable() {
                                @Override
                                public void run() {
                                    // cancelled or failed: keep the search dialog open so the row can be retried
                                    pendingPick[0] = null;
                                }
                            });
                        }
                    });
                    resultBox.addView(row, new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                    if (i < results.size() - 1) resultBox.addView(RssDialog.divider(activity, 0, 0));
                }
                // v5.5.1: size the scroll area to the actual rows (up to 220dp) so 1–3 results
                // do not leave a tall blank block under the last row. v5.6.41: fitResults also
                // caps it to the room actually left by the keyboard so buttons stay visible.
                resultBox.post(fitResults);
            }
        };

        // Switches the card between link mode and feed-search mode.
        final Runnable applyMode = new Runnable() {
            @Override
            public void run() {
                boolean search = searching[0];
                modeBtn.setText(search ? "输入链接" : "搜索订阅源");
                input.setHint(search ? "输入关键词搜索订阅源" : "输入 RSS / Atom 链接或网站地址");
                urlTip.setVisibility(search ? View.GONE : View.VISIBLE);
                input.setInputType(search ? INPUT_TEXT : INPUT_URI);
                if (search) {
                    ok.setVisibility(View.VISIBLE);
                    ok.setText(activity.getString(R.string.search));
                    searchStatus.setVisibility(View.VISIBLE);
                    if (results.isEmpty()) {
                        searchStatus.setText("输入关键词后点「搜索」查找订阅源");
                    }
                } else {
                    ok.setVisibility(View.VISIBLE);
                    ok.setText(activity.getString(R.string.confirm));
                    resultBox.setVisibility(View.GONE);
                    scroll.setVisibility(View.GONE);
                    searchStatus.setVisibility(View.GONE);
                }
            }
        };

        // Runs a keyword search in the background and fills the result list.
        final Runnable runSearch = new Runnable() {
            @Override
            public void run() {
                final String q = input.getText() == null ? "" : input.getText().toString().trim();
                if (q.length() == 0) {
                    Toast.makeText(activity, "请输入搜索关键词", Toast.LENGTH_SHORT).show();
                    return;
                }
                final int seq = ++searchSeq[0];
                searchStatus.setVisibility(View.VISIBLE);
                searchStatus.setText("正在搜索「" + q + "」…");
                resultBox.setVisibility(View.GONE);
                scroll.setVisibility(View.GONE);
                new Thread(new Runnable() {
                    @Override
                    public void run() {
                        final List<RssFeedSearch.Result> res;
                        final String err;
                        try {
                            res = RssFeedSearch.search(q);
                            err = null;
                        } catch (Exception e) {
                            final String m = e.getMessage();
                            activity.runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    if (activity.isFinishing() || seq != searchSeq[0] || holder[0] == null) return;
                                    searchStatus.setText("搜索失败：" + (m == null || m.length() == 0 ? "网络错误" : m));
                                    results.clear();
                                    resultBox.setVisibility(View.GONE);
                                    scroll.setVisibility(View.GONE);
                                }
                            });
                            return;
                        }
                        activity.runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                if (activity.isFinishing() || seq != searchSeq[0] || holder[0] == null) return;
                                results.clear();
                                results.addAll(res);
                                if (res.isEmpty()) {
                                    searchStatus.setText("没有找到相关订阅源，换个关键词试试");
                                } else {
                                    searchStatus.setText("找到 " + res.size() + " 个订阅源，点击可编辑后订阅");
                                }
                                renderResults.run();
                            }
                        });
                    }
                }).start();
            }
        };

        modeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                searching[0] = !searching[0];
                if (searching[0]) {
                    results.clear();
                    resultBox.removeAllViews();
                    scroll.setVisibility(View.GONE);
                    input.setText("");
                }
                applyMode.run();
                input.requestFocus();
            }
        });
        input.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, android.view.KeyEvent event) {
                if (searching[0]) {
                    runSearch.run();
                    return true;
                }
                if (actionId == EditorInfo.IME_ACTION_DONE
                        || (event != null && event.getKeyCode() == android.view.KeyEvent.KEYCODE_ENTER
                        && event.getAction() == android.view.KeyEvent.ACTION_DOWN)) {
                    subscribeUrl.run();
                    return true;
                }
                return false;
            }
        });
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
            }
        });
        ok.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (searching[0]) {
                    runSearch.run();
                } else {
                    subscribeUrl.run();
                }
            }
        });

        // v5.6.42: 确定、取消、搜索订阅源/输入链接 (left to right)
        row.addView(ok);
        row.addView(cancel);
        row.addView(modeBtn);
        card.addView(row);

        holder[0] = RssDialog.show(activity, outer, true);
        outer.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                fitResults.run();
            }
        });
        outer.post(fitResults);
        input.requestFocus();
    }

    public static void showSearchDialog(final Activity activity, String initial, final KeywordCallback cb) {
        if (activity == null || activity.isFinishing()) return;
        RssDialog.showInput(activity, "搜索文章", activity.getString(R.string.search_hint), initial,
                INPUT_TEXT, activity.getString(R.string.search), "清除", new RssDialog.OnInput() {
                    @Override
                    public void onPositive(String text) {
                        String kw = text == null ? "" : text.trim();
                        if (cb != null) cb.onKeyword(kw.length() == 0 ? null : kw);
                    }

                    @Override
                    public void onNeutral() {
                        if (cb != null) cb.onKeyword(null);
                    }
                });
    }

    public static void showArticleMenu(final Activity activity, final RssItem it, final Runnable onChanged) {
        if (activity == null || it == null || activity.isFinishing()) return;
        final String[] items = new String[]{
                "查看主页",
                it.read ? "标记为未读" : "标记为已读",
                "字号",
                "复制文章链接",
                "用浏览器打开原文",
                "分享"
        };
        RssDialog.showMenu(activity, it.title == null ? "文章" : it.title, items, -1, new RssDialog.OnMenu() {
            @Override
            public void onItem(int which) {
                switch (which) {
                    case 0:
                        // v5.6.45: jump to the article's feed "media home" sheet (first slot)
                        openFeedHome(activity, it);
                        break;
                    case 1:
                        it.read = !it.read;
                        RssStore.get(activity).setRead(it.id, it.read);
                        if (onChanged != null) onChanged.run();
                        break;
                    case 2:
                        // v5.6.5: quick article font size without leaving the article page (moved to 2nd slot)
                        final int cur = RssPrefs.fontIndex(RssPrefs.articleFontClass(activity));
                        RssDialog.showMenuChecked(activity, "文章字号", RssPrefs.FONT_LABELS, cur,
                                new RssDialog.OnMenu() {
                                    @Override
                                    public void onItem(int idx) {
                                        if (idx < 0 || idx >= RssPrefs.FONT_LABELS.length) return;
                                        RssPrefs.setArticleFontClass(activity, RssPrefs.fontClassAt(idx));
                                        Toast.makeText(activity, "文章字号：" + RssPrefs.FONT_LABELS[idx],
                                                Toast.LENGTH_SHORT).show();
                                        if (activity instanceof RssArticleActivity) {
                                            ((RssArticleActivity) activity).applyFontSizeNow();
                                        }
                                    }
                                });
                        break;
                    case 3:
                        copyLink(activity, it.link);
                        break;
                    case 4:
                        openBrowser(activity, it.link);
                        break;
                    case 5:
                        shareText(activity, it.title, it.link);
                        break;
                }
            }
        });
    }

    /**
     * v5.6.45: opens the feed "media home" sheet for the feed an article belongs to.
     * The sheet resolves the feed title itself; {@code feedTitle} is only a first guess.
     */
    private static void openFeedHome(final Activity activity, final RssItem it) {
        if (activity == null || it == null || it.feedId <= 0) {
            Toast.makeText(activity, "无法打开主页", Toast.LENGTH_SHORT).show();
            return;
        }
        RssFeedDialog.show(activity, it.feedId, it.feedTitle, null);
    }

    /**
     * v4.7: one simple subscription menu. Category handling lives in "编辑订阅" (name, URL
     * and a category picker — no free-text category field any more).
     * v5.5.3: the "分类管理" entry moved to the folder menu in the manage page; the feed
     * menu keeps only feed-level actions (edit / delete / copy URL / open site).
     * v5.6.44: adds the feed-home entry — opens the feed's standalone article list page.
     * v5.6.45: the entry is labelled "查看主页" and opens the media-home sheet.
     */
    public static void showFeedMenu(final Activity activity, final RssFeed feed, final Runnable onChanged) {
        if (activity == null || feed == null || activity.isFinishing()) return;
        String title = feed.title == null || feed.title.length() == 0 ? feed.url : feed.title;
        final String[] items = new String[]{"查看主页", "编辑订阅", "删除订阅", "复制订阅地址", "打开网站"};
        RssDialog.showMenu(activity, title, items, 2, new RssDialog.OnMenu() {
            @Override
            public void onItem(int which) {
                switch (which) {
                    case 0:
                        RssFeedDialog.show(activity, feed);
                        break;
                    case 1:
                        showEditFeedDialog(activity, feed, onChanged);
                        break;
                    case 2:
                        confirmDeleteFeed(activity, feed, onChanged);
                        break;
                    case 3:
                        copyLink(activity, feed.url);
                        break;
                    case 4:
                        openBrowser(activity, feed.siteUrl != null ? feed.siteUrl : feed.url);
                        break;
                }
            }
        });
    }

    /** v4.4: pick (or create) a category for a feed without opening the full editor. */
    public static void showSetFeedCategory(final Activity activity, final RssFeed feed, final Runnable onChanged) {
        if (activity == null || feed == null || activity.isFinishing()) return;
        showCategoryPicker(activity, new RssDialog.OnInput() {
            @Override
            public void onPositive(final String category) {
                new Thread(new Runnable() {
                    @Override
                    public void run() {
                        String msg;
                        try {
                            RssFeed updated = RssService.updateFeed(activity.getApplicationContext(),
                                    feed.id, feed.title, feed.url, category);
                            if (updated != null) feed.category = updated.category;
                            msg = "已归入「" + RssStore.displayCategory(category) + "」";
                        } catch (Exception e) {
                            msg = "保存失败：" + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
                        }
                        final String m = msg;
                        activity.runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                if (activity.isFinishing()) return;
                                Toast.makeText(activity, m, Toast.LENGTH_SHORT).show();
                                if (onChanged != null) onChanged.run();
                                RssBus.notifyFeedsChanged();
                            }
                        });
                    }
                }).start();
            }

            @Override
            public void onNeutral() {
            }
        });
    }

    /**
     * v5.5.3: subscription editor for a search result. Shows the same three fields as the
     * edit dialog (name / URL / category picker), prefilled from the search result and the
     * target folder. Nothing is subscribed until the user taps "订阅"; the edited name,
     * URL and folder are then applied to the new feed.
     *
     * @param onSubscribed runs on the UI thread after the feed was saved successfully
     * @param onCancel     runs on the UI thread when the editor is dismissed without saving
     */
    public static void showSubscribeEditDialog(final Activity activity, String initialTitle, String initialUrl,
                                               String category, final Runnable onSubscribed, final Runnable onCancel) {
        if (activity == null || activity.isFinishing()) return;
        final String[] categoryHolder = new String[]{RssStore.normalizeCategory(category)};
        String[] labels = new String[]{"名称", "订阅地址", "分类"};
        String[] hints = new String[]{"显示名称", "RSS / Atom 链接或网站地址", ""};
        String[] initial = new String[]{
                initialTitle == null ? "" : initialTitle,
                initialUrl == null ? "" : initialUrl,
                RssStore.displayCategory(categoryHolder[0])
        };
        int[] types = new int[]{INPUT_TEXT, INPUT_URI, INPUT_TEXT};
        RssDialog.OnFieldClick catClick = new RssDialog.OnFieldClick() {
            @Override
            public void onClick(final int index, final RssDialog.FieldSetter setter) {
                if (index != 2) return;
                showCategoryPickerFor(activity, categoryHolder[0], new RssDialog.OnInput() {
                    @Override
                    public void onPositive(String category) {
                        categoryHolder[0] = RssStore.normalizeCategory(category);
                        if (setter != null) setter.set(RssStore.displayCategory(categoryHolder[0]));
                    }

                    @Override
                    public void onNeutral() {
                    }
                });
            }
        };
        final boolean[] submitted = new boolean[]{false};
        RssDialog.OnFieldsChecked cb = new RssDialog.OnFieldsChecked() {
            @Override
            public void onFields(String[] values, boolean unused) {
                submitted[0] = true;
                final String newTitle = values.length > 0 ? values[0].trim() : "";
                final String newUrl = values.length > 1 ? values[1].trim() : "";
                final String newCat = categoryHolder[0];
                if (onCancel != null) onCancel.run();
                if (newUrl.length() == 0) {
                    Toast.makeText(activity, "请输入订阅链接", Toast.LENGTH_SHORT).show();
                    return;
                }
                Toast.makeText(activity, "正在获取订阅…", Toast.LENGTH_SHORT).show();
                new Thread(new Runnable() {
                    @Override
                    public void run() {
                        String result;
                        boolean ok = false;
                        try {
                            Context ctx = activity.getApplicationContext();
                            RssFeed f = RssService.addFeed(ctx, newUrl, newCat);
                            // apply the edited name when it differs from the feed's own title
                            if (f != null && newTitle.length() > 0 && !newTitle.equals(f.title)) {
                                RssFeed updated = RssService.updateFeed(ctx, f.id, newTitle, newUrl, newCat);
                                if (updated != null) f = updated;
                            }
                            ok = true;
                            result = "订阅成功：" + (f == null ? "" : f.title);
                        } catch (Exception e) {
                            String m = e.getMessage();
                            result = "订阅失败：" + (m == null || m.length() == 0 ? e.getClass().getSimpleName() : m);
                        }
                        final String msg = result;
                        final boolean success = ok;
                        activity.runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                if (activity.isFinishing()) return;
                                Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show();
                                if (success) {
                                    if (onSubscribed != null) onSubscribed.run();
                                    RssBus.notifyFeedsChanged();
                                }
                            }
                        });
                    }
                }).start();
            }
        };
        Dialog dialog = RssDialog.showFieldsChecked(activity, "订阅编辑", labels, hints, initial, types,
                null, false, "订阅", null, cb, catClick);
        if (dialog != null) {
            dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
                @Override
                public void onDismiss(DialogInterface d) {
                    // dismissed via 取消 / back / outside tap: release the pending search row
                    if (!submitted[0] && onCancel != null) onCancel.run();
                }
            });
        }
    }

    /**
     * v4.7: edit a subscription — display name and feed URL, plus a single "分类" row that
     * opens the shared category picker (existing categories / 未分类 / 新建分类). The free-text
     * category field of v4.4 was confusing (it allowed typos and duplicated the picker), so
     * the category is now chosen through the picker only.
     * v6.0: a rule-based layout plan is generated automatically when the feed has none yet
     * or when its URL changes.
     */
    public static void showEditFeedDialog(final Activity activity, final RssFeed feed, final Runnable onChanged) {
        if (activity == null || feed == null || activity.isFinishing()) return;
        final String[] categoryHolder = new String[]{RssStore.normalizeCategory(feed.category)};
        String[] labels = new String[]{"名称", "订阅地址", "分类"};
        String[] hints = new String[]{"显示名称", "RSS / Atom 链接或网站地址", ""};
        String[] initial = new String[]{
                feed.title == null ? "" : feed.title,
                feed.url == null ? "" : feed.url,
                RssStore.displayCategory(feed.category)
        };
        int[] types = new int[]{INPUT_TEXT, INPUT_URI, INPUT_TEXT};
        // v4.7: the category row is not a free-text input: tapping it opens the category picker.
        RssDialog.OnFieldClick catClick = new RssDialog.OnFieldClick() {
            @Override
            public void onClick(final int index, final RssDialog.FieldSetter setter) {
                if (index != 2) return;
                showCategoryPickerFor(activity, categoryHolder[0], new RssDialog.OnInput() {
                    @Override
                    public void onPositive(String category) {
                        categoryHolder[0] = RssStore.normalizeCategory(category);
                        if (setter != null) setter.set(RssStore.displayCategory(categoryHolder[0]));
                    }

                    @Override
                    public void onNeutral() {
                    }
                });
            }
        };
        RssDialog.OnFieldsChecked cb = new RssDialog.OnFieldsChecked() {
            @Override
            public void onFields(String[] values, boolean unused) {
                final String newTitle = values.length > 0 ? values[0] : "";
                final String newUrl = values.length > 1 ? values[1] : "";
                final String newCat = categoryHolder[0];
                if (newUrl.trim().length() == 0) {
                    Toast.makeText(activity, "请输入订阅链接", Toast.LENGTH_SHORT).show();
                    return;
                }
                final boolean urlChanged = !newUrl.trim().equals(feed.url);
                final boolean needPlan = urlChanged || !feed.hasLayoutPlan();
                Toast.makeText(activity, urlChanged ? "正在更新订阅…" : (needPlan ? "正在保存并生成规则方案…" : "正在保存…"),
                        Toast.LENGTH_SHORT).show();
                new Thread(new Runnable() {
                    @Override
                    public void run() {
                        String result;
                        boolean ok = false;
                        try {
                            RssFeed updated = RssService.updateFeed(activity.getApplicationContext(),
                                    feed.id, newTitle, newUrl, newCat);
                            ok = true;
                            result = urlChanged ? "订阅已更新，已重新获取文章" : "订阅已保存";
                            if (updated != null) {
                                feed.title = updated.title;
                                feed.url = updated.url;
                                feed.category = updated.category;
                                feed.titleCustom = updated.titleCustom;
                                feed.layoutPlan = updated.layoutPlan;
                            }
                            RssStore store = RssStore.get(activity.getApplicationContext());
                            if (needPlan) {
                                RssLayout.Plan plan = RssService.buildLayoutPlan(activity.getApplicationContext(), feed);
                                String json = RssLayout.toJson(plan);
                                store.setFeedLayoutPlan(feed.id, json);
                                feed.layoutPlan = json;
                                String intro = plan == null || plan.intro == null || plan.intro.length() == 0
                                        ? "已生成规则方案" : plan.intro;
                                result = "已保存，" + intro;
                            }
                        } catch (Exception e) {
                            String m = e.getMessage();
                            result = "保存失败：" + (m == null || m.length() == 0 ? e.getClass().getSimpleName() : m);
                        }
                        final String msg = result;
                        final boolean success = ok;
                        activity.runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                if (activity.isFinishing()) return;
                                Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show();
                                if (success) {
                                    if (onChanged != null) onChanged.run();
                                    RssBus.notifyFeedsChanged();
                                }
                            }
                        });
                    }
                }).start();
            }
        };
        RssDialog.showFieldsChecked(activity, "编辑订阅", labels, hints, initial, types,
                null, false, "保存", null, cb, catClick);
    }

    /** v4.7: category picker pre-selecting the feed's current category. */
    public static void showCategoryPickerFor(final Activity activity, String current, final RssDialog.OnInput cb) {
        if (activity == null || activity.isFinishing()) return;
        final String cur = RssStore.normalizeCategory(current);
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<String> cats = RssStore.get(activity.getApplicationContext()).getCategories();
                activity.runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (activity.isFinishing()) return;
                        final List<String> names = new ArrayList<>();
                        int checked = -1;
                        for (String c : cats) {
                            if (c.length() == 0) continue;
                            names.add(RssStore.displayCategory(c));
                            if (c.equals(cur)) checked = names.size() - 1;
                        }
                        names.add(RssStore.DEFAULT_CATEGORY_LABEL);
                        if (cur.length() == 0) checked = names.size() - 1;
                        names.add("＋ 新建分类…");
                        RssDialog.showMenuChecked(activity, "选择分类", names.toArray(new String[0]), checked,
                                new RssDialog.OnMenu() {
                                    @Override
                                    public void onItem(int which) {
                                        if (which == names.size() - 1) {
                                            RssDialog.showInput(activity, "新建分类", "输入分类名称", "", INPUT_TEXT,
                                                    "确定", null, new RssDialog.OnInput() {
                                                        @Override
                                                        public void onPositive(String text) {
                                                            String c = text == null ? "" : text.trim();
                                                            if (c.length() == 0) {
                                                                Toast.makeText(activity, "分类名称不能为空", Toast.LENGTH_SHORT).show();
                                                                return;
                                                            }
                                                            if (cb != null) cb.onPositive(RssStore.normalizeCategory(c));
                                                        }

                                                        @Override
                                                        public void onNeutral() {
                                                        }
                                                    });
                                        } else if (cb != null) {
                                            String label = names.get(which);
                                            cb.onPositive(RssStore.DEFAULT_CATEGORY_LABEL.equals(label) ? "" : label);
                                        }
                                    }
                                });
                    }
                });
            }
        }).start();
    }

    /** v4.4: pick an existing category, create a new one, or fall back to "未分类". */
    public static void showCategoryPicker(final Activity activity, final RssDialog.OnInput cb) {
        if (activity == null || activity.isFinishing()) return;
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<String> cats = RssStore.get(activity.getApplicationContext()).getCategories();
                // v5.4: an existing folder can be chosen, or a brand-new folder created right here
                final String[] names = new String[cats.size() + 2];
                for (int i = 0; i < cats.size(); i++) names[i] = RssStore.displayCategory(cats.get(i));
                names[cats.size()] = RssStore.DEFAULT_CATEGORY_LABEL;
                names[cats.size() + 1] = "＋ 新建文件夹…";
                activity.runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (activity.isFinishing()) return;
                        RssDialog.showMenu(activity, "选择分类", names, -1,
                                new RssDialog.OnMenu() {
                                    @Override
                                    public void onItem(int which) {
                                        if (which == names.length - 1) {
                                            RssDialog.showInput(activity, "新建文件夹", "输入文件夹名称", "", INPUT_TEXT,
                                                    "确定", null, new RssDialog.OnInput() {
                                                        @Override
                                                        public void onPositive(String text) {
                                                            String c = text == null ? "" : text.trim();
                                                            if (c.length() == 0) {
                                                                Toast.makeText(activity, "文件夹名称不能为空", Toast.LENGTH_SHORT).show();
                                                                return;
                                                            }
                                                            if (cb != null) cb.onPositive(RssStore.normalizeCategory(c));
                                                        }

                                                        @Override
                                                        public void onNeutral() {
                                                        }
                                                    });
                                        } else if (cb != null) {
                                            String label = names[which];
                                            cb.onPositive(RssStore.DEFAULT_CATEGORY_LABEL.equals(label) ? "" : label);
                                        }
                                    }
                                });
                    }
                });
            }
        }).start();
    }

    /**
     * v4.4: category manager — list every category in use; tapping one offers rename (all
     * its feeds move to the new name) or delete (feeds fall back to "未分类").
     */
    public static void showCategoryManager(final Activity activity, final Runnable onChanged) {
        if (activity == null || activity.isFinishing()) return;
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<String> cats = RssStore.get(activity.getApplicationContext()).getCategories();
                activity.runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (activity.isFinishing()) return;
                        if (cats.isEmpty()) {
                            Toast.makeText(activity, "还没有分类，在「编辑订阅」里选择或新建分类", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        final String[] labels = new String[cats.size() + 1];
                        for (int i = 0; i < cats.size(); i++) labels[i] = RssStore.displayCategory(cats.get(i));
                        labels[cats.size()] = "＋ 新建文件夹…";
                        RssDialog.showMenu(activity, "分类管理", labels, -1, new RssDialog.OnMenu() {
                            @Override
                            public void onItem(int which) {
                                if (which == cats.size()) {
                                    RssDialog.showInput(activity, "新建文件夹", "输入文件夹名称", "",
                                            INPUT_TEXT, "确定", null, new RssDialog.OnInput() {
                                                @Override
                                                public void onPositive(String text) {
                                                    String name = text == null ? "" : text.trim();
                                                    if (name.length() == 0) {
                                                        Toast.makeText(activity, "文件夹名称不能为空", Toast.LENGTH_SHORT).show();
                                                        return;
                                                    }
                                                    final String cat = RssStore.normalizeCategory(name);
                                                    new Thread(new Runnable() {
                                                        @Override
                                                        public void run() {
                                                            boolean ok = RssStore.get(activity.getApplicationContext()).addCategory(cat);
                                                            final String msg = ok ? ("已新建文件夹「" + cat + "」")
                                                                    : "文件夹已存在";
                                                            activity.runOnUiThread(new Runnable() {
                                                                @Override
                                                                public void run() {
                                                                    if (activity.isFinishing()) return;
                                                                    Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show();
                                                                    if (onChanged != null) onChanged.run();
                                                                    RssBus.notifyFeedsChanged();
                                                                }
                                                            });
                                                        }
                                                    }).start();
                                                }

                                                @Override
                                                public void onNeutral() {
                                                }
                                            });
                                    return;
                                }
                                final String old = cats.get(which);
                                final String label = labels[which];
                                RssDialog.showMenu(activity, label,
                                        new String[]{"重命名", "删除分类"}, 1,
                                        new RssDialog.OnMenu() {
                                            @Override
                                            public void onItem(int action) {
                                                if (action == 0) {
                                                    RssDialog.showInput(activity, "重命名分类", "输入新的分类名称", label,
                                                            INPUT_TEXT, "确定", null, new RssDialog.OnInput() {
                                                                @Override
                                                                public void onPositive(String text) {
                                                                    final String next = RssStore.normalizeCategory(text);
                                                                    if (next.equals(RssStore.normalizeCategory(old))) return;
                                                                    if (text == null || text.trim().length() == 0) {
                                                                        Toast.makeText(activity, "分类名称不能为空", Toast.LENGTH_SHORT).show();
                                                                        return;
                                                                    }
                                                                    applyCategoryChange(activity, old, next, true, onChanged);
                                                                }

                                                                @Override
                                                                public void onNeutral() {
                                                                }
                                                            });
                                                } else if (action == 1) {
                                                    if (RssStore.DEFAULT_CATEGORY.equals(old)) {
                                                        Toast.makeText(activity, "「未分类」不能删除", Toast.LENGTH_SHORT).show();
                                                        return;
                                                    }
                                                    RssDialog.showConfirm(activity, "删除分类",
                                                            "删除「" + label + "」？该分类下的订阅会移回「未分类」，订阅本身不会被删除。",
                                                            activity.getString(R.string.confirm), activity.getString(R.string.cancel),
                                                            true, new RssDialog.OnConfirm() {
                                                                @Override
                                                                public void onConfirm() {
                                                                    applyCategoryChange(activity, old, "", false, onChanged);
                                                                }
                                                            });
                                                }
                                            }
                                        });
                            }
                        });
                    }
                });
            }
        }).start();
    }

    private static void applyCategoryChange(final Activity activity, final String oldCat, final String newCat,
                                            final boolean rename, final Runnable onChanged) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                RssStore store = RssStore.get(activity.getApplicationContext());
                int n = rename ? store.renameCategory(oldCat, newCat) : store.deleteCategory(oldCat);
                final String msg = rename ? ("已重命名为「" + RssStore.displayCategory(newCat) + "」，共 " + n + " 个订阅")
                        : ("已删除分类，共 " + n + " 个订阅移回「未分类」");
                activity.runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (activity.isFinishing()) return;
                        Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show();
                        if (onChanged != null) onChanged.run();
                        RssBus.notifyFeedsChanged();
                    }
                });
            }
        }).start();
    }

    public static void confirmDeleteFeed(final Activity activity, final RssFeed feed, final Runnable onChanged) {
        if (activity == null || feed == null || activity.isFinishing()) return;
        String title = feed.title == null || feed.title.length() == 0 ? feed.url : feed.title;
        RssDialog.showConfirm(activity, "删除订阅", "确定删除「" + title + "」及其文章吗？",
                activity.getString(R.string.confirm), activity.getString(R.string.cancel), true,
                new RssDialog.OnConfirm() {
                    @Override
                    public void onConfirm() {
                        new Thread(new Runnable() {
                            @Override
                            public void run() {
                                RssStore.get(activity.getApplicationContext()).deleteFeed(feed.id);
                                activity.runOnUiThread(new Runnable() {
                                    @Override
                                    public void run() {
                                        Toast.makeText(activity, "已删除订阅", Toast.LENGTH_SHORT).show();
                                        if (onChanged != null) onChanged.run();
                                        RssBus.notifyFeedsChanged();
                                    }
                                });
                            }
                        }).start();
                    }
                });
    }

    public static void copyLink(Activity activity, String link) {
        if (TextUtils.isEmpty(link)) {
            Toast.makeText(activity, "没有链接", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            ClipboardManager cm = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("link", link));
            Toast.makeText(activity, R.string.copied, Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(activity, "复制失败", Toast.LENGTH_SHORT).show();
        }
    }

    public static void openBrowser(Activity activity, String link) {
        if (TextUtils.isEmpty(link)) {
            Toast.makeText(activity, "没有链接", Toast.LENGTH_SHORT).show();
            return;
        }
        String trimmed = link.trim();
        String lower = trimmed.toLowerCase(java.util.Locale.US);
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
            Toast.makeText(activity, "不支持的链接格式", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(trimmed));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            activity.startActivity(i);
        } catch (Exception e) {
            Toast.makeText(activity, "无法打开浏览器", Toast.LENGTH_SHORT).show();
        }
    }

    public static void shareText(Activity activity, String title, String link) {
        StringBuilder sb = new StringBuilder();
        if (!TextUtils.isEmpty(title)) sb.append(title);
        if (!TextUtils.isEmpty(link)) {
            if (sb.length() > 0) sb.append("\n");
            sb.append(link);
        }
        try {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/plain");
            i.putExtra(Intent.EXTRA_SUBJECT, title);
            i.putExtra(Intent.EXTRA_TEXT, sb.toString());
            activity.startActivity(Intent.createChooser(i, activity.getString(R.string.share)));
        } catch (Exception e) {
            Toast.makeText(activity, "分享失败", Toast.LENGTH_SHORT).show();
        }
    }
}

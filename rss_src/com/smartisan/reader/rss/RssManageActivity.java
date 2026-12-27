package com.smartisan.reader.rss;

import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.RelativeLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.smartisan.reader.R;
import com.smartisan.reader.activities.BaseActivity;
import smartisan.widget.TitleBar;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Subscription management (v5.4): feeds are grouped into collapsible category folders.
 * Each folder header shows the category name, feed count and unread count; tapping a
 * folder toggles it, tapping its "…" (or long-pressing it) opens folder actions
 * (add subscription to folder / rename / delete), and the folder "+" adds a feed directly
 * into that category. Feed rows keep the v4.4 actions (edit / delete / copy / open site);
 * v7.2ao: tapping a feed or long-pressing it both open the feed management menu.
 */
public class RssManageActivity extends BaseActivity implements RssBus.Listener {

    /** Row types of the grouped list. */
    private static final int TYPE_FOLDER = 0;
    private static final int TYPE_FEED = 1;
    private static final int TYPE_EMPTY_FOLDER = 2;

    private ListView listView;
    private View emptyView;
    private GroupAdapter adapter;
    private final List<Row> rows = new ArrayList<Row>();
    /** Collapsed category keys ("" = 未分类). v5.5.5: folders start collapsed on entry. */
    private final Set<String> collapsed = new HashSet<String>();
    /** Categories seen on the previous load; a folder absent here is new and starts collapsed. */
    private final Set<String> knownCats = new HashSet<String>();
    private boolean foldersInitialized;
    private boolean destroyed;

    /** One visible row: either a folder header or a feed inside a folder. */
    private static final class Row {
        int type;
        String category;
        RssFeed feed;
        int unread;
        int feedCount;
        int catUnread;
    }

    public static void open(Context ctx) {
        if (ctx == null) return;
        Intent i = new Intent(ctx, RssManageActivity.class);
        if (!(ctx instanceof android.app.Activity)) {
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        } else {
            i.putExtra("smartisanos.intent.extra.ANIM_RESOURCE_ID",
                    new int[]{R.anim.slide_in_from_right, R.anim.slide_out_to_left});
        }
        ctx.startActivity(i);
        if (ctx instanceof android.app.Activity) {
            try {
                ((android.app.Activity) ctx).overridePendingTransition(
                        R.anim.slide_in_from_left, R.anim.slide_out_to_right);
            } catch (Throwable ignored) {
            }
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        final RelativeLayout root = new RelativeLayout(this);
        root.setBackgroundColor(RssColors.pageBg(this));
        root.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        // v5.6.17: edge-to-edge — title bar surface continues behind the status bar.
        final View statusBg = new View(this);
        statusBg.setBackgroundColor(RssColors.titleBarBg(this));
        RelativeLayout.LayoutParams lpStatusBg = new RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0);
        lpStatusBg.addRule(RelativeLayout.ALIGN_PARENT_TOP);
        root.addView(statusBg, lpStatusBg);

        final View titleRoot = LayoutInflater.from(this).inflate(R.layout.titlebar, root, false);
        titleRoot.setId(0x7e500102);
        root.addView(titleRoot);
        View aboveLine = titleRoot.findViewById(R.id.line_above_titlebar);
        if (aboveLine != null) aboveLine.setVisibility(View.GONE);
        // v5.6.29: same shadow-overlay treatment as the settings page. The layout's
        // title_bar_shadow placeholder would leave a solid band beneath the title bar and
        // clip scrolling rows above it, so drop the placeholder and re-add the shadow and
        // hairline as overlays above the list (see below): rows scroll under the shadow.
        ((ViewGroup) titleRoot).setClipChildren(false);
        View shadowSlot = titleRoot.findViewById(R.id.title_bar_shadow);
        if (shadowSlot != null && shadowSlot.getParent() instanceof ViewGroup) {
            ((ViewGroup) shadowSlot.getParent()).removeView(shadowSlot);
        }
        TitleBar tb = (TitleBar) titleRoot.findViewById(R.id.title_bar);
        // v7.1af: solid bar surface; the 2px hairline is drawn again as a top overlay
        // (after the soft shadow) so the bar edge keeps the same line as the home title bar.
        tb.setBackgroundColor(RssColors.titleBarBg(this));
        View tbHairline = tb.findViewById(com.smartisan.reader.R.id.shadow_divider);
        if (tbHairline != null) tbHairline.setVisibility(View.GONE);
        tb.setCenterText("订阅管理");
        tb.setShadowVisible(false);
        ImageView back = tb.a(R.drawable.back);
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        ImageView addBtn = tb.b(R.drawable.standard_icon_add_selector, 0);
        addBtn.setContentDescription("添加订阅");
        addBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                RssDialogs.showAddFeedDialog(RssManageActivity.this, new Runnable() {
                    @Override
                    public void run() {
                        load();
                    }
                });
            }
        });
        ImageView doneBtn = tb.b(R.drawable.standard_icon_complete, 1);
        doneBtn.setContentDescription("标为已读");
        // v7.2c: the phone-shaped overlay panel is only ~232dp wide; the title bar keeps the
        // back arrow and the single "+" action so the centered "订阅管理" title is not
        // ellipsized to "订阅…".
        if (RssLandscape.isCompactPanel(this)) doneBtn.setVisibility(View.GONE);
        doneBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                markAllRead();
            }
        });

        RelativeLayout content = new RelativeLayout(this);
        RelativeLayout.LayoutParams lpContent = new RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        lpContent.addRule(RelativeLayout.BELOW, titleRoot.getId());
        root.addView(content, lpContent);

        listView = new ListView(this);
        listView.setDivider(null);
        listView.setDividerHeight(0);
        listView.setSelector(R.drawable.list_background_selector);
        listView.setCacheColorHint(0);
        listView.setItemsCanFocus(true);
        listView.setClipToPadding(false);
        // v5.6.29: reserve the overlay shadow height as top padding so the first row still
        // starts right under the title bar while scrolling rows pass through the shadow.
        final int shadowH = getResources().getDimensionPixelSize(R.dimen.title_bar_shadow_height);
        listView.setPadding(0, shadowH, 0, 0);
        listView.setBackgroundColor(RssColors.pageBg(this));
        content.addView(listView, new RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        adapter = new GroupAdapter();
        listView.setAdapter(adapter);
        listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (position < 0 || position >= rows.size()) return;
                final Row r = rows.get(position);
                if (r.type == TYPE_FOLDER) {
                    toggleFolder(r.category);
                } else if (r.type == TYPE_FEED && r.feed != null) {
                    RssDialogs.showFeedMenu(RssManageActivity.this, r.feed, new Runnable() {
                        @Override
                        public void run() {
                            load();
                        }
                    });
                }
            }
        });
        listView.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                if (position < 0 || position >= rows.size()) return false;
                Row r = rows.get(position);
                if (r.type == TYPE_FOLDER) {
                    showFolderMenu(r.category);
                    return true;
                }
                if (r.type == TYPE_FEED && r.feed != null) {
                    // v7.2ao: long-pressing a feed opens the same management menu as tapping
                    // the row / its "…" (it no longer jumps straight to delete confirmation).
                    RssDialogs.showFeedMenu(RssManageActivity.this, r.feed, new Runnable() {
                        @Override
                        public void run() {
                            load();
                        }
                    });
                    return true;
                }
                return false;
            }
        });

        emptyView = buildEmptyView();
        content.addView(emptyView, new RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        emptyView.setVisibility(View.GONE);

        // v5.6.29: shadow + hairline drawn on top of the list (same drawable and position as
        // the removed placeholder), resolved through the current theme.
        // v7.1s: programmatic soft shadow (restrained night density) instead of the night bitmap.
        View topShadow = new View(this);
        topShadow.setBackground(new RssTopShadow(RssColors.isNight(this)));
        topShadow.setClickable(false);
        topShadow.setFocusable(false);
        RelativeLayout.LayoutParams lpTopShadow = new RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, shadowH);
        lpTopShadow.addRule(RelativeLayout.BELOW, titleRoot.getId());
        root.addView(topShadow, lpTopShadow);
        // v7.1af: 2px hairline over the shadow at the top bar bottom edge.
        View topDivider = new View(this);
        Drawable dividerDrawable = RssTheme.drawable(this, R.drawable.divider_bg);
        if (dividerDrawable != null) topDivider.setBackgroundDrawable(dividerDrawable);
        else topDivider.setBackgroundResource(R.drawable.divider_bg);
        topDivider.setClickable(false);
        topDivider.setFocusable(false);
        RelativeLayout.LayoutParams lpTopDivider = new RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                getResources().getDimensionPixelSize(R.dimen.bar_divider_height));
        lpTopDivider.addRule(RelativeLayout.BELOW, titleRoot.getId());
        root.addView(topDivider, lpTopDivider);

        setContentView(root);
        RssSystemBars.apply(this, RssColors.pageBg(this));
        RssLandscape.setupLeftPanel(this);
        RssSystemBars.listen(root, new RssSystemBars.InsetsListener() {
            @Override
            public void onInsets(int left, int top, int right, int bottom) {
                ViewGroup.LayoutParams slp = statusBg.getLayoutParams();
                if (slp.height != top) {
                    slp.height = top;
                    statusBg.setLayoutParams(slp);
                }
                statusBg.setVisibility(top > 0 ? View.VISIBLE : View.GONE);
                RelativeLayout.LayoutParams tlp = (RelativeLayout.LayoutParams) titleRoot.getLayoutParams();
                if (tlp != null && tlp.topMargin != top) {
                    tlp.topMargin = top;
                    titleRoot.setLayoutParams(tlp);
                }
                if (listView.getPaddingLeft() != left || listView.getPaddingRight() != right
                        || listView.getPaddingTop() != shadowH
                        || listView.getPaddingBottom() != bottom) {
                    listView.setPadding(left, shadowH, right, bottom);
                }
                if (emptyView.getPaddingBottom() != bottom) {
                    emptyView.setPadding(0, 0, 0, bottom);
                }
            }
        });
        load();
    }

    private View buildEmptyView() {
        RelativeLayout box = new RelativeLayout(this);
        box.setBackgroundColor(RssColors.pageBg(this));
        TextView t = new TextView(this);
        t.setText("还没有订阅任何 RSS 源");
        t.setTextSize(15f);
        t.setTextColor(RssColors.hint(RssManageActivity.this));
        t.setGravity(Gravity.CENTER);
        RelativeLayout.LayoutParams lp = new RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.addRule(RelativeLayout.CENTER_IN_PARENT);
        box.addView(t, lp);
        return box;
    }

    private void load() {
        new Thread(new Runnable() {
            @Override
            public void run() {
                final RssStore store = RssStore.get(getApplicationContext());
                final List<RssFeed> list = store.getFeeds();
                final List<String> cats = store.getCategories();
                // unread per feed
                final List<Integer> unread = new ArrayList<Integer>();
                for (RssFeed f : list) unread.add(store.unreadCount(f.id));
                final List<Integer> catUnread = new ArrayList<Integer>();
                for (String c : cats) catUnread.add(store.unreadCountInCategory(c));
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (destroyed || isFinishing()) return;
                        // v5.5.5: every folder is collapsed when the page is opened; folders the
                        // user expands stay expanded across reloads, and folders created later
                        // (category manager) also start collapsed.
                        if (!foldersInitialized) {
                            collapsed.addAll(cats);
                            foldersInitialized = true;
                        } else {
                            for (String c : cats) {
                                if (!knownCats.contains(c)) collapsed.add(c);
                            }
                        }
                        knownCats.clear();
                        knownCats.addAll(cats);
                        Set<String> alive = new HashSet<String>(cats);
                        collapsed.retainAll(alive);
                        rows.clear();
                        boolean hasAnyFeed = !list.isEmpty();
                        for (int ci = 0; ci < cats.size(); ci++) {
                            String cat = cats.get(ci);
                            List<RssFeed> inCat = new ArrayList<RssFeed>();
                            List<Integer> inUnread = new ArrayList<Integer>();
                            for (int fi = 0; fi < list.size(); fi++) {
                                RssFeed f = list.get(fi);
                                if (RssStore.normalizeCategory(f.category).equals(cat)) {
                                    inCat.add(f);
                                    inUnread.add(unread.get(fi));
                                }
                            }
                            Row head = new Row();
                            head.type = TYPE_FOLDER;
                            head.category = cat;
                            head.feedCount = inCat.size();
                            head.catUnread = catUnread.get(ci);
                            rows.add(head);
                            if (collapsed.contains(cat)) continue;
                            if (inCat.isEmpty()) {
                                Row empty = new Row();
                                empty.type = TYPE_EMPTY_FOLDER;
                                empty.category = cat;
                                rows.add(empty);
                            } else {
                                for (int k = 0; k < inCat.size(); k++) {
                                    Row fr = new Row();
                                    fr.type = TYPE_FEED;
                                    fr.category = cat;
                                    fr.feed = inCat.get(k);
                                    fr.unread = inUnread.get(k);
                                    rows.add(fr);
                                }
                            }
                        }
                        adapter.notifyDataSetChanged();
                        emptyView.setVisibility(hasAnyFeed || !cats.isEmpty() ? View.GONE : View.VISIBLE);
                    }
                });
            }
        }).start();
    }

    private void toggleFolder(String category) {
        String cat = RssStore.normalizeCategory(category);
        if (!collapsed.remove(cat)) collapsed.add(cat);
        load();
    }

    /**
     * Folder actions: add a feed into this folder, category management (v5.5.3: moved here
     * from the feed menu), reorder the folder (v5.5.3: up / down, synced to the home tab
     * bar), rename and delete (rename / delete not for 未分类).
     */
    private void showFolderMenu(final String category) {
        final String cat = RssStore.normalizeCategory(category);
        final String label = RssStore.displayCategory(cat);
        final boolean named = cat.length() > 0;
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<String> cats = RssStore.get(getApplicationContext()).getCategories();
                final int idx = cats.indexOf(cat);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (destroyed || isFinishing()) return;
                        // action codes: 0 add feed, 1 category manager, 2 move up, 3 move down,
                        // 4 rename, 5 delete
                        List<String> itemList = new ArrayList<String>();
                        List<Integer> acts = new ArrayList<Integer>();
                        itemList.add("添加订阅到此文件夹");
                        acts.add(0);
                        itemList.add("分类管理");
                        acts.add(1);
                        if (idx > 0) {
                            itemList.add("上移分类");
                            acts.add(2);
                        }
                        if (idx >= 0 && idx < cats.size() - 1) {
                            itemList.add("下移分类");
                            acts.add(3);
                        }
                        if (named) {
                            itemList.add("重命名文件夹");
                            acts.add(4);
                            itemList.add("删除文件夹");
                            acts.add(5);
                        }
                        final int[] actions = new int[acts.size()];
                        for (int i = 0; i < acts.size(); i++) actions[i] = acts.get(i);
                        RssDialog.showMenu(RssManageActivity.this, "文件夹「" + label + "」",
                                itemList.toArray(new String[0]), named ? itemList.size() - 1 : -1,
                                new RssDialog.OnMenu() {
                                    @Override
                                    public void onItem(int which) {
                                        if (which < 0 || which >= actions.length) return;
                                        switch (actions[which]) {
                                            case 0:
                                                RssDialogs.showAddFeedDialog(RssManageActivity.this, cat, new Runnable() {
                                                    @Override
                                                    public void run() {
                                                        collapsed.remove(cat);
                                                        knownCats.add(cat);
                                                        load();
                                                    }
                                                });
                                                break;
                                            case 1:
                                                RssDialogs.showCategoryManager(RssManageActivity.this, new Runnable() {
                                                    @Override
                                                    public void run() {
                                                        load();
                                                    }
                                                });
                                                break;
                                            case 2:
                                                moveCategory(cat, -1);
                                                break;
                                            case 3:
                                                moveCategory(cat, 1);
                                                break;
                                            case 4:
                                                promptRenameFolder(cat, label);
                                                break;
                                            case 5:
                                                confirmDeleteFolder(cat, label);
                                                break;
                                        }
                                    }
                                });
                    }
                });
            }
        }).start();
    }

    /** v5.5.3: moves a folder one slot up / down and refreshes both pages. */
    private void moveCategory(final String cat, final int delta) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                final boolean ok = RssStore.get(getApplicationContext()).moveCategory(cat, delta);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (destroyed || isFinishing()) return;
                        if (ok) {
                            load();
                            RssBus.notifyFeedsChanged();
                        }
                    }
                });
            }
        }).start();
    }

    private void promptRenameFolder(final String cat, final String label) {
        RssDialog.showInput(RssManageActivity.this, "重命名文件夹", "输入新的文件夹名称", label,
                android.text.InputType.TYPE_CLASS_TEXT, "确定", null, new RssDialog.OnInput() {
                    @Override
                    public void onPositive(String text) {
                        String next = RssStore.normalizeCategory(text);
                        if (text == null || text.trim().length() == 0) {
                            Toast.makeText(RssManageActivity.this, "文件夹名称不能为空", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        if (next.equals(cat)) return;
                        final String target = next;
                        new Thread(new Runnable() {
                            @Override
                            public void run() {
                                RssStore store = RssStore.get(getApplicationContext());
                                final int n = store.renameCategory(cat, target);
                                runOnUiThread(new Runnable() {
                                    @Override
                                    public void run() {
                                        if (destroyed || isFinishing()) return;
                                        Toast.makeText(RssManageActivity.this,
                                                "已重命名为「" + RssStore.displayCategory(target) + "」，共 " + n + " 个订阅",
                                                Toast.LENGTH_SHORT).show();
                                        collapsed.remove(target);
                                        knownCats.add(target);
                                        load();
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

    private void confirmDeleteFolder(final String cat, final String label) {
        RssDialog.showConfirm(RssManageActivity.this, "删除文件夹",
                "删除「" + label + "」？该文件夹下的订阅会移回「未分类」，订阅本身不会被删除。",
                getString(R.string.confirm), getString(R.string.cancel), true, new RssDialog.OnConfirm() {
                    @Override
                    public void onConfirm() {
                        new Thread(new Runnable() {
                            @Override
                            public void run() {
                                RssStore store = RssStore.get(getApplicationContext());
                                final int n = store.deleteCategory(cat);
                                runOnUiThread(new Runnable() {
                                    @Override
                                    public void run() {
                                        if (destroyed || isFinishing()) return;
                                        Toast.makeText(RssManageActivity.this,
                                                "已删除文件夹，共 " + n + " 个订阅移回「未分类」", Toast.LENGTH_SHORT).show();
                                        load();
                                        RssBus.notifyFeedsChanged();
                                    }
                                });
                            }
                        }).start();
                    }
                });
    }

    /**
     * v5.5.5: "mark read" is scoped, not a blind global wipe. Tapping the title-bar button
     * lists the whole library plus each folder that still has unread articles (with counts);
     * picking a scope asks for confirmation before marking it read.
     */
    private void markAllRead() {
        if (rows.isEmpty()) return;
        int totalUnread = 0;
        final List<String> scopeCats = new ArrayList<String>();
        final List<String> scopeLabels = new ArrayList<String>();
        final List<Integer> scopeCounts = new ArrayList<Integer>();
        for (Row r : rows) {
            if (r.type != TYPE_FOLDER) continue;
            totalUnread += r.catUnread;
            if (r.catUnread > 0) {
                scopeCats.add(r.category);
                scopeLabels.add(RssStore.displayCategory(r.category));
                scopeCounts.add(r.catUnread);
            }
        }
        if (totalUnread <= 0) {
            Toast.makeText(RssManageActivity.this, "没有未读文章", Toast.LENGTH_SHORT).show();
            return;
        }
        final int totalUnreadFinal = totalUnread;
        final List<String> items = new ArrayList<String>();
        items.add("全部订阅（" + totalUnreadFinal + " 篇未读）");
        for (int i = 0; i < scopeCats.size(); i++) {
            items.add("仅「" + scopeLabels.get(i) + "」（" + scopeCounts.get(i) + " 篇未读）");
        }
        final String[] itemArr = items.toArray(new String[0]);
        RssDialog.showMenu(RssManageActivity.this, "标为已读", itemArr, -1, new RssDialog.OnMenu() {
            @Override
            public void onItem(int which) {
                if (which < 0 || which >= itemArr.length) return;
                final String cat = which == 0 ? null : scopeCats.get(which - 1);
                final String label = which == 0 ? "全部订阅" : ("「" + scopeLabels.get(which - 1) + "」");
                final int cnt = which == 0 ? totalUnreadFinal : scopeCounts.get(which - 1);
                RssDialog.showConfirm(RssManageActivity.this, "标为已读",
                        "将" + label + "的 " + cnt + " 篇未读文章标为已读？",
                        "标为已读", getString(R.string.cancel), false, new RssDialog.OnConfirm() {
                            @Override
                            public void onConfirm() {
                                doMarkAllRead(cat, label, cnt);
                            }
                        });
            }
        });
    }

    private void doMarkAllRead(final String category, final String label, final int count) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                RssStore store = RssStore.get(getApplicationContext());
                if (category == null) {
                    store.setAllRead(0);
                } else {
                    store.setAllReadByCategory(category);
                }
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (destroyed || isFinishing()) return;
                        Toast.makeText(RssManageActivity.this,
                                "已将" + label + "的 " + count + " 篇标为已读", Toast.LENGTH_SHORT).show();
                        load();
                        RssBus.notifyArticlesChanged();
                    }
                });
            }
        }).start();
    }

    @Override
    public void onFeedsChanged() {
        load();
    }

    @Override
    public void onArticlesChanged() {
    }

    @Override
    public void onSearchRequested(String keyword) {
    }

    @Override
    public void onRefreshRequested() {
    }

    @Override
    protected void onResume() {
        super.onResume();
        RssBus.setListener(this);
        load();
        // v5.6.45: returning from an article opened in the feed sheet refreshes it in place.
        RssFeedDialog.onHostResume(this);
    }

    @Override
    public void onBackPressed() {
        // v5.6.45: the feed home sheet sits above this page — back closes the sheet first.
        if (RssFeedDialog.dismissOn(this)) {
            return;
        }
        super.onBackPressed();
    }

    @Override
    public void finish() {
        boolean panel = RssLandscape.isLeftPanel(this);
        super.finish();
        if (panel) RssLandscape.finishLeftPanel(this);
    }

    /** v7.2c: rows are laid out in the overlay panel's own width, not the whole screen. */
    private int panelAwareWidth() {
        if (RssLandscape.isLeftPanel(this)) {
            int pw = RssLandscape.panelWidth(this);
            if (pw > 0) return pw;
        }
        return getResources().getDisplayMetrics().widthPixels;
    }

    /** v7.2c: a tap on the dimmed area outside the overlay panel closes it. */
    @Override
    public boolean dispatchTouchEvent(android.view.MotionEvent ev) {
        if (RssLandscape.handleOutsideTouch(this, ev)) return true;
        return super.dispatchTouchEvent(ev);
    }

    @Override
    protected void onDestroy() {
        destroyed = true;
        RssBus.clear(this);
        super.onDestroy();
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    /** Resolves a newly added drawable by name (the R class only knows original resources). */
    private int iconRes(int fallback, String name) {
        try {
            int id = getResources().getIdentifier(name, "drawable", getPackageName());
            if (id != 0) return id;
        } catch (Throwable ignored) {
        }
        return fallback;
    }

    private class GroupAdapter extends BaseAdapter {

        @Override
        public int getCount() {
            return rows.size();
        }

        @Override
        public Object getItem(int position) {
            return rows.get(position);
        }

        @Override
        public long getItemId(int position) {
            Row r = rows.get(position);
            if (r.type == TYPE_FEED && r.feed != null) return r.feed.id;
            return -(position + 1);
        }

        @Override
        public int getViewTypeCount() {
            return 3;
        }

        @Override
        public int getItemViewType(int position) {
            return rows.get(position).type;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            Row r = rows.get(position);
            if (r.type == TYPE_FOLDER) return folderView(r, convertView);
            if (r.type == TYPE_EMPTY_FOLDER) return emptyFolderView(convertView);
            return feedView(r, convertView);
        }

        private View folderView(final Row r, View convertView) {
            FolderHolder h;
            View v = convertView;
            if (v == null || !(v.getTag() instanceof FolderHolder)) {
                v = buildFolderItem();
                h = (FolderHolder) v.getTag();
            } else {
                h = (FolderHolder) v.getTag();
            }
            String label = RssStore.displayCategory(r.category);
            boolean isCollapsed = collapsed.contains(RssStore.normalizeCategory(r.category));
            h.title.setText(label);
            h.arrow.setText(isCollapsed ? "\u25B8" : "\u25BE");
            StringBuilder sb = new StringBuilder();
            sb.append(r.feedCount).append(" 个订阅");
            if (r.catUnread > 0) sb.append(" · 未读 ").append(r.catUnread).append(" 篇");
            h.meta.setText(sb.toString());
            h.dot.setVisibility(r.catUnread > 0 ? View.VISIBLE : View.INVISIBLE);
            // folder icon tint follows the theme
            h.icon.setColorFilter(RssColors.accent(RssManageActivity.this));
            h.more.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showFolderMenu(r.category);
                }
            });
            return v;
        }

        private View emptyFolderView(View convertView) {
            View v = convertView;
            if (v == null) {
                LinearLayout box = new LinearLayout(RssManageActivity.this);
                box.setOrientation(LinearLayout.VERTICAL);
                box.setPadding(dp(RssLandscape.isCompactPanel(RssManageActivity.this) ? 28 : 42),
                        dp(10), dp(18), dp(14));
                TextView t = new TextView(RssManageActivity.this);
                t.setTag("rss_empty_folder");
                t.setText("这个文件夹还没有订阅，点击文件夹菜单添加");
                t.setTextSize(12.5f);
                t.setTextColor(RssColors.hint(RssManageActivity.this));
                box.addView(t);
                v = box;
            }
            return v;
        }

        private View feedView(final Row r, View convertView) {
            View v = convertView;
            if (v == null || !(v.getTag() instanceof FeedHolder)) {
                v = buildFeedItem();
            }
            FeedHolder h = (FeedHolder) v.getTag();
            RssFeed f = r.feed;
            int cnt = r.unread;
            String name = TextUtils.isEmpty(f.title) ? f.url : f.title;
            h.title.setText(name);
            StringBuilder meta = new StringBuilder();
            meta.append(cnt > 0 ? ("未读 " + cnt + " 篇") : "暂无未读");
            if (f.lastUpdate > 0) meta.append(" · 更新于 ").append(RssAdapter.formatTime(f.lastUpdate));
            if (!TextUtils.isEmpty(f.lastError)) meta.append(" · 上次刷新失败");
            h.author.setText(meta.toString());
            h.dot.setVisibility(cnt > 0 ? View.VISIBLE : View.INVISIBLE);
            if (TextUtils.isEmpty(f.lastError)) {
                h.content.setText(f.url);
                h.content.setTextColor(RssColors.hint(RssManageActivity.this));
            } else {
                h.content.setText(f.url + "\n" + f.lastError);
                h.content.setTextColor(RssColors.error(RssManageActivity.this));
            }
            // move-to-folder shortcut on the row's right side (tap opens the feed menu)
            h.move.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    RssDialogs.showFeedMenu(RssManageActivity.this, r.feed, new Runnable() {
                        @Override
                        public void run() {
                            load();
                        }
                    });
                }
            });
            return v;
        }
    }

    private static final class FolderHolder {
        LinearLayout root;
        ImageView icon;
        TextView title;
        TextView meta;
        View dot;
        TextView arrow;
        TextView more;
    }

    private static final class FeedHolder {
        RelativeLayout root;
        TextView title;
        TextView content;
        TextView author;
        View dot;
        TextView move;
    }

    /** Folder header: folder glyph + name + count/unread + "…" action + expand arrow. */
    private View buildFolderItem() {
        LinearLayout root = new LinearLayout(RssManageActivity.this);
        root.setOrientation(LinearLayout.HORIZONTAL);
        root.setGravity(Gravity.CENTER_VERTICAL);
        root.setBackgroundResource(R.drawable.list_background_selector);
        // v5.5.2: right side of the folder header is decluttered. The unread dot now leads
        // the folder name (it is a status marker, not an action), leaving only two
        // controls on the right: the collapse arrow (28dp) and the "…" menu (40dp round
        // touch target, 4dp gap). The "…" sits at the far right so it lines up with the
        // "…" of every feed row below (one shared action column, centre 32dp from edge).
        // v7.2c: inside the narrow phone-shaped overlay panel the row tightens its padding,
        // icon and action columns so the folder name and count line fit on one line.
        boolean compact = RssLandscape.isCompactPanel(this);
        int padL = dp(compact ? 10 : 14);
        int padR = dp(compact ? 8 : 12);
        int iconSize = dp(compact ? 20 : 24);
        int iconGap = dp(compact ? 8 : 10);
        int arrowW = dp(compact ? 24 : 28);
        int moreW = dp(compact ? 36 : 40);
        root.setPadding(padL, dp(12), padR, dp(12));
        root.setLayoutParams(new ListView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        ImageView icon = new ImageView(RssManageActivity.this);
        int folderIcon = iconRes(R.drawable.standard_icon_share_selector, "rss_ic_folder");
        if (folderIcon == R.drawable.standard_icon_share_selector) {
            folderIcon = R.drawable.ic_more_normal;
        }
        icon.setImageResource(folderIcon);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams lpIcon = new LinearLayout.LayoutParams(iconSize, iconSize);
        lpIcon.rightMargin = iconGap;
        root.addView(icon, lpIcon);

        LinearLayout texts = new LinearLayout(RssManageActivity.this);
        texts.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams lpTexts = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lpTexts.rightMargin = dp(4);
        root.addView(texts, lpTexts);

        LinearLayout titleLine = new LinearLayout(RssManageActivity.this);
        titleLine.setOrientation(LinearLayout.HORIZONTAL);
        titleLine.setGravity(Gravity.CENTER_VERTICAL);
        texts.addView(titleLine, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // v5.5.4: the unread dot now trails the folder name (immediately after the text)
        // instead of leading it, so a fully-read folder no longer shows a blank gap at the
        // start of the row. The title is wrap_content capped to the remaining width so the
        // dot always hugs the text and still fits before the right-hand action column.
        int titleMax = panelAwareWidth()
                - dp(compact ? (10 + 8 + 20 + 8 + 4 + 24 + 36 + 4 + 7 + 7)
                             : (14 + 12 + 24 + 10 + 4 + 28 + 40 + 4 + 7 + 7));

        TextView title = new TextView(RssManageActivity.this);
        title.setTextSize(compact ? 15f : 16f);
        title.setTextColor(RssColors.title(RssManageActivity.this));
        title.getPaint().setFakeBoldText(true);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setMaxWidth(Math.max(dp(40), titleMax));
        LinearLayout.LayoutParams lpTitle = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleLine.addView(title, lpTitle);

        View dot = new View(RssManageActivity.this);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(RssColors.accent(RssManageActivity.this));
        dot.setBackgroundDrawable(g);
        LinearLayout.LayoutParams lpDot = new LinearLayout.LayoutParams(dp(7), dp(7));
        lpDot.leftMargin = dp(7);
        titleLine.addView(dot, lpDot);

        TextView meta = new TextView(RssManageActivity.this);
        meta.setTextSize(compact ? 11f : 12f);
        meta.setTextColor(RssColors.meta(RssManageActivity.this));
        meta.setSingleLine(true);
        meta.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams lpMeta = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpMeta.topMargin = dp(3);
        texts.addView(meta, lpMeta);

        TextView arrow = new TextView(RssManageActivity.this);
        arrow.setTextSize(compact ? 13f : 14f);
        arrow.setTextColor(RssColors.meta(RssManageActivity.this));
        arrow.setGravity(Gravity.CENTER);
        arrow.setContentDescription("展开或收起文件夹");
        root.addView(arrow, new LinearLayout.LayoutParams(arrowW, dp(compact ? 36 : 40)));

        TextView more = new TextView(RssManageActivity.this);
        more.setText("\u22EF");
        more.setTextSize(compact ? 18f : 20f);
        more.setTextColor(RssColors.meta(RssManageActivity.this));
        more.setGravity(Gravity.CENTER);
        more.setClickable(true);
        more.setBackgroundDrawable(RssDialog.pressBg(RssManageActivity.this, 20));
        more.setContentDescription("文件夹操作");
        LinearLayout.LayoutParams lpMore = new LinearLayout.LayoutParams(moreW, dp(compact ? 36 : 40));
        lpMore.leftMargin = dp(4);
        root.addView(more, lpMore);

        FolderHolder h = new FolderHolder();
        h.root = root;
        h.icon = icon;
        h.title = title;
        h.meta = meta;
        h.dot = dot;
        h.arrow = arrow;
        h.more = more;
        root.setTag(h);
        return root;
    }

    /** Feed row: indented under its folder; title + unread dot + URL + meta. */
    private View buildFeedItem() {
        RelativeLayout root = new RelativeLayout(RssManageActivity.this);
        root.setBackgroundResource(R.drawable.list_background_selector);
        root.setLayoutParams(new ListView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        // v5.5.2: the right side of the row gets breathing room. The unread dot now leads
        // the title (same as the folder header), so the right side holds one control only:
        // the "…" is a 40dp round touch target (pressBg) whose centre sits 32dp from the
        // screen edge — the same column as the folder header's "…" above. Title, URL and
        // meta lines stop 8dp short of that touch target.
        // v7.2c: compact metrics inside the narrow phone-shaped overlay panel.
        boolean compact = RssLandscape.isCompactPanel(this);
        int bodyPadL = dp(compact ? 28 : 44);
        int bodyPadR = dp(compact ? 8 : 12);
        int actionCol = dp(compact ? 40 : 48);
        int actionSize = dp(compact ? 36 : 40);

        RelativeLayout body = new RelativeLayout(RssManageActivity.this);
        body.setPadding(bodyPadL, dp(12), bodyPadR, dp(12));
        root.addView(body, new RelativeLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout titleLine = new LinearLayout(RssManageActivity.this);
        titleLine.setId(R.id.title);
        titleLine.setOrientation(LinearLayout.HORIZONTAL);
        titleLine.setGravity(Gravity.CENTER_VERTICAL);
        RelativeLayout.LayoutParams lpTitleLine = new RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpTitleLine.addRule(RelativeLayout.ALIGN_PARENT_TOP);
        lpTitleLine.rightMargin = actionCol;
        body.addView(titleLine, lpTitleLine);

        // v5.5.4: the unread dot trails the feed title (hugging the text) instead of leading
        // it, so a fully-read feed no longer leaves a blank gap at the start of the row.
        // The title is wrap_content capped to the remaining width; URL/meta lines below are
        // unchanged. The right side keeps only the 40dp "…" action column.
        int feedTitleMax = panelAwareWidth()
                - dp(compact ? (28 + 8 + 40 + 7 + 7) : (44 + 12 + 48 + 7 + 7));

        TextView title = new TextView(RssManageActivity.this);
        title.setTextSize(compact ? 14.5f : 15.5f);
        title.setTextColor(RssColors.title(RssManageActivity.this));
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setMaxWidth(Math.max(dp(40), feedTitleMax));
        titleLine.addView(title, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        View dot = new View(RssManageActivity.this);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(RssColors.accent(RssManageActivity.this));
        dot.setBackgroundDrawable(g);
        LinearLayout.LayoutParams lpDot = new LinearLayout.LayoutParams(dp(7), dp(7));
        lpDot.leftMargin = dp(7);
        titleLine.addView(dot, lpDot);

        TextView content = new TextView(RssManageActivity.this);
        content.setId(R.id.content);
        content.setTextSize(compact ? 12f : 12.5f);
        content.setTextColor(RssColors.summary(RssManageActivity.this));
        content.setMaxLines(2);
        content.setEllipsize(TextUtils.TruncateAt.END);
        RelativeLayout.LayoutParams lpContent = new RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpContent.addRule(RelativeLayout.BELOW, R.id.title);
        lpContent.topMargin = dp(4);
        lpContent.rightMargin = actionCol;
        body.addView(content, lpContent);

        TextView author = new TextView(RssManageActivity.this);
        author.setId(R.id.author);
        author.setTextSize(compact ? 11.5f : 12f);
        author.setTextColor(RssColors.meta(RssManageActivity.this));
        if (compact) {
            // narrow panel: let the unread/update line wrap instead of clipping the date
            author.setSingleLine(false);
            author.setMaxLines(2);
            author.setEllipsize(TextUtils.TruncateAt.END);
        } else {
            author.setSingleLine(true);
        }
        RelativeLayout.LayoutParams lpAuthor = new RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpAuthor.addRule(RelativeLayout.BELOW, R.id.content);
        lpAuthor.topMargin = dp(3);
        lpAuthor.rightMargin = actionCol;
        body.addView(author, lpAuthor);

        TextView move = new TextView(RssManageActivity.this);
        move.setText("\u22EF");
        move.setTextSize(compact ? 18f : 20f);
        move.setTextColor(RssColors.meta(RssManageActivity.this));
        move.setGravity(Gravity.CENTER);
        move.setClickable(true);
        move.setBackgroundDrawable(RssDialog.pressBg(RssManageActivity.this, 20));
        move.setContentDescription("订阅操作");
        RelativeLayout.LayoutParams lpMove = new RelativeLayout.LayoutParams(actionSize, actionSize);
        lpMove.addRule(RelativeLayout.ALIGN_PARENT_RIGHT);
        lpMove.addRule(RelativeLayout.CENTER_VERTICAL);
        body.addView(move, lpMove);

        FeedHolder h = new FeedHolder();
        h.root = root;
        h.title = title;
        h.content = content;
        h.author = author;
        h.dot = dot;
        h.move = move;
        root.setTag(h);
        return root;
    }
}

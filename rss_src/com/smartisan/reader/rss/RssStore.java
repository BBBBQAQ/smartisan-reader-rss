package com.smartisan.reader.rss;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class RssStore extends SQLiteOpenHelper {
    private static final String DB_NAME = "rss_reader.db";
    /** v4.4: schema 2 adds feeds.category and feeds.title_custom; v4.6: schema 3 adds feeds.layout_plan;
     *  v5.0: schema 4 adds articles.raw_content (and the legacy article_plans table, kept for
     *  upgrade compatibility only — the AI single-article correction layer was removed in v5.1);
     *  v5.5.6: schema 10 adds feeds.etag and feeds.last_modified for conditional GET (304). */
    private static final int DB_VERSION = 10;
    /** v5.5.6: articles kept per feed on refresh; older *read* rows are pruned (unread never deleted). */
    public static final int KEEP_ARTICLES_PER_FEED = 200;
    private static RssStore sInstance;

    /** Canonical value stored for the default group (displayed as "未分类"). */
    public static final String DEFAULT_CATEGORY = "";
    public static final String DEFAULT_CATEGORY_LABEL = "未分类";

    /** v7.1r: home list read-state filter values (全部 / 未读 / 已读). */
    public static final int READ_FILTER_ALL = 0;
    public static final int READ_FILTER_UNREAD = 1;
    public static final int READ_FILTER_READ = 2;

    /** v7.1r: SQL condition (without leading AND) matching a read-state filter, or null for 全部. */
    private static String readFilterSql(int readFilter, boolean keepCurrent) {
        if (readFilter == READ_FILTER_UNREAD) {
            return keepCurrent ? "(IFNULL(a.read,0)=0 OR a.id=?) " : "IFNULL(a.read,0)=0 ";
        }
        if (readFilter == READ_FILTER_READ) {
            return keepCurrent ? "(IFNULL(a.read,0)<>0 OR a.id=?) " : "IFNULL(a.read,0)<>0 ";
        }
        return null;
    }

    public static synchronized RssStore get(Context context) {
        if (sInstance == null) {
            sInstance = new RssStore(context.getApplicationContext());
        }
        return sInstance;
    }

    /** v5.6.16: application context used to nudge the home screen widget after writes. */
    private final Context appCtx;

    private RssStore(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
        Context app = null;
        try {
            app = context.getApplicationContext();
        } catch (Throwable ignored) {
        }
        appCtx = app != null ? app : context;
    }

    /** v5.6.16: asks the widget to re-render; coalesced onto its own worker, never blocks writes. */
    private void widgetChanged() {
        try {
            if (appCtx != null) RssWidgetProvider.requestUpdate(appCtx);
        } catch (Throwable ignored) {
        }
    }

    /** Normalizes a user-entered category: trims, maps the default label and blanks to "". */
    public static String normalizeCategory(String category) {
        if (category == null) return DEFAULT_CATEGORY;
        String c = category.trim();
        if (c.length() == 0 || DEFAULT_CATEGORY_LABEL.equals(c)) return DEFAULT_CATEGORY;
        return c;
    }

    /** v5.5.7: home tab label — appends the unread count when positive ("Tech (3)"). */
    public static String tabLabel(String base, int count) {
        String b = base == null ? "" : base;
        return count > 0 ? b + " (" + count + ")" : b;
    }

    /** Display label for a stored category value. */
    public static String displayCategory(String category) {
        String c = normalizeCategory(category);
        return c.length() == 0 ? DEFAULT_CATEGORY_LABEL : c;
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE feeds ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "url TEXT NOT NULL UNIQUE,"
                + "title TEXT,"
                + "site_url TEXT,"
                + "last_update INTEGER DEFAULT 0,"
                + "last_error TEXT,"
                + "category TEXT DEFAULT '',"
                + "title_custom INTEGER DEFAULT 0,"
                + "layout_plan TEXT DEFAULT '',"
                + "etag TEXT DEFAULT '',"
                + "last_modified TEXT DEFAULT '')");
        db.execSQL("CREATE TABLE IF NOT EXISTS categories ("
                + "name TEXT PRIMARY KEY,"
                + "position INTEGER DEFAULT 0)");
        db.execSQL("CREATE TABLE articles ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "feed_id INTEGER NOT NULL,"
                + "guid_key TEXT NOT NULL,"
                + "title TEXT,"
                + "link TEXT,"
                + "author TEXT,"
                + "pub_time INTEGER DEFAULT 0,"
                + "summary TEXT,"
                + "content TEXT,"
                + "raw_content TEXT,"
                + "image TEXT,"
                + "read INTEGER DEFAULT 0,"
                + "tr_cache TEXT,"
                + "tr_sig TEXT,"
                + "ai_summary TEXT,"
                + "ai_sig TEXT,"
                + "UNIQUE(feed_id, guid_key))");
        db.execSQL("CREATE INDEX idx_articles_feed_time ON articles(feed_id, pub_time DESC)");
        db.execSQL("CREATE INDEX idx_articles_time ON articles(pub_time DESC)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            // v4.4: custom feed categories + user-renamed titles. Existing subscriptions fall
            // into the default "未分类" group (empty string).
            try {
                db.execSQL("ALTER TABLE feeds ADD COLUMN category TEXT DEFAULT ''");
            } catch (Exception ignored) {
            }
            try {
                db.execSQL("ALTER TABLE feeds ADD COLUMN title_custom INTEGER DEFAULT 0");
            } catch (Exception ignored) {
            }
        }
        if (oldVersion < 3) {
            // v4.6: per-feed layout plan (JSON, empty = default layout)
            try {
                db.execSQL("ALTER TABLE feeds ADD COLUMN layout_plan TEXT DEFAULT ''");
            } catch (Exception ignored) {
            }
        }
        if (oldVersion < 4) {
            // v5.0: keep the original HTML untouched
            try {
                db.execSQL("ALTER TABLE articles ADD COLUMN raw_content TEXT");
            } catch (Exception ignored) {
            }
            // backfill: existing rows had their feed content as the only copy
            try {
                db.execSQL("UPDATE articles SET raw_content=content WHERE raw_content IS NULL");
            } catch (Exception ignored) {
            }
        }
        if (oldVersion < 6) {
            // v5.4: drop the legacy per-article AI plan table (unused since v5.1)
            try {
                db.execSQL("DROP TABLE IF EXISTS article_plans");
            } catch (Exception ignored) {
            }
        }
        if (oldVersion < 7) {
            // v5.4: persistent category folders (empty categories survive without subscriptions)
            try {
                db.execSQL("CREATE TABLE IF NOT EXISTS categories ("
                        + "name TEXT PRIMARY KEY,"
                        + "position INTEGER DEFAULT 0)");
            } catch (Exception ignored) {
            }
        }
        if (oldVersion < 5) {
            // v6.0: purge legacy AI-era layout plans; rule plans are regenerated automatically
            Cursor c = null;
            try {
                c = db.query("feeds", new String[]{"id", "layout_plan"}, null, null, null, null, null);
                List<Long> drop = new ArrayList<Long>();
                while (c != null && c.moveToNext()) {
                    long id = c.getLong(0);
                    String lp = c.getString(1);
                    if (lp != null && lp.trim().length() > 0 && !RssLayout.isRulePlan(lp)) drop.add(id);
                }
                for (Long id : drop) {
                    db.execSQL("UPDATE feeds SET layout_plan='' WHERE id=?", new Object[]{id});
                }
            } catch (Exception ignored) {
            } finally {
                if (c != null) c.close();
            }
        }
        if (oldVersion < 10) {
            // v5.5.6: HTTP validators for conditional GET (ETag / Last-Modified; 304 skips parsing)
            try {
                db.execSQL("ALTER TABLE feeds ADD COLUMN etag TEXT DEFAULT ''");
            } catch (Exception ignored) {
            }
            try {
                db.execSQL("ALTER TABLE feeds ADD COLUMN last_modified TEXT DEFAULT ''");
            } catch (Exception ignored) {
            }
        }
        if (oldVersion < 9) {
            // v5.5.5: cache AI translation (JSON of paragraph index -> translation) and the
            // AI summary on the article row, together with the AI settings signature that
            // produced them so stale results are ignored after the model / prompt changes.
            try {
                db.execSQL("ALTER TABLE articles ADD COLUMN tr_cache TEXT");
            } catch (Exception ignored) {
            }
            try {
                db.execSQL("ALTER TABLE articles ADD COLUMN tr_sig TEXT");
            } catch (Exception ignored) {
            }
            try {
                db.execSQL("ALTER TABLE articles ADD COLUMN ai_summary TEXT");
            } catch (Exception ignored) {
            }
            try {
                db.execSQL("ALTER TABLE articles ADD COLUMN ai_sig TEXT");
            } catch (Exception ignored) {
            }
        }
        if (oldVersion < 8) {
            // v5.5.3: user-sortable categories. Backfill a complete, persisted order in the
            // legacy display order (categories in use by first subscription, then empty
            // folders by their previous position) so existing users see no reordering.
            try {
                List<String> order = new ArrayList<>();
                Cursor c = null;
                try {
                    c = db.rawQuery("SELECT category, MIN(id) AS first_id FROM feeds GROUP BY category ORDER BY first_id ASC", null);
                    while (c != null && c.moveToNext()) {
                        String cat = normalizeCategory(c.getString(0));
                        if (!order.contains(cat)) order.add(cat);
                    }
                } finally {
                    if (c != null) c.close();
                }
                Cursor c2 = null;
                try {
                    c2 = db.rawQuery("SELECT name FROM categories ORDER BY position ASC, name ASC", null);
                    while (c2 != null && c2.moveToNext()) {
                        String cat = normalizeCategory(c2.getString(0));
                        if (!order.contains(cat)) order.add(cat);
                    }
                } finally {
                    if (c2 != null) c2.close();
                }
                db.execSQL("DELETE FROM categories");
                for (int i = 0; i < order.size(); i++) {
                    ContentValues cv = new ContentValues();
                    cv.put("name", order.get(i));
                    cv.put("position", i);
                    db.insertWithOnConflict("categories", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
                }
            } catch (Exception ignored) {
            }
        }
    }

    private static RssFeed readFeed(Cursor c) {
        RssFeed f = new RssFeed();
        f.id = c.getLong(c.getColumnIndex("id"));
        f.url = c.getString(c.getColumnIndex("url"));
        f.title = c.getString(c.getColumnIndex("title"));
        f.siteUrl = c.getString(c.getColumnIndex("site_url"));
        f.lastUpdate = c.getLong(c.getColumnIndex("last_update"));
        f.lastError = c.getString(c.getColumnIndex("last_error"));
        int ci = c.getColumnIndex("category");
        f.category = ci >= 0 ? normalizeCategory(c.getString(ci)) : DEFAULT_CATEGORY;
        int ti = c.getColumnIndex("title_custom");
        f.titleCustom = ti >= 0 && c.getInt(ti) != 0;
        int li = c.getColumnIndex("layout_plan");
        String lp = li >= 0 && c.getString(li) != null ? c.getString(li) : "";
        // v6.0: drop legacy AI-era plans on read; only rule-based plans are kept
        if (lp.trim().length() > 0 && !RssLayout.isRulePlan(lp)) lp = "";
        f.layoutPlan = lp;
        int ei = c.getColumnIndex("etag");
        f.etag = ei >= 0 && c.getString(ei) != null ? c.getString(ei) : "";
        int mi = c.getColumnIndex("last_modified");
        f.lastModified = mi >= 0 && c.getString(mi) != null ? c.getString(mi) : "";
        return f;
    }

    public synchronized List<RssFeed> getFeeds() {
        List<RssFeed> out = new ArrayList<>();
        Cursor c = null;
        try {
            c = getReadableDatabase().query("feeds", null, null, null, null, null, "id ASC");
            while (c != null && c.moveToNext()) {
                out.add(readFeed(c));
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
        return out;
    }

    public synchronized RssFeed getFeed(long id) {
        Cursor c = null;
        try {
            c = getReadableDatabase().query("feeds", null, "id=?", new String[]{String.valueOf(id)}, null, null, null);
            if (c != null && c.moveToFirst()) {
                return readFeed(c);
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
        return null;
    }

    public synchronized RssFeed findFeedByUrl(String url) {
        Cursor c = null;
        try {
            c = getReadableDatabase().query("feeds", null, "url=?", new String[]{url}, null, null, null);
            if (c != null && c.moveToFirst()) {
                return readFeed(c);
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
        return null;
    }

    public synchronized long addFeed(String url, String title, String siteUrl) {
        return addFeed(url, title, siteUrl, DEFAULT_CATEGORY);
    }

    public synchronized long addFeed(String url, String title, String siteUrl, String category) {
        String cat = normalizeCategory(category);
        ContentValues v = new ContentValues();
        v.put("url", url);
        v.put("title", title == null ? url : title);
        v.put("site_url", siteUrl);
        v.put("last_update", System.currentTimeMillis());
        v.put("category", cat);
        v.put("title_custom", 0);
        v.put("layout_plan", "");
        long id = getWritableDatabase().insertWithOnConflict("feeds", null, v, SQLiteDatabase.CONFLICT_REPLACE);
        ensureCategoryRow(cat);
        widgetChanged();
        return id;
    }

    /**
     * v5.4: makes sure a category has a folder row so it keeps its position.
     * v5.5.3: the default group ("") is persisted as well (it is hidden by getCategories()
     * while it has no feeds) so every visible folder can be reordered uniformly.
     */
    private void ensureCategoryRow(String category) {
        String cat = normalizeCategory(category);
        try {
            Cursor c = null;
            try {
                c = getReadableDatabase().rawQuery("SELECT 1 FROM categories WHERE name=?", new String[]{cat});
                if (c != null && c.moveToFirst()) return;
            } finally {
                if (c != null) c.close();
            }
            int pos = 0;
            Cursor pc = null;
            try {
                pc = getReadableDatabase().rawQuery("SELECT IFNULL(MAX(position),0)+1 FROM categories", null);
                if (pc != null && pc.moveToFirst()) pos = pc.getInt(0);
            } finally {
                if (pc != null) pc.close();
            }
            ContentValues cv = new ContentValues();
            cv.put("name", cat);
            cv.put("position", pos);
            getWritableDatabase().insertWithOnConflict("categories", null, cv, SQLiteDatabase.CONFLICT_IGNORE);
        } catch (Exception ignored) {
        }
    }

    /**
     * v5.5.6: stores the HTTP validators echoed by the last 200 response (null = clear, since
     * the representation changed and the old validator no longer applies).
     */
    public synchronized void updateFeedValidators(long id, String etag, String lastModified) {
        ContentValues v = new ContentValues();
        v.put("etag", etag == null ? "" : etag);
        v.put("last_modified", lastModified == null ? "" : lastModified);
        getWritableDatabase().update("feeds", v, "id=?", new String[]{String.valueOf(id)});
    }

    /**
     * v5.5.6: keeps the newest {@code keep} articles of a feed and deletes older *read* rows.
     * Unread articles are never deleted regardless of age. Returns the number of rows removed.
     */
    public synchronized int pruneArticles(long feedId, int keep) {
        if (feedId <= 0) return 0;
        if (keep < 0) keep = 0;
        try {
            String where = "feed_id=? AND read=1 AND id NOT IN "
                    + "(SELECT id FROM articles WHERE feed_id=? ORDER BY pub_time DESC, id DESC LIMIT ?)";
            String[] args = new String[]{String.valueOf(feedId), String.valueOf(feedId), String.valueOf(keep)};
            return getWritableDatabase().delete("articles", where, args);
        } catch (Exception e) {
            return 0;
        }
    }

    public synchronized void updateFeedMeta(long id, String title, String siteUrl, long lastUpdate, String lastError) {
        ContentValues v = new ContentValues();
        if (title != null && title.length() > 0) v.put("title", title);
        if (siteUrl != null) v.put("site_url", siteUrl);
        v.put("last_update", lastUpdate);
        v.put("last_error", lastError);
        getWritableDatabase().update("feeds", v, "id=?", new String[]{String.valueOf(id)});
    }

    /** v4.4: updates the editable fields of a feed (title, custom-title flag, category). */
    public synchronized void updateFeedInfo(long id, String title, boolean titleCustom, String category) {
        ContentValues v = new ContentValues();
        if (title != null && title.length() > 0) v.put("title", title);
        v.put("title_custom", titleCustom ? 1 : 0);
        v.put("category", normalizeCategory(category));
        getWritableDatabase().update("feeds", v, "id=?", new String[]{String.valueOf(id)});
        ensureCategoryRow(category);
        widgetChanged();
    }

    /** v4.4: updates the feed URL (and discovered site URL) without touching the row id. */
    public synchronized void updateFeedUrl(long id, String url, String siteUrl) {
        ContentValues v = new ContentValues();
        v.put("url", url);
        if (siteUrl != null) v.put("site_url", siteUrl);
        getWritableDatabase().update("feeds", v, "id=?", new String[]{String.valueOf(id)});
        widgetChanged();
    }

    /** v4.6: stores (or clears, with "") the per-feed layout plan JSON. */
    public synchronized void setFeedLayoutPlan(long id, String planJson) {
        ContentValues v = new ContentValues();
        v.put("layout_plan", planJson == null ? "" : planJson);
        getWritableDatabase().update("feeds", v, "id=?", new String[]{String.valueOf(id)});
    }

    public synchronized void setFeedCategory(long id, String category) {
        ContentValues v = new ContentValues();
        v.put("category", normalizeCategory(category));
        getWritableDatabase().update("feeds", v, "id=?", new String[]{String.valueOf(id)});
        ensureCategoryRow(category);
    }

    /**
     * v4.4: distinct categories currently in use.
     * v5.4: persisted category folders (see {@link #addCategory}) are included as well, even
     * when they are empty, so folders survive without subscriptions.
     * v5.5.3: the order is the persisted, user-sortable one ({@code categories.position});
     * categories still missing a row (very old databases) are appended in first-subscription
     * order. The default group ("") is only listed while it has subscriptions.
     */
    public synchronized List<String> getCategories() {
        List<String> out = new ArrayList<>();
        Cursor c = null;
        try {
            // 1) persisted order (v5.5.3: sortable by the user)
            try {
                c = getReadableDatabase().rawQuery("SELECT name FROM categories ORDER BY position ASC, name ASC", null);
                while (c != null && c.moveToNext()) {
                    String cat = normalizeCategory(c.getString(0));
                    if (!out.contains(cat)) out.add(cat);
                }
            } catch (Exception ignored) {
                // categories table missing (very old db): fall through to feeds
            } finally {
                if (c != null) c.close();
                c = null;
            }
            // 2) categories in use without a folder row, in first-subscription order
            c = getReadableDatabase().rawQuery(
                    "SELECT category, MIN(id) AS first_id FROM feeds GROUP BY category ORDER BY first_id ASC", null);
            while (c != null && c.moveToNext()) {
                String cat = normalizeCategory(c.getString(0));
                if (!out.contains(cat)) out.add(cat);
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
        // 3) 未分类 only shows while it actually holds subscriptions
        if (out.contains(DEFAULT_CATEGORY) && countFeedsInCategory(DEFAULT_CATEGORY) == 0) {
            out.remove(DEFAULT_CATEGORY);
        }
        return out;
    }

    /**
     * v5.5.3: persists the full display order of categories ("" = 未分类 allowed). Every
     * entry gets position = index; missing rows (including the default group) are created.
     */
    public synchronized boolean setCategoryOrder(List<String> order) {
        if (order == null) return false;
        try {
            SQLiteDatabase db = getWritableDatabase();
            db.beginTransaction();
            try {
                for (int i = 0; i < order.size(); i++) {
                    String cat = normalizeCategory(order.get(i));
                    ContentValues cv = new ContentValues();
                    cv.put("name", cat);
                    cv.put("position", i);
                    db.insertWithOnConflict("categories", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
                }
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * v5.5.3: moves a category one slot up (delta = -1) or down (delta = +1) in the
     * persisted order. Returns false when the move is out of range.
     */
    public synchronized boolean moveCategory(String category, int delta) {
        String cat = normalizeCategory(category);
        List<String> order = getCategories();
        int idx = order.indexOf(cat);
        int to = idx + delta;
        if (idx < 0 || to < 0 || to >= order.size()) return false;
        String other = order.get(to);
        order.set(to, cat);
        order.set(idx, other);
        return setCategoryOrder(order);
    }

    /** v5.4: creates a persisted (possibly empty) category folder. Returns false when blank or existing. */
    public synchronized boolean addCategory(String name) {
        String cat = normalizeCategory(name);
        if (cat.length() == 0) return false;
        if (getCategories().contains(cat)) return false;
        try {
            int pos = 0;
            Cursor c = null;
            try {
                c = getReadableDatabase().rawQuery("SELECT IFNULL(MAX(position),0)+1 FROM categories", null);
                if (c != null && c.moveToFirst()) pos = c.getInt(0);
            } finally {
                if (c != null) c.close();
            }
            ContentValues v = new ContentValues();
            v.put("name", cat);
            v.put("position", pos);
            getWritableDatabase().insertWithOnConflict("categories", null, v, SQLiteDatabase.CONFLICT_IGNORE);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** v5.4: renames a persisted folder and every feed in it. Returns the number of feeds updated. */
    public synchronized int renameCategory(String oldCategory, String newCategory) {
        String from = normalizeCategory(oldCategory);
        String to = normalizeCategory(newCategory);
        if (from.equals(to)) return 0;
        ContentValues v = new ContentValues();
        v.put("category", to);
        int n;
        if (from.length() == 0) {
            n = getWritableDatabase().update("feeds", v, "category IS NULL OR category=''", null);
        } else {
            n = getWritableDatabase().update("feeds", v, "category=?", new String[]{from});
        }
        // keep the folder table in sync (a renamed folder stays a folder at its old position)
        try {
            int oldPos = -1;
            Cursor pc = null;
            try {
                pc = getReadableDatabase().rawQuery("SELECT position FROM categories WHERE name=?",
                        new String[]{from});
                if (pc != null && pc.moveToFirst()) oldPos = pc.getInt(0);
            } finally {
                if (pc != null) pc.close();
            }
            getWritableDatabase().delete("categories", "name=?", new String[]{from});
            if (to.length() > 0) {
                ContentValues cv = new ContentValues();
                cv.put("name", to);
                cv.put("position", oldPos >= 0 ? oldPos : 0);
                getWritableDatabase().insertWithOnConflict("categories", null, cv, SQLiteDatabase.CONFLICT_IGNORE);
            } else if (oldPos >= 0) {
                // v5.5.3: feeds fell back to 未分类 — keep the default group at the deleted
                // folder's position when it has no persisted row yet
                ContentValues cv = new ContentValues();
                cv.put("name", DEFAULT_CATEGORY);
                cv.put("position", oldPos);
                getWritableDatabase().insertWithOnConflict("categories", null, cv, SQLiteDatabase.CONFLICT_IGNORE);
            }
        } catch (Exception ignored) {
        }
        return n;
    }

    /** v4.4: moves every feed of a category back to the default group (and drops the folder). */
    public synchronized int deleteCategory(String category) {
        String cat = normalizeCategory(category);
        int n = renameCategory(cat, DEFAULT_CATEGORY);
        try {
            if (cat.length() > 0) getWritableDatabase().delete("categories", "name=?", new String[]{cat});
        } catch (Exception ignored) {
        }
        return n;
    }

    /** v5.4: number of feeds in a category ("" = default group). */
    public synchronized int countFeedsInCategory(String category) {
        String cat = normalizeCategory(category);
        Cursor c = null;
        try {
            String sql = cat.length() == 0
                    ? "SELECT COUNT(*) FROM feeds WHERE IFNULL(category,'')=''"
                    : "SELECT COUNT(*) FROM feeds WHERE category=?";
            c = cat.length() == 0
                    ? getReadableDatabase().rawQuery(sql, null)
                    : getReadableDatabase().rawQuery(sql, new String[]{cat});
            if (c != null && c.moveToFirst()) return c.getInt(0);
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
        return 0;
    }

    /** v5.4: total unread articles of all feeds in a category ("" = default group). */
    public synchronized int unreadCountInCategory(String category) {
        String cat = normalizeCategory(category);
        Cursor c = null;
        try {
            String sql = "SELECT COUNT(*) FROM articles WHERE read=0 AND feed_id IN (SELECT id FROM feeds WHERE "
                    + (cat.length() == 0 ? "IFNULL(category,'')=''" : "category=?") + ")";
            c = cat.length() == 0
                    ? getReadableDatabase().rawQuery(sql, null)
                    : getReadableDatabase().rawQuery(sql, new String[]{cat});
            if (c != null && c.moveToFirst()) return c.getInt(0);
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
        return 0;
    }

    /** v4.4: removes all articles of one feed (used when its URL is changed). */
    public synchronized void deleteArticlesForFeed(long feedId) {
        getWritableDatabase().delete("articles", "feed_id=?", new String[]{String.valueOf(feedId)});
        widgetChanged();
    }

    public synchronized void deleteFeed(long id) {
        getWritableDatabase().delete("articles", "feed_id=?", new String[]{String.valueOf(id)});
        getWritableDatabase().delete("feeds", "id=?", new String[]{String.valueOf(id)});
        widgetChanged();
    }

    /** Insert or update an article; returns true if it was newly inserted. */
    public synchronized boolean upsertArticle(RssItem it) {
        if (it == null || it.feedId <= 0 || it.guidKey == null) return false;
        Cursor c = null;
        boolean isNew = true;
        String oldContent = null;
        String oldRaw = null;
        try {
            c = getReadableDatabase().query("articles", new String[]{"id", "content", "raw_content"}, "feed_id=? AND guid_key=?",
                    new String[]{String.valueOf(it.feedId), it.guidKey}, null, null, null);
            if (c != null && c.moveToFirst()) {
                it.id = c.getLong(0);
                oldContent = c.getString(1);
                oldRaw = c.getString(2);
                isNew = false;
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
        ContentValues v = new ContentValues();
        v.put("feed_id", it.feedId);
        v.put("guid_key", it.guidKey);
        v.put("title", it.title);
        v.put("link", it.link);
        v.put("author", it.author);
        v.put("pub_time", it.pubTime);
        v.put("summary", it.summary);
        v.put("image", it.image);
        if (isNew) {
            v.put("content", it.content);
            v.put("raw_content", it.rawContent != null ? it.rawContent : it.content);
            v.put("read", 0);
            long row = getWritableDatabase().insertWithOnConflict("articles", null, v, SQLiteDatabase.CONFLICT_REPLACE);
            if (it.id == 0) it.id = row;
        } else {
            // v5.0: raw_content always tracks the feed original. content is only replaced when it
            // still equals the original (never extracted); an extracted full-text body is kept
            // unless the refreshed feed body is actually longer.
            String newRaw = it.rawContent != null ? it.rawContent : it.content;
            boolean extracted = oldRaw != null && oldRaw.length() > 0
                    && oldContent != null && !oldContent.equals(oldRaw);
            boolean overwrite = !extracted || (it.content != null && it.content.length() > oldContent.length());
            if (overwrite) {
                v.put("content", it.content);
            }
            if (newRaw != null && newRaw.length() > 0) v.put("raw_content", newRaw);
            getWritableDatabase().update("articles", v, "feed_id=? AND guid_key=?",
                    new String[]{String.valueOf(it.feedId), it.guidKey});
        }
        return isNew;
    }

    private RssItem readItem(Cursor c) {
        RssItem it = new RssItem();
        it.id = c.getLong(c.getColumnIndex("id"));
        it.feedId = c.getLong(c.getColumnIndex("feed_id"));
        it.guidKey = c.getString(c.getColumnIndex("guid_key"));
        it.title = c.getString(c.getColumnIndex("title"));
        it.link = c.getString(c.getColumnIndex("link"));
        // v7.2al: clean display name and promo images cached by earlier versions
        it.author = RssSites.cleanAuthor(c.getString(c.getColumnIndex("author")), it.link);
        it.pubTime = c.getLong(c.getColumnIndex("pub_time"));
        it.summary = c.getString(c.getColumnIndex("summary"));
        it.content = c.getString(c.getColumnIndex("content"));
        int ri = c.getColumnIndex("raw_content");
        it.rawContent = ri >= 0 ? c.getString(ri) : null;
        if (it.rawContent == null || it.rawContent.length() == 0) it.rawContent = it.content;
        // v7.2al: hide promo artwork cached as an item image (tmtpost /tkrss/ app poster)
        it.image = RssSites.cleanCover(c.getString(c.getColumnIndex("image")), it.link);
        it.read = c.getInt(c.getColumnIndex("read")) != 0;
        int tci = c.getColumnIndex("tr_cache");
        it.trCache = tci >= 0 ? c.getString(tci) : null;
        int tsi = c.getColumnIndex("tr_sig");
        it.trSig = tsi >= 0 ? c.getString(tsi) : null;
        int asi = c.getColumnIndex("ai_summary");
        it.aiSummary = asi >= 0 ? c.getString(asi) : null;
        int asg = c.getColumnIndex("ai_sig");
        it.aiSig = asg >= 0 ? c.getString(asg) : null;
        return it;
    }

    private static final String SELECT_WITH_FEED =
            "SELECT a.id,a.feed_id,a.guid_key,a.title,a.link,a.author,a.pub_time,a.summary,a.content,a.raw_content,a.image,a.read,"
                    + "a.tr_cache,a.tr_sig,a.ai_summary,a.ai_sig,"
                    + "f.title AS feed_title, f.category AS feed_category, f.layout_plan AS feed_layout_plan "
                    + "FROM articles a LEFT JOIN feeds f ON f.id=a.feed_id ";

    public synchronized List<RssItem> getArticles(long feedId, String keyword, int limit) {
        return getArticles(feedId, null, keyword, limit);
    }

    /**
     * v4.4: queries articles. {@code feedId > 0} filters by feed; {@code category != null}
     * filters by the feed's category ("" = default group); {@code category == null} means all.
     */
    public synchronized List<RssItem> getArticles(long feedId, String category, String keyword, int limit) {
        return getArticles(feedId, category, keyword, limit, 0);
    }

    /**
     * v4.7: same as {@link #getArticles(long, String, String, int)} with an offset so the
     * home list can page through articles (pull-up load more) instead of loading everything.
     */
    public synchronized List<RssItem> getArticles(long feedId, String category, String keyword, int limit, int offset) {
        return getArticles(feedId, category, keyword, limit, offset, false);
    }

    /**
     * v5.5.8: same as the 5-arg overload, plus an "only unread" filter used by the home
     * page filter toggle. When {@code unreadOnly} is true only rows with read=0 are returned.
     */
    public synchronized List<RssItem> getArticles(long feedId, String category, String keyword,
                                                  int limit, int offset, boolean unreadOnly) {
        return getArticles(feedId, category, keyword, limit, offset,
                unreadOnly ? READ_FILTER_UNREAD : READ_FILTER_ALL);
    }

    /**
     * v7.1r: same as above with a three-way read-state filter (0 全部 / 1 未读 / 2 已读).
     */
    public synchronized List<RssItem> getArticles(long feedId, String category, String keyword,
                                                  int limit, int offset, int readFilter) {
        if (offset < 0) offset = 0;
        List<RssItem> out = new ArrayList<>();
        StringBuilder where = new StringBuilder();
        List<String> args = new ArrayList<>();
        if (feedId > 0) {
            where.append("a.feed_id=? ");
            args.add(String.valueOf(feedId));
        }
        if (category != null) {
            if (where.length() > 0) where.append("AND ");
            where.append("IFNULL(f.category,'')=? ");
            args.add(normalizeCategory(category));
        }
        String readCond = readFilterSql(readFilter, false);
        if (readCond != null) {
            if (where.length() > 0) where.append("AND ");
            where.append(readCond);
        }
        if (keyword != null && keyword.trim().length() > 0) {
            if (where.length() > 0) where.append("AND ");
            where.append("(a.title LIKE ? OR a.summary LIKE ? OR f.title LIKE ?) ");
            String kw = "%" + keyword.trim() + "%";
            args.add(kw);
            args.add(kw);
            args.add(kw);
        }
        String sql = SELECT_WITH_FEED + (where.length() > 0 ? "WHERE " + where : "")
                + " ORDER BY a.pub_time DESC, a.id DESC LIMIT " + limit + " OFFSET " + offset;
        Cursor c = null;
        try {
            c = getReadableDatabase().rawQuery(sql, args.toArray(new String[0]));
            while (c != null && c.moveToNext()) {
                RssItem it = readItem(c);
                it.feedTitle = c.getString(c.getColumnIndex("feed_title"));
                int ci = c.getColumnIndex("feed_category");
                it.feedCategory = ci >= 0 ? normalizeCategory(c.getString(ci)) : DEFAULT_CATEGORY;
                int li = c.getColumnIndex("feed_layout_plan");
                it.feedLayoutPlan = li >= 0 && c.getString(li) != null ? c.getString(li) : "";
                out.add(it);
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
        return out;
    }

    /**
     * v5.6.30: nearest article above / below {@code currentId} in the list order used by
     * the home page ({@code pub_time DESC, id DESC}), restricted to the same category tab,
     * search keyword and unread-only filter the reader entered from.
     *
     * @param newer true for the article directly above in the list (上一篇), false for the
     *              one directly below (下一篇)
     */
    public synchronized RssItem getAdjacentArticle(long currentId, long currentPubTime,
                                                   String category, String keyword,
                                                   boolean unreadOnly, boolean newer) {
        return getAdjacentArticle(currentId, currentPubTime, category, keyword,
                unreadOnly ? READ_FILTER_UNREAD : READ_FILTER_ALL, newer);
    }

    /** v7.1r: same as above with a three-way read-state filter (0 全部 / 1 未读 / 2 已读). */
    public synchronized RssItem getAdjacentArticle(long currentId, long currentPubTime,
                                                   String category, String keyword,
                                                   int readFilter, boolean newer) {
        if (currentId <= 0) return null;
        List<String> args = new ArrayList<>();
        StringBuilder where = new StringBuilder();
        if (category != null) {
            where.append("IFNULL(f.category,'')=? ");
            args.add(normalizeCategory(category));
        }
        if (readFilter != READ_FILTER_ALL) {
            // the current article may already have been marked read on open; keep it in its
            // own ordering set so its neighbours are still the ones shown in the list
            if (where.length() > 0) where.append("AND ");
            where.append(readFilterSql(readFilter, true));
            args.add(String.valueOf(currentId));
        }
        if (keyword != null && keyword.trim().length() > 0) {
            if (where.length() > 0) where.append("AND ");
            where.append("(a.title LIKE ? OR a.summary LIKE ? OR f.title LIKE ?) ");
            String kw = "%" + keyword.trim() + "%";
            args.add(kw);
            args.add(kw);
            args.add(kw);
        }
        if (where.length() > 0) where.append("AND ");
        if (newer) {
            where.append("(a.pub_time>? OR (a.pub_time=? AND a.id>?)) ");
            args.add(String.valueOf(currentPubTime));
            args.add(String.valueOf(currentPubTime));
            args.add(String.valueOf(currentId));
        } else {
            where.append("(a.pub_time<? OR (a.pub_time=? AND a.id<?)) ");
            args.add(String.valueOf(currentPubTime));
            args.add(String.valueOf(currentPubTime));
            args.add(String.valueOf(currentId));
        }
        String sql = SELECT_WITH_FEED + "WHERE " + where
                + (newer ? " ORDER BY a.pub_time ASC, a.id ASC LIMIT 1"
                         : " ORDER BY a.pub_time DESC, a.id DESC LIMIT 1");
        Cursor c = null;
        try {
            c = getReadableDatabase().rawQuery(sql, args.toArray(new String[0]));
            if (c != null && c.moveToNext()) {
                RssItem it = readItem(c);
                it.feedTitle = c.getString(c.getColumnIndex("feed_title"));
                int ci = c.getColumnIndex("feed_category");
                it.feedCategory = ci >= 0 ? normalizeCategory(c.getString(ci)) : DEFAULT_CATEGORY;
                int li = c.getColumnIndex("feed_layout_plan");
                it.feedLayoutPlan = li >= 0 && c.getString(li) != null ? c.getString(li) : "";
                return it;
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
        return null;
    }

    /**
     * v5.6.41: resolves the neighbour of {@code currentId} inside an explicit, ordered id
     * sequence (the list order captured when the article page was opened). In the
     * unread-only filter the read state changes as the reader moves, so a fresh SQL
     * "nearest unread" query drifts every time the article switches; a captured sequence
     * makes the hand-off walk a stable path (prev / next are simply the neighbours in the
     * sequence, no matter how many articles were already marked read).
     *
     * @param ids  ordered ids (newest first); may be null to fall back to SQL resolution
     * @param dir  -1 = previous (index - 1), +1 = next (index + 1)
     */
    public synchronized RssItem getNeighborInSequence(java.util.List<Long> ids, long currentId, int dir) {
        if (ids == null || ids.isEmpty() || currentId <= 0 || dir == 0) return null;
        int idx = -1;
        for (int i = 0; i < ids.size(); i++) {
            Long v = ids.get(i);
            if (v != null && v.longValue() == currentId) {
                idx = i;
                break;
            }
        }
        if (idx < 0) return null;
        int n = idx + (dir > 0 ? 1 : -1);
        if (n < 0 || n >= ids.size()) return null;
        Long nid = ids.get(n);
        return nid == null ? null : getArticle(nid.longValue());
    }

    /**
     * v5.6.41: id sequence of the list scope the reader entered from (same filter + order
     * as {@link #getArticles(long, String, String, int, int, boolean)}). Captured once when
     * the article page opens so neighbour resolution is stable across hand-offs.
     *
     * @param includeId article that must stay in the sequence even though opening it has
     *                  already flipped it to read (0 = none); it keeps its sorted position,
     *                  exactly like the unread-only list the reader tapped in
     */
    public synchronized java.util.List<Long> getScopeArticleIds(String category, String keyword,
                                                               boolean unreadOnly, long includeId) {
        return getScopeArticleIds(category, keyword,
                unreadOnly ? READ_FILTER_UNREAD : READ_FILTER_ALL, includeId);
    }

    /** v7.1r: same as above with a three-way read-state filter (0 全部 / 1 未读 / 2 已读). */
    public synchronized java.util.List<Long> getScopeArticleIds(String category, String keyword,
                                                               int readFilter, long includeId) {
        java.util.List<Long> out = new java.util.ArrayList<>();
        List<String> args = new ArrayList<>();
        StringBuilder where = new StringBuilder();
        if (category != null) {
            where.append("IFNULL(f.category,'')=? ");
            args.add(normalizeCategory(category));
        }
        if (readFilter != READ_FILTER_ALL) {
            if (where.length() > 0) where.append("AND ");
            if (includeId > 0) {
                where.append(readFilterSql(readFilter, true));
                args.add(String.valueOf(includeId));
            } else {
                where.append(readFilterSql(readFilter, false));
            }
        }
        if (keyword != null && keyword.trim().length() > 0) {
            if (where.length() > 0) where.append("AND ");
            where.append("(a.title LIKE ? OR a.summary LIKE ? OR f.title LIKE ?) ");
            String kw = "%" + keyword.trim() + "%";
            args.add(kw);
            args.add(kw);
            args.add(kw);
        }
        String sql = "SELECT a.id FROM articles a LEFT JOIN feeds f ON f.id=a.feed_id "
                + (where.length() > 0 ? "WHERE " + where : "")
                + " ORDER BY a.pub_time DESC, a.id DESC";
        Cursor c = null;
        try {
            c = getReadableDatabase().rawQuery(sql, args.toArray(new String[0]));
            while (c != null && c.moveToNext()) out.add(c.getLong(0));
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
        return out;
    }

    /**
     * v5.6.44: same as {@link #getScopeArticleIds(String, String, boolean, long)} restricted
     * to one subscription feed, used by the standalone feed page so the reader's prev / next
     * stay inside the feed the article was opened from.
     */
    public synchronized java.util.List<Long> getScopeArticleIdsForFeed(long feedId, String category,
                                                                      String keyword, boolean unreadOnly, long includeId) {
        return getScopeArticleIdsForFeed(feedId, category, keyword,
                unreadOnly ? READ_FILTER_UNREAD : READ_FILTER_ALL, includeId);
    }

    /** v7.1r: same as above with a three-way read-state filter (0 全部 / 1 未读 / 2 已读). */
    public synchronized java.util.List<Long> getScopeArticleIdsForFeed(long feedId, String category,
                                                                      String keyword, int readFilter, long includeId) {
        java.util.List<Long> out = new java.util.ArrayList<>();
        List<String> args = new ArrayList<>();
        StringBuilder where = new StringBuilder();
        if (feedId > 0) {
            where.append("a.feed_id=? ");
            args.add(String.valueOf(feedId));
        }
        if (category != null) {
            if (where.length() > 0) where.append("AND ");
            where.append("IFNULL(f.category,'')=? ");
            args.add(normalizeCategory(category));
        }
        if (readFilter != READ_FILTER_ALL) {
            if (where.length() > 0) where.append("AND ");
            if (includeId > 0) {
                where.append(readFilterSql(readFilter, true));
                args.add(String.valueOf(includeId));
            } else {
                where.append(readFilterSql(readFilter, false));
            }
        }
        if (keyword != null && keyword.trim().length() > 0) {
            if (where.length() > 0) where.append("AND ");
            where.append("(a.title LIKE ? OR a.summary LIKE ? OR f.title LIKE ?) ");
            String kw = "%" + keyword.trim() + "%";
            args.add(kw);
            args.add(kw);
            args.add(kw);
        }
        String sql = "SELECT a.id FROM articles a LEFT JOIN feeds f ON f.id=a.feed_id "
                + (where.length() > 0 ? "WHERE " + where : "")
                + " ORDER BY a.pub_time DESC, a.id DESC";
        Cursor c = null;
        try {
            c = getReadableDatabase().rawQuery(sql, args.toArray(new String[0]));
            while (c != null && c.moveToNext()) out.add(c.getLong(0));
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
        return out;
    }

    public synchronized RssItem getArticle(long id) {
        Cursor c = null;
        try {
            c = getReadableDatabase().rawQuery(SELECT_WITH_FEED + "WHERE a.id=?", new String[]{String.valueOf(id)});
            if (c != null && c.moveToFirst()) {
                RssItem it = readItem(c);
                it.feedTitle = c.getString(c.getColumnIndex("feed_title"));
                int ci = c.getColumnIndex("feed_category");
                it.feedCategory = ci >= 0 ? normalizeCategory(c.getString(ci)) : DEFAULT_CATEGORY;
                int li = c.getColumnIndex("feed_layout_plan");
                it.feedLayoutPlan = li >= 0 && c.getString(li) != null ? c.getString(li) : "";
                return it;
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
        return null;
    }

    public synchronized void setRead(long id, boolean read) {
        ContentValues v = new ContentValues();
        v.put("read", read ? 1 : 0);
        getWritableDatabase().update("articles", v, "id=?", new String[]{String.valueOf(id)});
        widgetChanged();
    }

    public synchronized void updateArticleContent(long id, String content, String image) {
        ContentValues v = new ContentValues();
        // v5.0: preserve the original HTML before replacing content with an extracted full text
        try {
            Cursor c = getReadableDatabase().query("articles", new String[]{"content", "raw_content"},
                    "id=?", new String[]{String.valueOf(id)}, null, null, null);
            if (c != null && c.moveToFirst()) {
                String cur = c.getString(0);
                String raw = c.getString(1);
                if ((raw == null || raw.length() == 0) && cur != null && cur.length() > 0) {
                    v.put("raw_content", cur);
                }
            }
            if (c != null) c.close();
        } catch (Exception ignored) {
        }
        v.put("content", content);
        if (image != null) v.put("image", image);
        getWritableDatabase().update("articles", v, "id=?", new String[]{String.valueOf(id)});
    }

    /**
     * v5.5.5: persists the paragraph translations of an article (JSON map index -> text)
     * together with the translation settings signature. Ignored for unsaved articles.
     * v5.6.43: when the stored signature is unchanged, the incoming map is merged into the
     * existing cache so an older snapshot from a background thread can never drop paragraphs
     * that were already persisted (partial cache disappeared after re-entering the article).
     */
    public synchronized void saveTranslations(long id, String sig, String cacheJson) {
        if (id <= 0) return;
        try {
            String merged = cacheJson == null ? "" : cacheJson;
            if (sig != null && sig.length() > 0 && merged.length() > 0) {
                android.database.Cursor c = null;
                try {
                    c = getReadableDatabase().rawQuery(
                            "SELECT tr_sig, tr_cache FROM articles WHERE id=?",
                            new String[]{String.valueOf(id)});
                    if (c != null && c.moveToFirst()) {
                        String oldSig = c.getString(0);
                        String oldCache = c.getString(1);
                        if (sig.equals(oldSig) && oldCache != null && oldCache.trim().length() > 0
                                && !oldCache.equals(merged)) {
                            Map<Integer, String> all = RssTranslate.decodeMap(oldCache);
                            all.putAll(RssTranslate.decodeMap(merged));
                            String enc = RssTranslate.encodeMap(all);
                            if (enc.length() > 0) merged = enc;
                        }
                    }
                } catch (Exception ignored) {
                } finally {
                    if (c != null) {
                        try {
                            c.close();
                        } catch (Exception ignored) {
                        }
                    }
                }
            }
            ContentValues v = new ContentValues();
            v.put("tr_cache", merged);
            v.put("tr_sig", sig == null ? "" : sig);
            getWritableDatabase().update("articles", v, "id=?", new String[]{String.valueOf(id)});
        } catch (Exception ignored) {
        }
    }

    /** v5.5.5: persists the AI summary of an article with the settings signature that produced it. */
    public synchronized void saveAiSummary(long id, String sig, String summary) {
        if (id <= 0) return;
        try {
            ContentValues v = new ContentValues();
            v.put("ai_summary", summary == null ? "" : summary);
            v.put("ai_sig", sig == null ? "" : sig);
            getWritableDatabase().update("articles", v, "id=?", new String[]{String.valueOf(id)});
        } catch (Exception ignored) {
        }
    }

    public synchronized void setAllRead(long feedId) {
        ContentValues v = new ContentValues();
        v.put("read", 1);
        if (feedId > 0) {
            getWritableDatabase().update("articles", v, "feed_id=?", new String[]{String.valueOf(feedId)});
        } else {
            getWritableDatabase().update("articles", v, null, null);
        }
        widgetChanged();
    }

    /** v4.4: marks every article of feeds in the given category as read ("" = default group). */
    public synchronized void setAllReadByCategory(String category) {
        String cat = normalizeCategory(category);
        String sql = "UPDATE articles SET read=1 WHERE feed_id IN (SELECT id FROM feeds WHERE "
                + (cat.length() == 0 ? "IFNULL(category,'')=''" : "category=?") + ")";
        if (cat.length() == 0) {
            getWritableDatabase().execSQL(sql);
        } else {
            getWritableDatabase().execSQL(sql, new Object[]{cat});
        }
        widgetChanged();
    }

    /** v5.6.45: total stored articles of a feed (0 = all feeds), shown on the feed home sheet. */
    public synchronized int countArticles(long feedId) {
        Cursor c = null;
        try {
            String sql = feedId > 0
                    ? "SELECT COUNT(*) FROM articles WHERE feed_id=" + feedId
                    : "SELECT COUNT(*) FROM articles";
            c = getReadableDatabase().rawQuery(sql, null);
            if (c != null && c.moveToFirst()) return c.getInt(0);
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
        return 0;
    }

    public synchronized int unreadCount(long feedId) {
        Cursor c = null;
        try {
            String sql = feedId > 0
                    ? "SELECT COUNT(*) FROM articles WHERE read=0 AND feed_id=" + feedId
                    : "SELECT COUNT(*) FROM articles WHERE read=0";
            c = getReadableDatabase().rawQuery(sql, null);
            if (c != null && c.moveToFirst()) return c.getInt(0);
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
        return 0;
    }

    /** v5.5.8: number of read articles currently stored (storage management card). */
    public synchronized int countReadArticles() {
        Cursor c = null;
        try {
            c = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM articles WHERE IFNULL(read,0)=1", null);
            if (c != null && c.moveToFirst()) return c.getInt(0);
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
        return 0;
    }

    /**
     * v5.5.8: deletes every read article (unread rows are never touched) and compacts the
     * database file afterwards. Returns the number of deleted rows.
     */
    public synchronized int deleteReadArticles() {
        int n = 0;
        try {
            SQLiteDatabase db = getWritableDatabase();
            n = db.delete("articles", "IFNULL(read,0)=1", null);
            if (n > 0) {
                try {
                    db.execSQL("VACUUM");
                } catch (Throwable ignored) {
                }
            }
        } catch (Exception ignored) {
        }
        widgetChanged();
        return n;
    }

    /** v5.5.8: total size in bytes of the SQLite database file (plus journal/WAL companions). */
    public static long databaseBytes(Context ctx) {
        if (ctx == null) return 0L;
        try {
            java.io.File f = ctx.getApplicationContext().getDatabasePath(DB_NAME);
            if (f == null) return 0L;
            long total = f.isFile() ? f.length() : 0L;
            java.io.File journal = new java.io.File(f.getPath() + "-journal");
            if (journal.isFile()) total += journal.length();
            java.io.File wal = new java.io.File(f.getPath() + "-wal");
            if (wal.isFile()) total += wal.length();
            return total;
        } catch (Throwable t) {
            return 0L;
        }
    }
}

package com.smartisan.reader.rss;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * v5.6.27: checks the project's GitHub releases for a newer version and surfaces a small
 * "new version" hint next to the version line in the settings About card.
 *
 * Results are cached in SharedPreferences for a few hours so opening the settings page (or
 * rebuilding it while switching themes) does not hit the GitHub API every time.
 */
public final class RssUpdate {

    /** Version of this build; kept in sync with aboutVersion / apktool.yml / AndroidManifest. */
    public static final String CURRENT_VERSION = "5.6.47";
    public static final String REPO = "BBBBQAQ/smartisan-reader-rss";
    public static final String LATEST_API_URL =
            "https://api.github.com/repos/" + REPO + "/releases/latest";
    public static final String RELEASES_URL =
            "https://github.com/" + REPO + "/releases/latest";
    /** Successful checks are reused for 6 hours. */
    private static final long CACHE_MS = 6L * 60 * 60 * 1000;
    /** Minimum gap between network attempts after a failed / empty check. */
    private static final long RETRY_MS = 60L * 1000;

    public interface Callback {
        /**
         * @param hasUpdate true when the latest release is newer than {@link #CURRENT_VERSION}
         * @param tag       latest release tag (e.g. "v5.6.29") when {@code hasUpdate}
         * @param url       release page to open when {@code hasUpdate}
         */
        void onUpdate(boolean hasUpdate, String tag, String url);
    }

    /**
     * v5.6.45: result of an explicit on-demand check (tapping the version line). Unlike
     * {@link Callback} this distinguishes a successful "already up to date" answer from a
     * failed request.
     */
    public interface CheckCallback {
        /**
         * @param ok        true when the GitHub release endpoint answered successfully
         * @param hasUpdate true when the latest release is newer than {@link #CURRENT_VERSION}
         * @param tag       latest release tag when {@code hasUpdate}
         * @param url       release page to open when {@code hasUpdate}
         */
        void onResult(boolean ok, boolean hasUpdate, String tag, String url);
    }

    private static final List<Callback> sPending = new ArrayList<Callback>();
    private static final List<CheckCallback> sForcePending = new ArrayList<CheckCallback>();
    private static boolean sFetching;
    private static long sLastAttemptAt;

    private RssUpdate() {
    }

    /** True when {@code latestTag} (e.g. "v5.6.29") is strictly newer than the build version. */
    public static boolean isNewer(String latestTag) {
        return compareVersions(latestTag, CURRENT_VERSION) > 0;
    }

    /** Cached newer tag (or null when none / not checked yet). */
    public static String cachedNewerTag(Context ctx) {
        String tag = RssPrefs.updateLatestTag(ctx);
        return isNewer(tag) ? tag : null;
    }

    private static boolean isTrustedReleaseUrl(String url) {
        if (url == null) return false;
        String low = url.trim().toLowerCase(java.util.Locale.US);
        return low.startsWith("https://github.com/");
    }

    /** Cached release page for the newer tag, falling back to the releases page. */
    public static String cachedUrl(Context ctx) {
        String url = RssPrefs.updateLatestUrl(ctx);
        return isTrustedReleaseUrl(url) ? url.trim() : RELEASES_URL;
    }

    /** Release page for a given tag when the API response did not carry an html_url. */
    public static String releaseUrl(String tag) {
        if (tag != null && tag.length() > 0) {
            return "https://github.com/" + REPO + "/releases/tag/" + tag;
        }
        return RELEASES_URL;
    }

    /**
     * Reports the cached state immediately when it is fresh, otherwise fetches the latest
     * release in the background and reports once done. {@code cb} may be null.
     */
    public static void check(final Context ctx, final Callback cb) {
        if (ctx == null) return;
        final Context app = ctx.getApplicationContext();
        final String cachedTag = RssPrefs.updateLatestTag(app);
        final long checkedAt = RssPrefs.updateCheckedAt(app);
        long now = System.currentTimeMillis();
        boolean fresh = cachedTag != null && checkedAt > 0 && now - checkedAt < CACHE_MS;
        if (fresh) {
            deliver(cb, cachedTag, RssPrefs.updateLatestUrl(app));
            return;
        }
        if (cb != null) {
            synchronized (sPending) {
                if (!sPending.contains(cb)) sPending.add(cb);
            }
        }
        if (sFetching) return;
        if (sLastAttemptAt > 0 && now - sLastAttemptAt < RETRY_MS) {
            // recently failed: answer from cache without hammering the API
            if (cb != null) {
                synchronized (sPending) {
                    sPending.remove(cb);
                }
                deliver(cb, cachedTag, RssPrefs.updateLatestUrl(app));
            }
            return;
        }
        startFetch(app);
    }

    /**
     * v5.6.45: explicit check triggered by tapping the version line. Bypasses the cache and
     * the failure throttle, always hits the release endpoint, and tells the caller whether
     * the request succeeded so "已是最新" and "检查失败" can be told apart. If a fetch is
     * already in flight the callback simply joins it.
     */
    public static void checkNow(final Context ctx, final CheckCallback cb) {
        if (ctx == null) return;
        final Context app = ctx.getApplicationContext();
        if (cb != null) {
            synchronized (sForcePending) {
                if (!sForcePending.contains(cb)) sForcePending.add(cb);
            }
        }
        if (sFetching) return;
        startFetch(app);
    }

    private static void startFetch(final Context app) {
        sFetching = true;
        sLastAttemptAt = System.currentTimeMillis();
        new Thread(new Runnable() {
            @Override
            public void run() {
                String tag = null;
                String url = null;
                boolean ok = false;
                try {
                    RssFetcher.Response r = RssFetcher.fetchJson(LATEST_API_URL);
                    String body = RssFetcher.decode(r.data, r.contentType);
                    JSONObject o = new JSONObject(body);
                    tag = o.optString("tag_name", "");
                    url = o.optString("html_url", "");
                    ok = tag != null && tag.length() > 0;
                } catch (Throwable ignored) {
                }
                final boolean fOk = ok;
                final String fTag = fOk ? tag : null;
                final String fUrl = fOk ? url : null;
                if (fOk) {
                    RssPrefs.setUpdateInfo(app, fTag, fUrl, System.currentTimeMillis());
                } else {
                    sLastAttemptAt = System.currentTimeMillis();
                }
                List<Callback> cbs;
                synchronized (sPending) {
                    cbs = new ArrayList<Callback>(sPending);
                    sPending.clear();
                }
                List<CheckCallback> forceCbs;
                synchronized (sForcePending) {
                    forceCbs = new ArrayList<CheckCallback>(sForcePending);
                    sForcePending.clear();
                }
                sFetching = false;
                if (cbs.isEmpty() && forceCbs.isEmpty()) return;
                new Handler(Looper.getMainLooper()).post(new Runnable() {
                    @Override
                    public void run() {
                        for (Callback c : cbs) {
                            if (fOk) {
                                deliver(c, fTag, fUrl);
                            } else {
                                // keep showing the last known cached state, if any
                                deliver(c, RssPrefs.updateLatestTag(app),
                                        RssPrefs.updateLatestUrl(app));
                            }
                        }
                        for (CheckCallback c : forceCbs) {
                            deliverForce(c, fOk, fTag, fUrl);
                        }
                    }
                });
            }
        }).start();
    }

    private static void deliverForce(CheckCallback cb, boolean ok, String tag, String url) {
        if (cb == null) return;
        try {
            boolean has = ok && isNewer(tag);
            cb.onResult(ok, has,
                    has ? tag : null,
                    has ? (isTrustedReleaseUrl(url) ? url.trim() : releaseUrl(tag)) : null);
        } catch (Throwable ignored) {
        }
    }

    private static void deliver(Callback cb, String tag, String url) {
        if (cb == null) return;
        try {
            boolean has = isNewer(tag);
            cb.onUpdate(has,
                    has ? tag : null,
                    has ? (isTrustedReleaseUrl(url) ? url.trim() : releaseUrl(tag)) : null);
        } catch (Throwable ignored) {
        }
    }

    public static int compareVersions(String a, String b) {
        int[] va = parse(a);
        int[] vb = parse(b);
        int n = Math.max(va.length, vb.length);
        for (int i = 0; i < n; i++) {
            int x = i < va.length ? va[i] : 0;
            int y = i < vb.length ? vb[i] : 0;
            if (x != y) return x < y ? -1 : 1;
        }
        return 0;
    }

    /** Parses leading dotted numeric components ("v5.6.29", "5.6.28-beta" → [5,6,28]). */
    static int[] parse(String v) {
        if (v == null) return new int[0];
        String s = v.trim();
        int i = 0;
        while (i < s.length() && !Character.isDigit(s.charAt(i))) i++;
        List<Integer> out = new ArrayList<Integer>();
        while (i < s.length()) {
            int start = i;
            while (i < s.length() && Character.isDigit(s.charAt(i))) i++;
            if (i == start) break;
            try {
                out.add(Integer.valueOf(Integer.parseInt(s.substring(start, i))));
            } catch (Throwable t) {
                break;
            }
            if (i < s.length() && s.charAt(i) == '.') {
                i++;
                continue;
            }
            break;
        }
        int[] r = new int[out.size()];
        for (int k = 0; k < r.length; k++) r[k] = out.get(k).intValue();
        return r;
    }
}

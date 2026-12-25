package com.smartisan.reader.rss;

import android.app.Activity;
import android.os.Build;

/**
 * v7.2r: system back (including the side-swipe back gesture) bridge for fullscreen landscape
 * reading. On Android 13+ the target-35 app uses the predictive-back dispatcher, so a plain
 * KEYCODE_BACK listener never fires; the fullscreen state registers its own callback that
 * leaves fullscreen instead of finishing the host activity. On older releases the fragment
 * falls back to a key listener on the landscape root.
 */
final class RssBackCompat {

    private RssBackCompat() {
    }

    /** Registers a back callback while the article is fullscreen; returns a token or null. */
    static Object register(Activity act, final Runnable onBack) {
        return register(act, onBack, null);
    }

    /** Gesture progress callbacks for a smooth, finger-following back swipe (v7.2t). */
    interface SwipePreviewListener {
        void onBackSwipeStart();

        void onBackSwipeProgress(float progress, boolean fromRightEdge);

        void onBackSwipeCancel();
    }

    /**
     * v7.2t: registers with predictive-back gesture progress when supported (Android 14+,
     * {@code OnBackAnimationCallback}); older versions fall back to plain back invocation.
     */
    static Object register(Activity act, final Runnable onBack, final SwipePreviewListener preview) {
        if (act == null || onBack == null || Build.VERSION.SDK_INT < 33) return null;
        if (preview != null && Build.VERSION.SDK_INT >= 34) {
            try {
                android.window.OnBackAnimationCallback cb =
                        new android.window.OnBackAnimationCallback() {
                            @Override
                            public void onBackInvoked() {
                                onBack.run();
                            }

                            @Override
                            public void onBackStarted(android.window.BackEvent event) {
                                preview.onBackSwipeStart();
                            }

                            @Override
                            public void onBackProgressed(android.window.BackEvent event) {
                                if (event == null) return;
                                preview.onBackSwipeProgress(event.getProgress(),
                                        event.getSwipeEdge() == android.window.BackEvent.EDGE_RIGHT);
                            }

                            @Override
                            public void onBackCancelled() {
                                preview.onBackSwipeCancel();
                            }
                        };
                act.getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                        android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, cb);
                return cb;
            } catch (Throwable ignored) {
            }
        }
        try {
            final android.window.OnBackInvokedCallback cb =
                    new android.window.OnBackInvokedCallback() {
                        @Override
                        public void onBackInvoked() {
                            onBack.run();
                        }
                    };
            act.getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, cb);
            return cb;
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** Removes a previously registered callback (no-op when the token is null / too old). */
    static void unregister(Activity act, Object token) {
        if (act == null || token == null || Build.VERSION.SDK_INT < 33) return;
        try {
            if (token instanceof android.window.OnBackInvokedCallback) {
                act.getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(
                        (android.window.OnBackInvokedCallback) token);
            }
        } catch (Throwable ignored) {
        }
    }
}

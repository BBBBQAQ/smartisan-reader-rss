package com.smartisan.reader.rss;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.SurfaceTexture;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * v7.2aw: in-app video player opened from an article's video card.
 *
 * <p>Two modes share one full-screen immersive window:</p>
 * <ul>
 *   <li><b>direct</b> — a direct media file ({@code <video>}, {@code <enclosure type="video/mp4">}).
 *       Played by {@link MediaPlayer} on a {@link TextureView} (a regular view, so rotating the
 *       device keeps the stream alive instead of tearing the surface down) with custom
 *       play/pause, seek, buffering and error UI.</li>
 *   <li><b>embed / page</b> — a known third-party player iframe (腾讯视频 / YouTube / 哔哩哔哩 ...)
 *       or a video page (机核视频 ...). Loaded in a video-capable WebView; full-screen requests
 *       from the page are handled through {@link WebChromeClient#onShowCustomView}.</li>
 * </ul>
 */
public class RssVideoActivity extends Activity {

    private static final String EXTRA_URL = "rss_video_url";
    private static final String EXTRA_POSTER = "rss_video_poster";
    private static final String EXTRA_LABEL = "rss_video_label";
    private static final String EXTRA_KIND = "rss_video_kind";
    private static final String EXTRA_TITLE = "rss_video_title";

    private static final int MODE_DIRECT = 0;
    private static final int MODE_EMBED = 1;
    private static final int MODE_PAGE = 2;

    private String url = "";
    private String poster = "";
    private String label = "视频";
    private String title = "";
    private int mode = MODE_DIRECT;
    /** Resolved app palette (light / dark) for the player chrome. */
    private boolean night;

    private FrameLayout root;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private ProgressBar loading;
    private FrameLayout errorBox;
    private TextView errorMsg;

    // ---- direct playback ----
    private TextureView texture;
    private ImageView posterView;
    private Surface surface;
    private MediaPlayer player;
    private boolean prepared, playing, completed, seeking, controlsVisible;
    private int durationMs, videoW, videoH;
    private Bitmap posterBitmap;
    private FrameLayout controls;
    private IconView centerBtn;
    private IconView smallBtn;
    private TextView curTime;
    private TextView totalTime;
    private TextView titleView;
    private SeekBar seekBar;
    private AudioManager audioManager;
    private AudioFocusRequest focusRequest;
    private boolean hasAudioFocus;

    // ---- web playback ----
    private WebView webView;
    private boolean directWebFallback;
    private View webTopBar;
    private View customView;
    private WebChromeClient.CustomViewCallback customCallback;
    private FrameLayout customContainer;

    private final Runnable hideControlsRun = new Runnable() {
        @Override
        public void run() {
            hideControls();
        }
    };

    private final Runnable tickRun = new Runnable() {
        @Override
        public void run() {
            tick();
            handler.postDelayed(this, 500L);
        }
    };

    private final AudioManager.OnAudioFocusChangeListener focusListener =
            new AudioManager.OnAudioFocusChangeListener() {
                @Override
                public void onAudioFocusChange(int change) {
                    if (change == AudioManager.AUDIOFOCUS_LOSS
                            || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                        handler.post(new Runnable() {
                            @Override
                            public void run() {
                                if (playing) pausePlayback(true);
                            }
                        });
                    }
                }
            };

    /** Opens the player for a video card. Non-http(s) URLs are rejected. */
    static void open(Activity act, String url, String poster, String label, String kind, String title) {
        if (act == null) return;
        if (!RssVideo.isHttp(url)) {
            Toast.makeText(act, "无法播放该视频", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            Intent i = new Intent(act, RssVideoActivity.class);
            i.putExtra(EXTRA_URL, url.trim());
            i.putExtra(EXTRA_POSTER, RssVideo.isHttp(poster) ? poster.trim() : "");
            i.putExtra(EXTRA_LABEL, label == null || label.trim().length() == 0 ? "视频" : label.trim());
            i.putExtra(EXTRA_KIND, kind == null ? "direct" : kind);
            i.putExtra(EXTRA_TITLE, title == null ? "" : title);
            act.startActivity(i);
            act.overridePendingTransition(0, 0);
        } catch (Throwable t) {
            Toast.makeText(act, "无法打开播放器", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        night = RssColors.isNight(this);
        Intent in = getIntent();
        if (in != null) {
            url = in.getStringExtra(EXTRA_URL);
            poster = in.getStringExtra(EXTRA_POSTER);
            label = in.getStringExtra(EXTRA_LABEL);
            title = in.getStringExtra(EXTRA_TITLE);
            String k = in.getStringExtra(EXTRA_KIND);
            if (url == null) url = "";
            if (poster == null) poster = "";
            if (label == null || label.length() == 0) label = "视频";
            if (title == null) title = "";
            if ("embed".equals(k)) mode = MODE_EMBED;
            else if ("page".equals(k)) mode = MODE_PAGE;
            else mode = MODE_DIRECT;
        }
        if (!RssVideo.isHttp(url)) {
            finish();
            return;
        }
        try {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            getWindow().setBackgroundDrawableResource(android.R.color.black);
        } catch (Throwable ignored) {
        }
        root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        root.setClickable(true);
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                int l = 0, t = 0, r = 0, b = 0;
                try {
                    if (Build.VERSION.SDK_INT >= 28) {
                        android.view.DisplayCutout dc = insets.getDisplayCutout();
                        if (dc != null) {
                            l = dc.getSafeInsetLeft();
                            t = dc.getSafeInsetTop();
                            r = dc.getSafeInsetRight();
                            b = dc.getSafeInsetBottom();
                        }
                    }
                } catch (Throwable ignored) {
                }
                v.setPadding(l, t, r, b);
                return insets;
            }
        });
        setContentView(root);
        applyImmersive();
        if (mode == MODE_DIRECT) buildDirectUi();
        else buildWebUi();
    }

    private void applyImmersive() {
        try {
            Window w = getWindow();
            if (Build.VERSION.SDK_INT >= 30) {
                w.setDecorFitsSystemWindows(false);
                WindowInsetsController c = w.getInsetsController();
                if (c != null) {
                    c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                    c.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                }
            } else {
                w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
            }
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) applyImmersive();
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        applyImmersive();
        if (mode == MODE_DIRECT) {
            root.post(new Runnable() {
                @Override
                public void run() {
                    fitVideo();
                }
            });
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (mode == MODE_DIRECT) {
            if (playing) pausePlayback(true);
        } else if (webView != null) {
            try {
                webView.onPause();
            } catch (Throwable ignored) {
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (mode != MODE_DIRECT && webView != null) {
            try {
                webView.onResume();
            } catch (Throwable ignored) {
            }
        }
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (mode == MODE_DIRECT) {
            releasePlayer();
            releaseSurface();
            if (posterView != null) posterView.setImageDrawable(null);
            if (posterBitmap != null) {
                try {
                    posterBitmap.recycle();
                } catch (Throwable ignored) {
                }
                posterBitmap = null;
            }
        } else {
            if (customView != null) {
                try {
                    hideCustomView();
                } catch (Throwable ignored) {
                }
            }
            if (webView != null) {
                try {
                    webView.stopLoading();
                    webView.loadUrl("about:blank");
                    webView.destroy();
                } catch (Throwable ignored) {
                }
                webView = null;
            }
        }
        abandonAudioFocus();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (customView != null) {
            hideCustomView();
            return;
        }
        super.onBackPressed();
    }

    @Override
    public void finish() {
        super.finish();
        try {
            overridePendingTransition(0, 0);
        } catch (Throwable ignored) {
        }
    }

    // ====================================================================== shared error / loading

    private void buildSharedOverlays() {
        loading = new ProgressBar(this, null, android.R.attr.progressBarStyleLarge);
        try {
            // night accent text (#7FA3F0) reads on the black video surface in both themes
            loading.getIndeterminateDrawable().setColorFilter(RssColors.DARK_ACCENT_TEXT,
                    android.graphics.PorterDuff.Mode.SRC_IN);
        } catch (Throwable ignored) {
        }
        root.addView(loading, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        loading.setVisibility(View.GONE);

        // Error state: dim backdrop + dialog-style card (14dp radius, hairline border, accent pill)
        // so it matches the app's dialogs instead of a raw black overlay.
        errorBox = new FrameLayout(this);
        errorBox.setBackgroundColor(0xB3000000);
        errorBox.setClickable(true);
        errorBox.setVisibility(View.GONE);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setShape(GradientDrawable.RECTANGLE);
        cardBg.setCornerRadius(dp(14));
        cardBg.setColor(RssColors.dialogBg(this));
        cardBg.setStroke(Math.max(1, Math.round(dp(0.5f))), RssColors.divider(this));
        card.setBackgroundDrawable(cardBg);
        card.setPadding(dp(20), dp(18), dp(20), dp(16));
        card.setClickable(true);

        errorMsg = new TextView(this);
        errorMsg.setTextColor(RssColors.dialogTitle(this));
        errorMsg.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        errorMsg.setGravity(Gravity.CENTER);
        errorMsg.setLineSpacing(dp(3), 1f);
        card.addView(errorMsg, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowLp.topMargin = dp(18);
        card.addView(btnRow, rowLp);

        // neutral action first, accent primary last (same order as RssDialog action rows)
        TextView browser = makeActionButton("用浏览器打开", false);
        browser.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    RssDialogs.openBrowser(RssVideoActivity.this, url);
                } catch (Throwable ignored) {
                }
            }
        });
        btnRow.addView(browser);

        TextView retry = makeActionButton("重试", true);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.leftMargin = dp(10);
        retry.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hideError();
                if (mode == MODE_DIRECT) prepare();
                else if (webView != null) {
                    showLoading();
                    webView.loadUrl(url);
                }
            }
        });
        btnRow.addView(retry, blp);

        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        clp.leftMargin = dp(24);
        clp.rightMargin = dp(24);
        errorBox.addView(card, clp);

        root.addView(errorBox, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    /**
     * Dialog-style action button: 8dp radius, accent fill for the primary action (white label),
     * inset input surface for the neutral one — mirrors {@link RssDialog}'s button tokens.
     */
    private TextView makeActionButton(String text, boolean primary) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(primary ? RssColors.onAccent(this) : RssColors.dialogTitle(this));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(16), dp(10), dp(16), dp(10));
        tv.setMinHeight(dp(40));
        tv.setClickable(true);
        GradientDrawable normal = new GradientDrawable();
        normal.setCornerRadius(dp(8));
        normal.setColor(primary ? RssColors.accent(this) : RssColors.dialogInputBg(this));
        GradientDrawable pressed = new GradientDrawable();
        pressed.setCornerRadius(dp(8));
        pressed.setColor(primary ? RssColors.accentPressed(this) : RssColors.dialogItemPressed(this));
        StateListDrawable sd = new StateListDrawable();
        sd.addState(new int[]{android.R.attr.state_pressed}, pressed);
        sd.addState(new int[]{}, normal);
        tv.setBackgroundDrawable(sd);
        return tv;
    }

    /**
     * Floating disc over media: translucent ink fill + hairline light ring, pressed state deepens
     * the fill and brightens the ring — the same recipe as the cover close disc
     * ({@code RssFeedDialog.closeDisc}) so overlay controls share the app's look.
     */
    private StateListDrawable discBg() {
        float d = getResources().getDisplayMetrics().density;
        int ring = Math.max(1, Math.round(0.75f * d));
        GradientDrawable normal = new GradientDrawable();
        normal.setShape(GradientDrawable.OVAL);
        normal.setColor(RssColors.sheetCloseFill(this));
        normal.setStroke(ring, RssColors.sheetCloseRing(this));
        GradientDrawable pressed = new GradientDrawable();
        pressed.setShape(GradientDrawable.OVAL);
        pressed.setColor(RssColors.sheetCloseFillPressed(this));
        pressed.setStroke(ring, RssColors.sheetCloseRingPressed(this));
        StateListDrawable sd = new StateListDrawable();
        sd.addState(new int[]{android.R.attr.state_pressed}, pressed);
        sd.addState(new int[]{}, normal);
        return sd;
    }

    /** Text-action press background for the web top bar (8dp radius, dialog item pressed token). */
    private StateListDrawable textActionBg() {
        GradientDrawable normal = new GradientDrawable();
        normal.setColor(0x00000000);
        normal.setCornerRadius(dp(8));
        GradientDrawable pressed = new GradientDrawable();
        pressed.setColor(RssColors.dialogItemPressed(this));
        pressed.setCornerRadius(dp(8));
        StateListDrawable sd = new StateListDrawable();
        sd.addState(new int[]{android.R.attr.state_pressed}, pressed);
        sd.addState(new int[]{}, normal);
        return sd;
    }

    private void showLoading() {
        if (loading != null) {
            try {
                loading.bringToFront();
            } catch (Throwable ignored) {
            }
            loading.setVisibility(View.VISIBLE);
        }
    }

    private void hideLoading() {
        if (loading != null) loading.setVisibility(View.GONE);
    }

    private void showError(String msg) {
        hideLoading();
        if (mode == MODE_DIRECT && controls != null) {
            handler.removeCallbacks(hideControlsRun);
            controls.setVisibility(View.GONE);
            controlsVisible = false;
        }
        if (errorMsg != null) errorMsg.setText(msg == null ? "视频加载失败" : msg);
        if (errorBox != null) {
            try {
                errorBox.bringToFront();
            } catch (Throwable ignored) {
            }
            errorBox.setVisibility(View.VISIBLE);
        }
    }

    private void hideError() {
        if (errorBox != null) errorBox.setVisibility(View.GONE);
    }

    // ====================================================================== direct playback (TextureView + MediaPlayer)

    private void buildDirectUi() {
        texture = new TextureView(this);
        texture.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
            @Override
            public void onSurfaceTextureAvailable(SurfaceTexture st, int width, int height) {
                releaseSurface();
                try {
                    surface = new Surface(st);
                } catch (Throwable ignored) {
                    surface = null;
                }
                if (player != null && surface != null) {
                    try {
                        player.setSurface(surface);
                    } catch (Throwable ignored) {
                    }
                }
            }

            @Override
            public void onSurfaceTextureSizeChanged(SurfaceTexture st, int width, int height) {
                fitVideo();
            }

            @Override
            public boolean onSurfaceTextureDestroyed(SurfaceTexture st) {
                if (player != null) {
                    try {
                        player.setSurface(null);
                    } catch (Throwable ignored) {
                    }
                }
                releaseSurface();
                return true;
            }

            @Override
            public void onSurfaceTextureUpdated(SurfaceTexture st) {
            }
        });
        root.addView(texture, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER));
        texture.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleControls();
            }
        });

        root.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleControls();
            }
        });

        posterView = new ImageView(this);
        posterView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        posterView.setBackgroundColor(Color.BLACK);
        posterView.setClickable(true);
        posterView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleControls();
            }
        });
        root.addView(posterView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER));
        loadPoster();

        buildSharedOverlays();

        // ---- controls overlay ----
        controls = new FrameLayout(this);
        controls.setVisibility(View.GONE);
        root.addView(controls, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // top scrim + row
        View topScrim = new View(this);
        GradientDrawable tg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xB0000000, 0x00000000});
        topScrim.setBackground(tg);
        FrameLayout.LayoutParams tslp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(92));
        tslp.gravity = Gravity.TOP;
        controls.addView(topScrim, tslp);

        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);
        topRow.setPadding(dp(4), dp(4), dp(16), 0);
        FrameLayout.LayoutParams trlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(52));
        trlp.gravity = Gravity.TOP;
        controls.addView(topRow, trlp);

        IconView back = new IconView(this, IconView.BACK, true);
        back.setContentDescription("返回");
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        topRow.addView(back, new LinearLayout.LayoutParams(dp(40), dp(40)));

        titleView = new TextView(this);
        titleView.setText(title.length() > 0 ? title : label);
        titleView.setTextColor(0xF2FFFFFF);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        titleView.setSingleLine(true);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        titleView.setShadowLayer(2f, 0f, 1f, 0x99000000);
        LinearLayout.LayoutParams ttlp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        ttlp.leftMargin = dp(8);
        topRow.addView(titleView, ttlp);

        // center play button
        centerBtn = new IconView(this, IconView.PLAY, true);
        centerBtn.setContentDescription("播放");
        centerBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                togglePlayPause();
            }
        });
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(dp(64), dp(64), Gravity.CENTER);
        controls.addView(centerBtn, clp);

        // bottom scrim + row
        View bottomScrim = new View(this);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,
                new int[]{0xB0000000, 0x00000000});
        bottomScrim.setBackground(bg);
        FrameLayout.LayoutParams bslp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(104));
        bslp.gravity = Gravity.BOTTOM;
        controls.addView(bottomScrim, bslp);

        LinearLayout bottomRow = new LinearLayout(this);
        bottomRow.setOrientation(LinearLayout.HORIZONTAL);
        bottomRow.setGravity(Gravity.CENTER_VERTICAL);
        bottomRow.setPadding(dp(10), 0, dp(14), dp(6));
        FrameLayout.LayoutParams brlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(52));
        brlp.gravity = Gravity.BOTTOM;
        controls.addView(bottomRow, brlp);

        smallBtn = new IconView(this, IconView.PLAY, true);
        smallBtn.setContentDescription("播放/暂停");
        smallBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                togglePlayPause();
            }
        });
        bottomRow.addView(smallBtn, new LinearLayout.LayoutParams(dp(40), dp(40)));

        curTime = new TextView(this);
        curTime.setTextColor(0xE6FFFFFF);
        curTime.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        curTime.setGravity(Gravity.CENTER);
        curTime.setText("00:00");
        bottomRow.addView(curTime, new LinearLayout.LayoutParams(dp(48), ViewGroup.LayoutParams.WRAP_CONTENT));

        seekBar = new SeekBar(this);
        seekBar.setMax(1000);
        seekBar.setPadding(dp(8), 0, dp(8), 0);
        try {
            // night accent text reads on the dark scrim in both themes (app accent family)
            seekBar.getProgressDrawable().setColorFilter(RssColors.DARK_ACCENT_TEXT, android.graphics.PorterDuff.Mode.SRC_IN);
            if (Build.VERSION.SDK_INT >= 16) seekBar.getThumb().setColorFilter(RssColors.DARK_ACCENT_TEXT, android.graphics.PorterDuff.Mode.SRC_IN);
        } catch (Throwable ignored) {
        }
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (fromUser && durationMs > 0) {
                    curTime.setText(fmt((long) progress * durationMs / 1000L));
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar sb) {
                seeking = true;
                handler.removeCallbacks(hideControlsRun);
            }

            @Override
            public void onStopTrackingTouch(SeekBar sb) {
                seeking = false;
                if (prepared && player != null && durationMs > 0) {
                    try {
                        player.seekTo((int) ((long) sb.getProgress() * durationMs / 1000L));
                        if (!playing) startPlayback();
                    } catch (Throwable ignored) {
                    }
                }
                scheduleHide();
            }
        });
        LinearLayout.LayoutParams sblp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        sblp.leftMargin = dp(2);
        sblp.rightMargin = dp(2);
        bottomRow.addView(seekBar, sblp);

        totalTime = new TextView(this);
        totalTime.setTextColor(0xE6FFFFFF);
        totalTime.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        totalTime.setGravity(Gravity.CENTER);
        totalTime.setText("00:00");
        bottomRow.addView(totalTime, new LinearLayout.LayoutParams(dp(48), ViewGroup.LayoutParams.WRAP_CONTENT));

        root.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int left, int top, int right, int bottom,
                                       int oldLeft, int oldTop, int oldRight, int oldBottom) {
                fitVideo();
            }
        });

        updatePlayUi();
        showControls();
        prepare();
        handler.postDelayed(tickRun, 500L);
    }

    private void loadPoster() {
        if (!RssVideo.isHttp(poster)) return;
        final String p = poster;
        new Thread(new Runnable() {
            @Override
            public void run() {
                HttpURLConnection conn = null;
                InputStream in = null;
                try {
                    conn = (HttpURLConnection) new URL(p).openConnection();
                    conn.setConnectTimeout(8000);
                    conn.setReadTimeout(12000);
                    conn.setInstanceFollowRedirects(true);
                    conn.setRequestProperty("User-Agent", RssFetcher.UA);
                    conn.setRequestProperty("Accept", "image/*,*/*;q=0.8");
                    if (conn.getResponseCode() < 200 || conn.getResponseCode() >= 300) return;
                    in = conn.getInputStream();
                    final Bitmap bmp = BitmapFactory.decodeStream(in);
                    if (bmp == null) return;
                    handler.post(new Runnable() {
                        @Override
                        public void run() {
                            if (isFinishing() || isDestroyed() || posterView == null) {
                                try {
                                    bmp.recycle();
                                } catch (Throwable ignored) {
                                }
                                return;
                            }
                            if (posterBitmap != null) {
                                try {
                                    posterBitmap.recycle();
                                } catch (Throwable ignored) {
                                }
                            }
                            posterBitmap = bmp;
                            posterView.setImageBitmap(bmp);
                        }
                    });
                } catch (Throwable ignored) {
                } finally {
                    try {
                        if (in != null) in.close();
                    } catch (Throwable ignored) {
                    }
                    if (conn != null) conn.disconnect();
                }
            }
        }, "rss-video-poster").start();
    }

    private void releaseSurface() {
        if (surface != null) {
            try {
                surface.release();
            } catch (Throwable ignored) {
            }
            surface = null;
        }
    }

    private void releasePlayer() {
        if (player != null) {
            try {
                player.setOnPreparedListener(null);
                player.setOnCompletionListener(null);
                player.setOnErrorListener(null);
                player.setOnInfoListener(null);
                player.setOnVideoSizeChangedListener(null);
                if (player.isPlaying()) player.stop();
            } catch (Throwable ignored) {
            }
            try {
                player.reset();
            } catch (Throwable ignored) {
            }
            try {
                player.release();
            } catch (Throwable ignored) {
            }
            player = null;
        }
        prepared = false;
        playing = false;
    }

    private void prepare() {
        releasePlayer();
        completed = false;
        durationMs = 0;
        videoW = 0;
        videoH = 0;
        hideError();
        showLoading();
        if (posterView != null) {
            posterView.setVisibility(RssVideo.isHttp(poster) ? View.VISIBLE : View.GONE);
        }
        updatePlayUi();
        // while preparing only the poster + spinner show; controls appear once playback starts
        // (otherwise the centre play button sits on top of the spinner)
        if (controls != null) {
            handler.removeCallbacks(hideControlsRun);
            controls.setVisibility(View.GONE);
            controlsVisible = false;
        }
        try {
            player = new MediaPlayer();
            if (Build.VERSION.SDK_INT >= 21) {
                player.setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                        .build());
            } else {
                player.setAudioStreamType(AudioManager.STREAM_MUSIC);
            }
            player.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override
                public void onPrepared(MediaPlayer mp) {
                    if (isFinishing() || isDestroyed() || mp != player) return;
                    prepared = true;
                    // setVideoScalingMode is only valid once the player is Initialized/Prepared;
                    // calling it in Idle throws IllegalStateException (native "wrong state 1").
                    try {
                        mp.setVideoScalingMode(MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT);
                    } catch (Throwable ignored) {
                    }
                    durationMs = Math.max(0, mp.getDuration());
                    if (seekBar != null) {
                        seekBar.setMax(1000);
                        seekBar.setProgress(0);
                    }
                    if (totalTime != null) totalTime.setText(fmt(durationMs));
                    hideLoading();
                    startPlayback();
                    showControls();
                    // some devices never send MEDIA_INFO_VIDEO_RENDERING_START; make sure the
                    // poster never sits on top of the playing video
                    handler.postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            if (playing && posterView != null) posterView.setVisibility(View.GONE);
                        }
                    }, 700L);
                }
            });
            player.setOnVideoSizeChangedListener(new MediaPlayer.OnVideoSizeChangedListener() {
                @Override
                public void onVideoSizeChanged(MediaPlayer mp, int width, int height) {
                    videoW = width;
                    videoH = height;
                    fitVideo();
                }
            });
            player.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override
                public void onCompletion(MediaPlayer mp) {
                    if (mp != player) return;
                    playing = false;
                    completed = true;
                    hideLoading();
                    abandonAudioFocus();
                    // hold the bar at the end instead of letting tick() read a reset position
                    if (seekBar != null) seekBar.setProgress(1000);
                    if (curTime != null) curTime.setText(fmt(durationMs));
                    updatePlayUi();
                    showControls();
                }
            });
            player.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override
                public boolean onError(MediaPlayer mp, int what, int extra) {
                    if (mp != player) return true;
                    prepared = false;
                    playing = false;
                    hideLoading();
                    updatePlayUi();
                    if (fallbackToWebPlayer()) return true;
                    showError("视频加载失败，链接可能已失效或格式不受支持");
                    return true;
                }
            });
            player.setOnInfoListener(new MediaPlayer.OnInfoListener() {
                @Override
                public boolean onInfo(MediaPlayer mp, int what, int extra) {
                    if (what == MediaPlayer.MEDIA_INFO_BUFFERING_START) {
                        showLoading();
                    } else if (what == MediaPlayer.MEDIA_INFO_BUFFERING_END
                            || what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) {
                        hideLoading();
                        if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START && posterView != null) {
                            posterView.setVisibility(View.GONE);
                        }
                    }
                    return false;
                }
            });
            Map<String, String> headers = new HashMap<String, String>();
            headers.put("User-Agent", RssFetcher.UA);
            player.setDataSource(this, Uri.parse(url), headers);
            if (surface != null) {
                try {
                    player.setSurface(surface);
                } catch (Throwable ignored) {
                }
            }
            player.prepareAsync();
        } catch (Throwable t) {
            prepared = false;
            playing = false;
            hideLoading();
            if (fallbackToWebPlayer()) return;
            showError("视频加载失败，链接可能已失效或格式不受支持");
        }
    }

    private void startPlayback() {
        if (player == null) return;
        try {
            player.start();
            playing = true;
            completed = false;
            requestAudioFocus();
            updatePlayUi();
            scheduleHide();
        } catch (Throwable t) {
            playing = false;
            showError("视频播放失败");
        }
    }

    private void pausePlayback(boolean showUi) {
        try {
            if (player != null && player.isPlaying()) player.pause();
        } catch (Throwable ignored) {
        }
        playing = false;
        abandonAudioFocus();
        if (showUi) {
            updatePlayUi();
            showControls();
        }
    }

    private void togglePlayPause() {
        if (errorBox != null && errorBox.getVisibility() == View.VISIBLE) {
            hideError();
            prepare();
            return;
        }
        if (!prepared || player == null) {
            if (!playing && errorBox != null && errorBox.getVisibility() != View.VISIBLE) {
                // still preparing: just keep the spinner visible
            }
            return;
        }
        if (playing) {
            pausePlayback(true);
            return;
        }
        if (completed && durationMs > 0) {
            try {
                player.seekTo(0);
                seekBar.setProgress(0);
                curTime.setText("00:00");
            } catch (Throwable ignored) {
            }
            completed = false;
        }
        startPlayback();
    }

    private void updatePlayUi() {
        boolean showPlay = !playing;
        if (centerBtn != null) {
            centerBtn.setMode(playing ? IconView.PAUSE : IconView.PLAY);
            centerBtn.setVisibility(showPlay ? View.VISIBLE : View.GONE);
            centerBtn.setContentDescription(playing ? "暂停" : "播放");
        }
        if (smallBtn != null) {
            smallBtn.setMode(playing ? IconView.PAUSE : IconView.PLAY);
            smallBtn.setContentDescription(playing ? "暂停" : "播放");
        }
    }

    private void showControls() {
        if (controls == null) return;
        controls.setVisibility(View.VISIBLE);
        controlsVisible = true;
        updatePlayUi();
        handler.removeCallbacks(hideControlsRun);
        if (playing && !seeking) handler.postDelayed(hideControlsRun, 3200L);
    }

    private void hideControls() {
        if (controls == null || !playing || seeking) return;
        controls.setVisibility(View.GONE);
        controlsVisible = false;
    }

    private void toggleControls() {
        if (controls == null) return;
        if (controlsVisible) {
            handler.removeCallbacks(hideControlsRun);
            controls.setVisibility(View.GONE);
            controlsVisible = false;
        } else {
            showControls();
        }
    }

    private void scheduleHide() {
        handler.removeCallbacks(hideControlsRun);
        if (playing && controlsVisible) handler.postDelayed(hideControlsRun, 3200L);
    }

    private void tick() {
        if (!prepared || player == null || seeking || completed) return;
        try {
            int pos = player.getCurrentPosition();
            int dur = durationMs > 0 ? durationMs : player.getDuration();
            if (dur > 0) {
                if (seekBar != null) {
                    seekBar.setProgress((int) Math.max(0, Math.min(1000, (long) pos * 1000L / dur)));
                }
                if (curTime != null) curTime.setText(fmt(pos));
                if (totalTime != null && durationMs <= 0) totalTime.setText(fmt(dur));
            }
        } catch (Throwable ignored) {
        }
    }

    private void fitVideo() {
        if (texture == null || root == null) return;
        int aw = root.getWidth() - root.getPaddingLeft() - root.getPaddingRight();
        int ah = root.getHeight() - root.getPaddingTop() - root.getPaddingBottom();
        if (aw <= 0 || ah <= 0) return;
        int vw = videoW > 0 ? videoW : 16;
        int vh = videoH > 0 ? videoH : 9;
        float vr = vw / (float) vh;
        float ar = aw / (float) ah;
        int w, h;
        if (vr > ar) {
            w = aw;
            h = Math.round(aw / vr);
        } else {
            h = ah;
            w = Math.round(ah * vr);
        }
        ViewGroup.LayoutParams lp = texture.getLayoutParams();
        if (lp instanceof FrameLayout.LayoutParams) {
            FrameLayout.LayoutParams flp = (FrameLayout.LayoutParams) lp;
            if (flp.width != w || flp.height != h) {
                flp.width = w;
                flp.height = h;
                flp.gravity = Gravity.CENTER;
                texture.setLayoutParams(flp);
            }
        }
    }

    private static String fmt(long ms) {
        if (ms < 0) ms = 0;
        long total = ms / 1000L;
        long h = total / 3600L;
        long m = (total % 3600L) / 60L;
        long s = total % 60L;
        if (h > 0) return String.format(Locale.US, "%d:%02d:%02d", h, m, s);
        return String.format(Locale.US, "%02d:%02d", m, s);
    }

    private void requestAudioFocus() {
        try {
            if (audioManager == null) {
                audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            }
            if (audioManager == null) return;
            if (Build.VERSION.SDK_INT >= 26) {
                if (focusRequest == null) {
                    focusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                            .setAudioAttributes(new AudioAttributes.Builder()
                                    .setUsage(AudioAttributes.USAGE_MEDIA)
                                    .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                                    .build())
                            .setOnAudioFocusChangeListener(focusListener)
                            .build();
                }
                hasAudioFocus = audioManager.requestAudioFocus(focusRequest)
                        == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
            } else {
                hasAudioFocus = audioManager.requestAudioFocus(focusListener,
                        AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
                        == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
            }
        } catch (Throwable ignored) {
        }
    }

    private void abandonAudioFocus() {
        try {
            if (audioManager == null || !hasAudioFocus) return;
            if (Build.VERSION.SDK_INT >= 26) {
                if (focusRequest != null) audioManager.abandonAudioFocusRequest(focusRequest);
            } else {
                audioManager.abandonAudioFocus(focusListener);
            }
        } catch (Throwable ignored) {
        }
        hasAudioFocus = false;
    }

    // ====================================================================== web playback (embed / page)

    @SuppressLint("SetJavaScriptEnabled")
    private void buildWebUi() {
        buildWebUi(true);
    }

    /**
     * v7.2bi: {@code withOverlays=false} is used when a direct (MediaPlayer) playback falls back
     * to the WebView HTML5 player: the loading / error overlays already exist in the root and
     * must not be created twice.
     */
    @SuppressLint("SetJavaScriptEnabled")
    private void buildWebUi(boolean withOverlays) {
        webView = new WebView(this);
        webView.setBackgroundColor(Color.BLACK);
        WebSettings ws = webView.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setLoadsImagesAutomatically(true);
        ws.setBlockNetworkImage(false);
        ws.setUseWideViewPort(true);
        ws.setLoadWithOverviewMode(true);
        ws.setBuiltInZoomControls(false);
        ws.setDisplayZoomControls(false);
        ws.setAllowFileAccess(true);
        try {
            ws.setMediaPlaybackRequiresUserGesture(false);
        } catch (Throwable ignored) {
        }
        try {
            if (Build.VERSION.SDK_INT >= 21) {
                ws.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
            }
        } catch (Throwable ignored) {
        }
        try {
            CookieManager.getInstance().setAcceptCookie(true);
            if (Build.VERSION.SDK_INT >= 21) CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true);
        } catch (Throwable ignored) {
        }
        root.addView(webView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        if (withOverlays) buildSharedOverlays();
        showLoading();

        // themed title bar (matches the app's title bar: surface colour + hairline + title ink)
        int barH = dp(52);
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.VERTICAL);
        top.setBackgroundColor(RssColors.titleBarBg(this));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(6), 0, dp(8), 0);
        top.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, barH));

        View hairline = new View(this);
        hairline.setBackgroundColor(RssColors.divider(this));
        top.addView(hairline, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Math.round(dp(0.5f)))));

        FrameLayout.LayoutParams trlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        trlp.gravity = Gravity.TOP;
        root.addView(top, trlp);
        webTopBar = top;

        IconView back = new IconView(this, IconView.BACK, false);
        back.setIconColor(RssColors.titleBarText(this));
        back.setContentDescription("返回");
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        row.addView(back, new LinearLayout.LayoutParams(dp(44), dp(44)));

        TextView tv = new TextView(this);
        tv.setText(title.length() > 0 ? title : label);
        tv.setTextColor(RssColors.titleBarText(this));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams ttlp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        ttlp.leftMargin = dp(4);
        row.addView(tv, ttlp);

        TextView browser = new TextView(this);
        browser.setText("浏览器打开");
        browser.setTextColor(RssColors.accentText(this));
        browser.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        browser.setPadding(dp(10), dp(6), dp(10), dp(6));
        browser.setClickable(true);
        browser.setBackgroundDrawable(textActionBg());
        browser.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    RssDialogs.openBrowser(RssVideoActivity.this, url);
                } catch (Throwable ignored) {
                }
            }
        });
        row.addView(browser);

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onShowCustomView(View view, CustomViewCallback callback) {
                if (customView != null) {
                    try {
                        callback.onCustomViewHidden();
                    } catch (Throwable ignored) {
                    }
                    return;
                }
                customView = view;
                customCallback = callback;
                if (customContainer == null) {
                    customContainer = new FrameLayout(RssVideoActivity.this);
                    customContainer.setBackgroundColor(Color.BLACK);
                }
                customContainer.addView(view, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                root.addView(customContainer, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                webView.setVisibility(View.INVISIBLE);
                if (webTopBar != null) webTopBar.setVisibility(View.GONE);
                if (errorBox != null) errorBox.setVisibility(View.GONE);
                applyImmersive();
            }

            @Override
            public void onHideCustomView() {
                hideCustomView();
            }
        });
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String u) {
                return handleWebNavigation(u);
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                if (request == null || request.getUrl() == null) return true;
                return handleWebNavigation(request.getUrl().toString());
            }

            @Override
            public void onPageFinished(WebView view, String u) {
                hideLoading();
            }

            @Override
            public void onReceivedError(WebView view, int errorCode, String description, String failingUrl) {
                if (Build.VERSION.SDK_INT < 23 && failingUrl != null && failingUrl.equals(url)) {
                    showError("页面加载失败，请检查网络或改用浏览器打开");
                }
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request != null && request.isForMainFrame()) {
                    showError("页面加载失败，请检查网络或改用浏览器打开");
                }
            }
        });
        if (directWebFallback) loadHtml5Video();
        else webView.loadUrl(url);
    }

    /**
     * v7.2bi: HTML5 player page used when the native MediaPlayer cannot consume a direct media
     * URL (some CDNs drop its range requests mid-stream: "unexpected end of stream"). The
     * WebView's Chromium media stack handles the same URL reliably, matching the in-article
     * player, so fullscreen playback degrades gracefully instead of dead-ending on an error.
     */
    private void loadHtml5Video() {
        if (webView == null) return;
        String html = "<!DOCTYPE html><html><head><meta charset=\"utf-8\">"
                + "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">"
                + "<style>html,body{margin:0;padding:0;width:100%;height:100%;background:#000;overflow:hidden}"
                + "video{width:100%;height:100%;background:#000;object-fit:contain}</style></head><body>"
                + "<video id=\"v\" controls playsinline webkit-playsinline preload=\"metadata\""
                + (RssVideo.isHttp(poster) ? " poster=\"" + escAttr(poster) + "\"" : "")
                + " src=\"" + escAttr(url) + "\"></video>"
                + "<script>try{var v=document.getElementById('v');if(v&&v.play)v.play();}catch(e){}</script>"
                + "</body></html>";
        webView.loadDataWithBaseURL("https://localhost/", html, "text/html", "utf-8", null);
    }

    private static String escAttr(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;");
    }

    /**
     * v7.2bi: switches a failed direct playback to the WebView HTML5 player. Returns true when
     * the fallback was started (callers must not show the error dialog then).
     */
    private boolean fallbackToWebPlayer() {
        if (mode != MODE_DIRECT || directWebFallback) return false;
        directWebFallback = true;
        try {
            releasePlayer();
        } catch (Throwable ignored) {
        }
        try {
            releaseSurface();
        } catch (Throwable ignored) {
        }
        if (posterBitmap != null) {
            try {
                posterBitmap.recycle();
            } catch (Throwable ignored) {
            }
            posterBitmap = null;
        }
        if (texture != null) texture.setVisibility(View.GONE);
        if (posterView != null) {
            posterView.setImageDrawable(null);
            posterView.setVisibility(View.GONE);
        }
        if (controls != null) controls.setVisibility(View.GONE);
        hideError();
        hideLoading();
        // web branch owns the lifecycle from here on (onPause/onResume/onDestroy)
        mode = MODE_EMBED;
        buildWebUi(false);
        return true;
    }

    private boolean handleWebNavigation(String u) {
        if (u == null) return true;
        String low = u.toLowerCase(Locale.US);
        if (!low.startsWith("http://") && !low.startsWith("https://")) {
            // allow about:blank / inline scripts, block app deep links
            return !(low.startsWith("about:") || low.startsWith("javascript:") || low.startsWith("data:"));
        }
        if (sameHost(u, url)) return false;
        if (mode == MODE_PAGE) {
            try {
                RssDialogs.openBrowser(this, u);
            } catch (Throwable ignored) {
            }
        }
        return true;
    }

    /**
     * True when both URLs belong to the same site: identical host or the same registrable
     * domain (e.g. {@code player.bilibili.com} and {@code www.bilibili.com}), so an embedded
     * player may navigate to its provider's own pages inside the WebView.
     */
    private static boolean sameHost(String a, String b) {
        try {
            String ha = new URL(a).getHost();
            String hb = new URL(b).getHost();
            if (ha == null || hb == null) return false;
            ha = ha.toLowerCase(Locale.US);
            hb = hb.toLowerCase(Locale.US);
            if (ha.startsWith("www.")) ha = ha.substring(4);
            if (hb.startsWith("www.")) hb = hb.substring(4);
            if (ha.equals(hb)) return true;
            String sa = siteOf(ha);
            String sb = siteOf(hb);
            return sa.length() > 0 && sa.equals(sb);
        } catch (Throwable t) {
            return false;
        }
    }

    /** Last two dot-separated labels of a host name; "" for IPs / single-label hosts. */
    private static String siteOf(String host) {
        if (host == null) return "";
        String[] parts = host.split("\\.");
        if (parts.length < 2) return "";
        // IPv4 literals: all-numeric labels
        boolean numeric = true;
        for (String p : parts) {
            if (p.length() == 0) return "";
            for (int i = 0; i < p.length(); i++) {
                if (!Character.isDigit(p.charAt(i))) {
                    numeric = false;
                    break;
                }
            }
            if (!numeric) break;
        }
        if (numeric) return "";
        return parts[parts.length - 2] + "." + parts[parts.length - 1];
    }

    private void hideCustomView() {
        if (customView == null) return;
        try {
            if (customContainer != null) customContainer.removeAllViews();
            if (customContainer != null && customContainer.getParent() == root) root.removeView(customContainer);
        } catch (Throwable ignored) {
        }
        customView = null;
        WebChromeClient.CustomViewCallback cb = customCallback;
        customCallback = null;
        if (cb != null) {
            try {
                cb.onCustomViewHidden();
            } catch (Throwable ignored) {
            }
        }
        if (webView != null) webView.setVisibility(View.VISIBLE);
        if (webTopBar != null) webTopBar.setVisibility(View.VISIBLE);
        applyImmersive();
    }

    // ====================================================================== helpers

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    /** Small Canvas-drawn icon (back chevron / play / pause) with an optional floating disc. */
    private final class IconView extends View {
        static final int BACK = 0;
        static final int PLAY = 1;
        static final int PAUSE = 2;

        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private int mode;
        private final boolean circle;

        IconView(Context c, int mode, boolean circle) {
            super(c);
            this.mode = mode;
            this.circle = circle;
            setClickable(true);
                if (circle) setBackgroundDrawable(discBg());
            paint.setColor(Color.WHITE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
        }

        void setMode(int m) {
            if (mode == m) return;
            mode = m;
            invalidate();
        }

        void setIconColor(int color) {
            paint.setColor(color);
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            float cx = w * 0.5f, cy = h * 0.5f;
            float size = Math.min(w, h);
            if (mode == BACK) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(size * 0.075f);
                path.reset();
                path.moveTo(w * 0.60f, h * 0.24f);
                path.lineTo(w * 0.38f, h * 0.50f);
                path.lineTo(w * 0.60f, h * 0.76f);
                canvas.drawPath(path, paint);
            } else if (mode == PLAY) {
                paint.setStyle(Paint.Style.FILL);
                path.reset();
                float s = circle ? 0.34f : 0.36f;
                path.moveTo(cx - size * s * 0.55f, cy - size * s);
                path.lineTo(cx - size * s * 0.55f, cy + size * s);
                path.lineTo(cx + size * s * 0.95f, cy);
                path.close();
                canvas.drawPath(path, paint);
            } else {
                paint.setStyle(Paint.Style.FILL);
                float bw = size * 0.12f;
                float bh = size * 0.42f;
                float gap = size * 0.10f;
                Rect a = new Rect(Math.round(cx - gap - bw), Math.round(cy - bh),
                        Math.round(cx - gap), Math.round(cy + bh));
                Rect b = new Rect(Math.round(cx + gap), Math.round(cy - bh),
                        Math.round(cx + gap + bw), Math.round(cy + bh));
                canvas.drawRect(a, paint);
                canvas.drawRect(b, paint);
            }
        }
    }
}

package com.pally.floatinginst;

import android.annotation.SuppressLint;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.net.Uri;
import android.os.Message;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.PermissionRequest;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** One floating browser window: draggable, resizable, minimizable overlay hosting a full WebView. */
public class FloatingWindow implements WindowMenu.Host {

    interface NameCallback {
        void onName(String name);
    }

    private final FloatingService service;
    private final WindowManager wm;
    private final WindowManager.LayoutParams lp;
    private final View root;
    private final View contentArea;
    private final View grip;
    private final View titleBar;
    private WebView web;
    private static final int MAX_TABS = 10;
    private final ArrayList<Tab> tabs = new ArrayList<>();
    private Tab activeTab;
    private final FrameLayout webContainer;
    private final LinearLayout tabStrip;
    private final HorizontalScrollView tabScroll;
    private final View.OnTouchListener activateListener;
    private final float density;

    /** One browser tab: its own WebView plus the UI state restored when it becomes active. */
    private static class Tab {
        WebView web;
        String title = "";
        String url = "";
        Bitmap icon;
        int progress = 100;
        boolean desktop = false;
        DownloadHelper.Scan lastScan;
        String lastDownloadUrl = "";
        long lastHopAt = 0;
        final java.util.ArrayDeque<String> hops = new java.util.ArrayDeque<>();
        String gatewayUrl = "";
        int gatewayVisits = 0;
        boolean pendingAutoClick = false;
    }

    private final EditText address;
    private final TextView titleView;
    private final ImageView favicon;
    private final ProgressBar progress;
    private LinearLayout dlBar;
    private TextView dlJumpBtn;
    private TextView dlRetryBtn;
    private TextView dlContBtn;
    private boolean lastGateway = false;

    private boolean collapsed = false;
    private boolean maximized = false;
    private int expandedHeight;
    private int savedBX, savedBY, savedBW, savedBH;
    private boolean focusActive = false;

    private View customView;
    private WebChromeClient.CustomViewCallback customViewCallback;
    private int savedX, savedY, savedW, savedH;

    private static final Set<String> geoAllowed = new HashSet<>();
    private static final Set<String> geoDenied = new HashSet<>();
    private final View windowBody;

    private final int minW;
    private final int minH;
    private final int narrowLimit;
    private final int screenW;
    private final int screenH;

    @SuppressLint({"SetJavaScriptEnabled", "ClickableViewAccessibility"})
    FloatingWindow(FloatingService service, String initialUrl, boolean loadInitial) {
        this.service = service;
        wm = (WindowManager) service.getSystemService(Context.WINDOW_SERVICE);

        Resources res = Resources.getSystem();
        screenW = res.getDisplayMetrics().widthPixels;
        screenH = res.getDisplayMetrics().heightPixels;
        density = res.getDisplayMetrics().density;
        minW = dp(150);
        minH = dp(150);
        narrowLimit = dp(240);

        root = LayoutInflater.from(service).inflate(R.layout.floating_window, null, false);
        windowBody = root.findViewById(R.id.windowBody);
        contentArea = root.findViewById(R.id.contentArea);
        grip = root.findViewById(R.id.grip);
        address = root.findViewById(R.id.address);
        titleView = root.findViewById(R.id.winTitle);
        favicon = root.findViewById(R.id.favicon);
        progress = root.findViewById(R.id.progress);
        buildDownloadBar();
        titleBar = root.findViewById(R.id.titleBar);
        ImageButton btnMin = root.findViewById(R.id.btnMin);
        ImageButton btnMax = root.findViewById(R.id.btnMax);
        ImageButton btnClose = root.findViewById(R.id.btnClose);
        ImageButton btnGo = root.findViewById(R.id.btnGo);
        webContainer = root.findViewById(R.id.webContainer);
        tabStrip = root.findViewById(R.id.tabStrip);
        tabScroll = root.findViewById(R.id.tabScroll);
        TextView btnNewTab = root.findViewById(R.id.btnNewTab);

        lp = new WindowManager.LayoutParams(
                Math.round(screenW * WindowGeometry.START_W_FRAC),
                Math.round(screenH * WindowGeometry.START_H_FRAC),
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
                        | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        lp.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE;
        int[] pos = WindowGeometry.spawn(service.windows.size(), screenW, screenH, lp.width, lp.height, dp(28));
        lp.x = pos[0];
        lp.y = pos[1];
        expandedHeight = lp.height;

        ImageButton btnMenu = root.findViewById(R.id.btnMenu);
        btnMenu.setOnClickListener(v -> showWindowMenu(v));
        btnClose.setOnClickListener(v -> destroy());
        btnMin.setOnClickListener(v -> toggleCollapsed());
        btnMax.setOnClickListener(v -> toggleMaximized());
        btnGo.setOnClickListener(v -> navigate(address.getText().toString()));
        btnNewTab.setOnClickListener(v -> openNewTab(Prefs.home(service)));

        address.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_NULL) {
                navigate(address.getText().toString());
                return true;
            }
            return false;
        });

        View.OnTouchListener activate = (v, e) -> {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) activateFocus();
            return false;
        };
        activateListener = activate;
        address.setOnTouchListener(activate);
        btnGo.setOnTouchListener(activate);
        root.setOnTouchListener((v, e) -> {
            if (e.getActionMasked() == MotionEvent.ACTION_OUTSIDE) releaseFocus();
            return false;
        });
        titleBar.setOnTouchListener(new DragTouchListener());
        grip.setOnTouchListener(new ResizeTouchListener());

        root.setFocusableInTouchMode(true);
        root.setOnKeyListener((v, keyCode, event) -> {
            if (keyCode == android.view.KeyEvent.KEYCODE_BACK
                    && event.getAction() == android.view.KeyEvent.ACTION_UP) {
                if (customView != null) {
                    exitFullscreen();
                } else if (web.canGoBack()) {
                    web.goBack();
                } else if (!collapsed) {
                    toggleCollapsed();
                }
                return true;
            }
            return false;
        });

        Tab first = createTab();
        activateTab(first);
        if (loadInitial && initialUrl != null) {
            address.setText(initialUrl);
            first.url = initialUrl;
            web.loadUrl(initialUrl);
        }
        refreshTabs();
    }

    // ---------------------------------------------------------------- tabs

    private Tab createTab() {
        Tab t = new Tab();
        t.web = new WebView(service);
        t.desktop = Prefs.desktopDefault(service);
        t.web.setOnTouchListener(activateListener);
        configureWebView(t);
        tabs.add(t);
        return t;
    }

    private Tab openNewTab(String url) {
        if (customView != null) return null;
        if (tabs.size() >= MAX_TABS) {
            Toast.makeText(service, R.string.max_tabs, Toast.LENGTH_SHORT).show();
            return null;
        }
        if (collapsed) toggleCollapsed();
        Tab t = createTab();
        activateTab(t);
        if (url != null) {
            t.url = url;
            address.setText(url);
            web.loadUrl(url);
        }
        refreshTabs();
        return t;
    }

    private void activateTab(Tab t) {
        if (t == null || t == activeTab) return;
        if (activeTab != null) {
            try { activeTab.web.onPause(); } catch (Exception ignored) {}
            try { webContainer.removeView(activeTab.web); } catch (Exception ignored) {}
        }
        activeTab = t;
        web = t.web;
        try {
            WebSettings s = web.getSettings();
            s.setUserAgentString(t.desktop ? Prefs.DESKTOP_UA : null);
        } catch (Exception ignored) {}
        if (web.getParent() != null) ((ViewGroup) web.getParent()).removeView(web);
        webContainer.addView(web, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        try { web.onResume(); } catch (Exception ignored) {}
        if (focusActive) web.requestFocus();
        address.setText(t.url == null ? "" : t.url);
        titleView.setText(t.title == null || t.title.isEmpty()
                ? service.getString(R.string.app_name) : t.title);
        if (t.icon != null) favicon.setImageBitmap(t.icon);
        else favicon.setImageResource(R.drawable.ic_globe);
        progress.setProgress(t.progress);
        progress.setVisibility(t.progress >= 100 ? View.GONE : View.VISIBLE);
        lastGateway = t.lastScan != null && t.lastScan.gateway;
        updateDownloadBar();
        refreshTabs();
    }

    private void switchTab(Tab t) {
        if (customView != null || t == activeTab) return;
        activateTab(t);
    }

    private void closeTab(Tab t) {
        if (customView != null) return;
        if (tabs.size() <= 1) { destroy(); return; }
        int idx = tabs.indexOf(t);
        if (idx < 0) return;
        if (t == activeTab) {
            Tab next = tabs.get(idx > 0 ? idx - 1 : 1);
            activateTab(next);
        }
        tabs.remove(t);
        destroyTabWebView(t);
        refreshTabs();
    }

    private void destroyTabWebView(Tab t) {
        try {
            t.web.stopLoading();
            t.web.setWebViewClient(new WebViewClient());
            t.web.setWebChromeClient(null);
            t.web.loadUrl("about:blank");
            if (t.web.getParent() != null) ((ViewGroup) t.web.getParent()).removeView(t.web);
            t.web.destroy();
        } catch (Exception ignored) {}
    }

    private int dp(int v) {
        return (int) (v * density);
    }

    private void refreshTabs() {
        if (tabStrip == null) return;
        String[] labels = new String[tabs.size()];
        int active = 0;
        for (int i = 0; i < tabs.size(); i++) {
            Tab t = tabs.get(i);
            labels[i] = TabStrip.label(service, t.title, t.url);
            if (t == activeTab) active = i;
        }
        final View chip = TabStrip.bind(service, tabStrip, labels, active, density, new TabStrip.Listener() {
            @Override public void onSelect(int index) { if (index < tabs.size()) switchTab(tabs.get(index)); }
            @Override public void onClose(int index) { if (index < tabs.size()) closeTab(tabs.get(index)); }
        });
        if (chip != null) {
            chip.post(() -> {
                try { tabScroll.smoothScrollTo(Math.max(0, chip.getLeft() - dp(24)), 0); } catch (Exception ignored) {}
            });
        }
    }

    private void activateFocus() {
        if (focusActive || !root.isAttachedToWindow()) return;
        focusActive = true;
        lp.flags &= ~WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
        try { wm.updateViewLayout(root, lp); } catch (Exception ignored) {}
        root.postDelayed(() -> {
            if (!focusActive) return;
            android.view.inputmethod.InputMethodManager imm =
                    (android.view.inputmethod.InputMethodManager) service.getSystemService(Context.INPUT_METHOD_SERVICE);
            View f = root.findFocus();
            if (imm != null && f != null && f.onCheckIsTextEditor()) {
                imm.restartInput(f);
                if (f == address) imm.showSoftInput(f, 0);
            }
        }, 120);
    }

    private void releaseFocus() {
        if (!focusActive) return;
        focusActive = false;
        try {
            android.view.inputmethod.InputMethodManager imm =
                    (android.view.inputmethod.InputMethodManager) service.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(root.getWindowToken(), 0);
        } catch (Exception ignored) {}
        try { address.clearFocus(); web.clearFocus(); } catch (Exception ignored) {}
        lp.flags |= WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
        try { if (root.isAttachedToWindow()) wm.updateViewLayout(root, lp); } catch (Exception ignored) {}
    }

    void show() {
        wm.addView(root, lp);
    }

    WebView getWebView() {
        return web;
    }

    String currentTitle() {
        CharSequence t = titleView.getText();
        return t == null || t.length() == 0 ? service.getString(R.string.app_name) : t.toString();
    }

    String currentUrl() {
        try {
            return web == null ? "" : web.getUrl();
        } catch (Exception e) {
            return "";
        }
    }

    void bringToFront() {
        if (root.isAttachedToWindow()) wm.updateViewLayout(root, lp);
    }

    private void toggleCollapsed() {
        collapsed = !collapsed;
        if (collapsed) {
            expandedHeight = lp.height;
            contentArea.setVisibility(View.GONE);
            grip.setVisibility(View.GONE);
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
        } else {
            contentArea.setVisibility(View.VISIBLE);
            grip.setVisibility(View.VISIBLE);
            lp.height = expandedHeight;
        }
        try { wm.updateViewLayout(root, lp); } catch (Exception ignored) {}
    }

    private void toggleMaximized() {
        if (collapsed) toggleCollapsed();
        if (maximized) {
            lp.x = savedBX; lp.y = savedBY; lp.width = savedBW; lp.height = savedBH;
            maximized = false;
            grip.setVisibility(View.VISIBLE);
            applyNarrowMode();
        } else {
            savedBX = lp.x; savedBY = lp.y; savedBW = lp.width; savedBH = lp.height;
            lp.x = 0; lp.y = 0; lp.width = screenW; lp.height = screenH;
            maximized = true;
            grip.setVisibility(View.GONE);
        }
        try { wm.updateViewLayout(root, lp); } catch (Exception ignored) {}
    }

    private void applyNarrowMode() {
        boolean narrow = lp.width < narrowLimit;
        int vis = narrow ? View.GONE : View.VISIBLE;
        if (favicon.getVisibility() != vis) {
            favicon.setVisibility(vis);
            titleView.setVisibility(vis);
            int d = dp(4);
            if (narrow) titleBar.setPadding(d, 0, d, 0);
            else titleBar.setPadding(dp(10), 0, dp(6), 0);
        }
    }

    // ------------------------------------------------------------- the menu

    private void showWindowMenu(View anchor) {
        WindowMenu.show(service, this);
    }

    @Override
    public void goBack() {
        if (web != null && web.canGoBack()) web.goBack();
    }

    @Override
    public void goForward() {
        if (web != null && web.canGoForward()) web.goForward();
    }

    @Override
    public void reload() {
        if (web != null) web.reload();
    }

    @Override
    public void copyLink() {
        String url = currentUrl();
        if (url == null || url.isEmpty()) return;
        try {
            ClipboardManager cm = (ClipboardManager) service.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("url", url));
            Toast.makeText(service, R.string.link_copied, Toast.LENGTH_SHORT).show();
        } catch (Exception ignored) {}
    }

    @Override
    public void translate() {
        String url = currentUrl();
        if (url == null || !url.startsWith("http")) return;
        web.loadUrl("https://translate.google.com/translate?sl=auto&tl=ar&u=" + Prefs.enc(url));
    }

    @Override
    public boolean desktop() {
        return activeTab != null && activeTab.desktop;
    }

    @Override
    public void setDesktop(boolean on) {
        if (activeTab == null) return;
        activeTab.desktop = on;
        WebSettings s = web.getSettings();
        if (on) {
            s.setUserAgentString(Prefs.DESKTOP_UA);
            s.setUseWideViewPort(true);
            s.setLoadWithOverviewMode(true);
        } else {
            s.setUserAgentString(null);
        }
        web.reload();
    }

    @Override
    public boolean adBlock() {
        return AdBlocker.enabled;
    }

    @Override
    public void setAdBlock(boolean on) {
        Prefs.setAdBlock(service, on);
        if (web != null) web.reload();
    }

    public int blockedCount() {
        return AdBlocker.blockedCount();
    }

    public boolean openInside() {
        return Prefs.openInside(service);
    }

    public void setOpenInside(boolean on) {
        Prefs.setOpenInside(service, on);
    }

    public boolean stealthAds() {
        return Prefs.stealthAds(service);
    }

    public void setStealthAds(boolean on) {
        Prefs.setStealthAds(service, on);
        if (web != null) web.reload();
    }

    // ------------------------------------------------------- download helper

    private void buildDownloadBar() {
        dlBar = new LinearLayout(service);
        dlBar.setOrientation(LinearLayout.HORIZONTAL);
        dlBar.setGravity(Gravity.CENTER_VERTICAL);
        dlBar.setPadding(dp(4), dp(3), dp(4), dp(3));
        dlBar.setVisibility(View.GONE);
        dlJumpBtn = UiKit.pill(service, service.getString(R.string.dl_jump), true);
        dlJumpBtn.setTextSize(11);
        dlJumpBtn.setPadding(dp(8), dp(5), dp(8), dp(5));
        dlJumpBtn.setOnClickListener(v -> jumpToDownload());
        dlRetryBtn = UiKit.pill(service, service.getString(R.string.dl_retry_last), false);
        dlRetryBtn.setTextSize(11);
        dlRetryBtn.setPadding(dp(8), dp(5), dp(8), dp(5));
        dlRetryBtn.setOnClickListener(v -> retryLastDownload());
        dlContBtn = UiKit.pill(service, service.getString(R.string.dl_continue), false);
        dlContBtn.setTextSize(11);
        dlContBtn.setPadding(dp(8), dp(5), dp(8), dp(5));
        dlContBtn.setOnClickListener(v -> continueDownload());
        LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p1.setMarginEnd(dp(5));
        LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p2.setMarginEnd(dp(5));
        dlBar.addView(dlJumpBtn, p1);
        dlBar.addView(dlContBtn, p2);
        dlBar.addView(dlRetryBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        try { ((LinearLayout) contentArea).addView(dlBar, 0, blp); } catch (Exception ignored) {}
    }

    private void updateDownloadBar() {
        if (dlBar == null || activeTab == null) return;
        boolean hasLast = !activeTab.lastDownloadUrl.isEmpty();
        boolean show = lastGateway || hasLast;
        dlBar.setVisibility(show ? View.VISIBLE : View.GONE);
        dlRetryBtn.setVisibility(hasLast ? View.VISIBLE : View.GONE);
        dlContBtn.setVisibility(activeTab.gatewayVisits >= 2 ? View.VISIBLE : View.GONE);
    }

    private void scanPage() {
        final WebView w = web;
        final Tab tab = activeTab;
        if (w == null || tab == null) return;
        try {
            w.evaluateJavascript(Scripts.SCAN, value -> {
                DownloadHelper.Scan sc = DownloadHelper.parse(value == null ? "" : value);
                tab.lastScan = sc;
                if (sc.gateway) {
                    String norm = normalise(sc.pageUrl);
                    if (!norm.isEmpty() && norm.equals(tab.gatewayUrl)) {
                        tab.gatewayVisits++;
                    } else if (!norm.isEmpty()) {
                        if (tab.gatewayVisits == 0) { tab.gatewayUrl = norm; tab.gatewayVisits = 1; }
                    }
                }
                if (tab == activeTab) {
                    lastGateway = sc.gateway;
                    updateDownloadBar();
                }
            });
        } catch (Exception ignored) {}
    }

    private static String normalise(String u) {
        if (u == null) return "";
        int q = u.indexOf('#'); if (q >= 0) u = u.substring(0, q);
        return u.trim();
    }

    public void jumpToDownload() {
        final WebView w = web;
        if (w == null) return;
        try {
            w.evaluateJavascript(Scripts.SCAN, value -> {
                DownloadHelper.Scan sc = DownloadHelper.parse(value == null ? "" : value);
                if (activeTab != null) activeTab.lastScan = sc;
                lastGateway = sc.gateway;
                updateDownloadBar();
                if (!sc.cands.isEmpty()) {
                    if (sc.cands.size() == 1) startLinkDownload(sc.cands.get(0).url);
                    else DownloadHelper.showPicker(service, sc.cands, this::startLinkDownload);
                    return;
                }
                if (sc.meta != null && !sc.meta.isEmpty()) {
                    startLinkDownload(resolveUrl(sc.meta));
                    return;
                }
                Toast.makeText(service, R.string.dl_no_link_found, Toast.LENGTH_LONG).show();
            });
        } catch (Exception ignored) {}
    }

    private String resolveUrl(String rel) {
        if (rel == null) return null;
        String r = rel.trim();
        String l = r.toLowerCase(java.util.Locale.US);
        if (l.startsWith("http://") || l.startsWith("https://")) return r;
        try {
            String base = activeTab != null ? activeTab.url : null;
            if (base == null || base.isEmpty()) return r;
            return new java.net.URL(new java.net.URL(base), r).toString();
        } catch (Exception e) { return r; }
    }

    private void retryLastDownload() {
        Tab t = activeTab;
        if (t == null || t.lastDownloadUrl.isEmpty()) {
            Toast.makeText(service, R.string.dl_no_link_found, Toast.LENGTH_SHORT).show();
            return;
        }
        startLinkDownload(t.lastDownloadUrl);
    }

    /** Goes back to the gateway page and presses its download button once more. */
    private void continueDownload() {
        Tab t = activeTab;
        if (t == null || t.gatewayUrl.isEmpty() || web == null) {
            jumpToDownload();
            return;
        }
        t.pendingAutoClick = true;
        web.loadUrl(t.gatewayUrl);
        Toast.makeText(service, R.string.dl_auto_click, Toast.LENGTH_SHORT).show();
    }

    void startLinkDownload(String url) {
        if (url == null || url.isEmpty()) return;
        String ua = null;
        try { ua = web.getSettings().getUserAgentString(); } catch (Exception ignored) {}
        if (activeTab != null) activeTab.lastDownloadUrl = url;
        enqueueDownload(url, ua, null, null);
        updateDownloadBar();
    }

    @Override
    public boolean dateFix() {
        return Prefs.dateFix(service);
    }

    @Override
    public void setDateFix(boolean on) {
        Prefs.setDateFix(service, on);
        if (on) {
            injectFix(web);
        } else if (web != null) {
            web.reload();
        }
    }

    private void injectFix(WebView w) {
        if (w == null || !Prefs.dateFix(service)) return;
        try { w.evaluateJavascript(PageFix.JS, null); } catch (Exception ignored) {}
    }

    private void injectAdShield(WebView w) {
        if (w == null || !AdBlocker.enabled) return;
        if (Prefs.stealthAds(service)) return;
        try { w.evaluateJavascript(Scripts.SHIELD, null); } catch (Exception ignored) {}
    }

    private void injectStealthClean(WebView w) {
        if (w == null || !AdBlocker.enabled || !Prefs.stealthAds(service)) return;
        try { w.evaluateJavascript(Scripts.STEALTH_CLEAN, null); } catch (Exception ignored) {}
    }

    @Override
    public void toastMsg(int res) {
        Toast.makeText(service, res, Toast.LENGTH_SHORT).show();
    }

    @Override
    public void openSettings() {
        try {
            Intent i = new Intent(service, SettingsActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            service.startActivity(i);
        } catch (Exception ignored) {}
    }

    @Override
    public void openDownloads() {
        DownloadsDialog.show(service);
    }

    @Override
    public void newWindow() {
        service.newWindow(Prefs.home(service));
    }

    // -------------------------------------------------------------- lists

    private View itemRow(String title, String subtitle, int icon, final Runnable open, final Runnable remove) {
        LinearLayout container = new LinearLayout(service);
        container.setOrientation(LinearLayout.HORIZONTAL);
        container.setGravity(Gravity.CENTER_VERTICAL);
        View row = UiKit.listRow(service, icon, title, subtitle, open);
        container.addView(row, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (remove != null) {
            container.addView(UiKit.iconButton(service, R.drawable.ic_close, 14,
                    UiKit.col(service, R.color.text_dim), remove));
        }
        return container;
    }

    @Override
    public void showHistory() {
        final Sheet sheet = Sheet.open(service, 0.92f, 0.72f, Gravity.CENTER);
        LinearLayout body = sheet.body();
        body.addView(UiKit.sectionTitle(service, service.getString(R.string.menu_history)));
        List<HistoryStore.Entry> items = HistoryStore.list(service);
        if (items.isEmpty()) {
            body.addView(UiKit.empty(service, service.getString(R.string.history_empty)));
        } else {
            for (final HistoryStore.Entry e : items) {
                String title = e.title == null || e.title.isEmpty() ? e.url : e.title;
                String host = Uri.parse(e.url).getHost();
                body.addView(itemRow(title, host == null ? e.url : host, 0, () -> {
                    sheet.dismiss();
                    if (collapsed) toggleCollapsed();
                    if (web != null) web.loadUrl(e.url);
                }, null));
            }
        }
        TextView clear = UiKit.button(service, service.getString(R.string.menu_clear_history), false);
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp2.setMargins(dp(8), dp(10), dp(8), 0);
        clear.setOnClickListener(v -> {
            sheet.dismiss();
            clearHistory();
        });
        body.addView(clear, lp2);
    }

    @Override
    public void clearHistory() {
        HistoryStore.clear(service);
        Toast.makeText(service, R.string.history_cleared, Toast.LENGTH_SHORT).show();
    }

    @Override
    public void showWindows() {
        final Sheet sheet = Sheet.open(service, 0.9f, 0.6f, Gravity.CENTER);
        LinearLayout body = sheet.body();
        body.addView(UiKit.sectionTitle(service, service.getString(R.string.open_windows)));
        List<FloatingWindow> list = new ArrayList<>(service.windows);
        if (list.isEmpty()) body.addView(UiKit.empty(service, service.getString(R.string.no_windows)));
        for (final FloatingWindow w : list) {
            body.addView(itemRow(w.currentTitle(), null, R.drawable.ic_windows, () -> {
                sheet.dismiss();
                w.bringToFront();
            }, () -> {
                sheet.dismiss();
                w.destroy();
                showWindows();
            }));
        }
    }

    @Override
    public void showQuickLinks() {
        final Sheet sheet = Sheet.open(service, 0.92f, 0.7f, Gravity.CENTER);
        LinearLayout body = sheet.body();
        body.addView(UiKit.sectionTitle(service, service.getString(R.string.quick_links)));

        TextView add = UiKit.button(service, service.getString(R.string.add_current_page), true);
        LinearLayout.LayoutParams addLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        addLp.setMargins(dp(8), 0, dp(8), dp(8));
        add.setOnClickListener(v -> {
            final String url = currentUrl();
            if (url == null || url.isEmpty()) return;
            sheet.dismiss();
            promptName(service.getString(R.string.link_name_hint), currentTitle(), name -> {
                DataStore.addLink(service, name, url);
                Toast.makeText(service, R.string.link_added, Toast.LENGTH_SHORT).show();
                showQuickLinks();
            });
        });
        body.addView(add, addLp);

        List<DataStore.Item> items = DataStore.links(service);
        if (items.isEmpty()) body.addView(UiKit.empty(service, service.getString(R.string.links_empty)));
        for (final DataStore.Item it : items) {
            String host = Uri.parse(it.url).getHost();
            body.addView(itemRow(it.name, host == null ? it.url : host, R.drawable.ic_link, () -> {
                sheet.dismiss();
                if (collapsed) toggleCollapsed();
                if (web != null) web.loadUrl(it.url);
            }, () -> {
                sheet.dismiss();
                DataStore.removeLink(service, it.url);
                Toast.makeText(service, R.string.removed_entry, Toast.LENGTH_SHORT).show();
                showQuickLinks();
            }));
        }
    }

    @Override
    public void showBookmarks() {
        final Sheet sheet = Sheet.open(service, 0.92f, 0.7f, Gravity.CENTER);
        LinearLayout body = sheet.body();
        body.addView(UiKit.sectionTitle(service, service.getString(R.string.menu_bookmarks)));
        List<DataStore.Item> items = DataStore.bookmarks(service);
        if (items.isEmpty()) body.addView(UiKit.empty(service, service.getString(R.string.bookmarks_empty)));
        for (final DataStore.Item it : items) {
            String host = Uri.parse(it.url).getHost();
            body.addView(itemRow(it.name, host == null ? it.url : host, R.drawable.ic_star_on, () -> {
                sheet.dismiss();
                if (collapsed) toggleCollapsed();
                if (web != null) web.loadUrl(it.url);
            }, () -> {
                sheet.dismiss();
                DataStore.removeBookmark(service, it.url);
                Toast.makeText(service, R.string.removed_entry, Toast.LENGTH_SHORT).show();
                showBookmarks();
            }));
        }
    }

    @Override
    public void saveBookmark() {
        String url = currentUrl();
        if (url == null || url.isEmpty()) return;
        boolean ok = DataStore.addBookmark(service, currentTitle(), url);
        Toast.makeText(service, ok ? R.string.bookmark_saved : R.string.bookmark_exists,
                Toast.LENGTH_SHORT).show();
    }

    private void promptName(String hint, String initial, final NameCallback cb) {
        final Sheet sheet = Sheet.open(service, 0.9f, 0.5f, Gravity.CENTER);
        LinearLayout body = sheet.body();
        body.addView(UiKit.sectionTitle(service, hint));

        final EditText input = UiKit.input(service, hint);
        if (initial != null) input.setText(initial);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ilp.setMargins(dp(8), dp(4), dp(8), dp(10));
        body.addView(input, ilp);

        TextView save = UiKit.button(service, service.getString(R.string.save), true);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.setMargins(dp(8), 0, dp(8), 0);
        save.setOnClickListener(v -> {
            String name = input.getText().toString().trim();
            sheet.dismiss();
            cb.onName(name);
        });
        body.addView(save, slp);
        sheet.focusInput(input);
    }

    // ------------------------------------------------------------- paging

    private void navigate(String input) {
        if (input == null) return;
        String q = input.trim();
        if (q.isEmpty()) return;
        if (web != null) web.loadUrl(toUrl(service, q));
    }

    static String toUrl(Context c, String q) {
        String t = q == null ? "" : q.trim();
        if (t.isEmpty()) return Prefs.home(c);
        boolean looksLikeUrl = !t.contains(" ")
                && (t.matches("^[a-zA-Z][a-zA-Z0-9+.-]*://.*") || t.matches("^[\\w-]+(\\.[\\w-]+)+.*"));
        if (looksLikeUrl) {
            return t.contains("://") ? t : "https://" + t;
        }
        return Prefs.searchUrl(c, t);
    }

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    private void configureWebView(final Tab tab) {
        final WebView w = tab.web;
        WebSettings s = w.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setLoadsImagesAutomatically(true);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        s.setSupportZoom(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        s.setSupportMultipleWindows(true);
        s.setJavaScriptCanOpenWindowsAutomatically(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(true);
        s.setSafeBrowsingEnabled(true);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setUserAgentString(tab.desktop ? Prefs.DESKTOP_UA : null);

        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(w, true);
        w.addJavascriptInterface(new JsBridge(new JsBridge.Callback() {
            @Override public void onDownloadLink(String url) { startLinkDownload(url); }
            @Override public void onBlockedPopup(String url) { AdBlocker.noteBlocked(); }
        }), "PallyJs");

        w.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String url = request.getUrl() == null ? null : request.getUrl().toString();
                if (url != null && AdBlocker.isBlockedNav(url)) {
                    AdBlocker.noteBlocked();
                    return true;
                }
                return LinkRouter.handle(service, view, url);
            }

            @Override
            public void onPageStarted(WebView view, String url, Bitmap fav) {
                String host = Uri.parse(url == null ? "" : url).getHost();
                tab.url = url == null ? "" : url;
                tab.progress = 0;
                tab.title = host != null ? host : (view.getTitle() == null ? "" : view.getTitle());
                long now = System.currentTimeMillis();
                String hu = url == null ? "" : url;
                if (tab.lastHopAt > 0 && now - tab.lastHopAt < 20000 && !hu.isEmpty()) {
                    tab.hops.addLast(hu);
                } else {
                    tab.hops.clear();
                    if (!hu.isEmpty()) tab.hops.addLast(hu);
                }
                while (tab.hops.size() > 12) tab.hops.pollFirst();
                tab.lastHopAt = now;
                if (tab == activeTab) {
                    progress.setVisibility(View.VISIBLE);
                    progress.setProgress(0);
                    titleView.setText(tab.title);
                    if (!address.hasFocus() && url != null) address.setText(url);
                }
                injectAdShield(view);
                refreshTabs();
            }

            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                if (request.getUrl() != null) {
                    String u = request.getUrl().toString();
                    if (request.isForMainFrame()) {
                        if (AdBlocker.isBlockedNav(u)) {
                            AdBlocker.noteBlocked();
                            return Prefs.stealthAds(service) ? silentPage() : blockedPage(u);
                        }
                    } else if (AdBlocker.isBlocked(u)) {
                        AdBlocker.noteBlocked();
                        if (Prefs.stealthAds(service)) {
                            WebResourceResponse stub = stealthStub(u);
                            if (stub != null) return stub;
                        } else {
                            return new WebResourceResponse("text/plain", "utf-8",
                                    new ByteArrayInputStream(new byte[0]));
                        }
                    }
                }
                return super.shouldInterceptRequest(view, request);
            }

            @Override
            public void onPageCommitVisible(WebView view, String url) {
                super.onPageCommitVisible(view, url);
                injectFix(view);
                injectAdShield(view);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                if (url != null) tab.url = url;
                String t = view.getTitle();
                if (t != null && !t.isEmpty()) tab.title = t;
                if (tab == activeTab) {
                    if (url != null && !address.hasFocus()) address.setText(url);
                    if (t != null && !t.isEmpty()) titleView.setText(t);
                }
                injectFix(view);
                injectAdShield(view);
                injectStealthClean(view);
                if (tab == activeTab) scanPage();
                if (tab.pendingAutoClick && view != null) {
                    tab.pendingAutoClick = false;
                    try { view.evaluateJavascript(Scripts.CLICK, null); } catch (Exception ignored) {}
                }
                refreshTabs();
                HistoryStore.add(service, url, t);
            }
        });

        w.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                tab.progress = newProgress;
                if (tab != activeTab) return;
                progress.setProgress(newProgress);
                progress.setVisibility(newProgress >= 100 ? View.GONE : View.VISIBLE);
            }

            @Override
            public void onReceivedTitle(WebView view, String title) {
                if (title != null && !title.isEmpty()) {
                    tab.title = title;
                    if (tab == activeTab) titleView.setText(title);
                    refreshTabs();
                }
            }

            @Override
            public void onReceivedIcon(WebView view, Bitmap icon) {
                if (icon != null) {
                    tab.icon = icon;
                    if (tab == activeTab) favicon.setImageBitmap(icon);
                }
            }

            @Override
            public boolean onShowFileChooser(WebView webView, ValueCallback<Uri[]> callback,
                                             FileChooserParams params) {
                if (FilePickerBridge.pending != null) {
                    callback.onReceiveValue(null);
                    return true;
                }
                FilePickerBridge.pending = callback;
                try {
                    FilePickerBridge.intent = params.createIntent();
                } catch (Exception e) {
                    FilePickerBridge.intent = new Intent(Intent.ACTION_GET_CONTENT)
                            .addCategory(Intent.CATEGORY_OPENABLE)
                            .setType("*/*");
                }
                try {
                    Intent i = new Intent(service, FilePickerActivity.class);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    service.startActivity(i);
                    return true;
                } catch (Exception e) {
                    FilePickerBridge.pending = null;
                    FilePickerBridge.intent = null;
                    return false;
                }
            }

            @Override
            public boolean onCreateWindow(WebView view, boolean isDialog, boolean isUserGesture, Message resultMsg) {
                if (Prefs.stealthAds(service)) return routePopup(resultMsg);
                WebView.WebViewTransport transport = (WebView.WebViewTransport) resultMsg.obj;
                if (customView == null && tabs.size() < MAX_TABS) {
                    Tab nt = openNewTab(null);
                    if (nt != null) {
                        transport.setWebView(nt.web);
                        resultMsg.sendToTarget();
                        return true;
                    }
                }
                FloatingWindow nw = service.newDialogWindow();
                if (nw == null) return false;
                transport.setWebView(nw.getWebView());
                resultMsg.sendToTarget();
                return true;
            }

            @Override
            public void onGeolocationPermissionsShowPrompt(String origin, android.webkit.GeolocationPermissions.Callback callback) {
                if (geoAllowed.contains(origin)) { callback.invoke(origin, true, false); return; }
                if (geoDenied.contains(origin)) { callback.invoke(origin, false, false); return; }
                askConsent(origin, service.getString(R.string.geo_prompt), () -> {
                    geoAllowed.add(origin);
                    if (service.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)
                            == PackageManager.PERMISSION_GRANTED) {
                        callback.invoke(origin, true, false);
                    } else {
                        PermissionActivity.request(service,
                                new String[]{android.Manifest.permission.ACCESS_FINE_LOCATION,
                                        android.Manifest.permission.ACCESS_COARSE_LOCATION},
                                ok -> callback.invoke(origin, ok, false));
                    }
                }, () -> {
                    geoDenied.add(origin);
                    callback.invoke(origin, false, false);
                });
            }

            @Override
            public boolean onJsAlert(WebView view, String url, String message, final android.webkit.JsResult result) {
                showJsDialog(null, message, result, null);
                return true;
            }

            @Override
            public boolean onJsConfirm(WebView view, String url, String message, final android.webkit.JsResult result) {
                showJsDialog(null, message, result, null);
                return true;
            }

            @Override
            public boolean onJsPrompt(WebView view, String url, String message, String defaultValue,
                                      final android.webkit.JsPromptResult result) {
                showJsDialog(message, defaultValue, result, result);
                return true;
            }

            @Override
            public void onPermissionRequest(PermissionRequest request) {
                final List<String> wanted = new ArrayList<>();
                final List<String> needPerms = new ArrayList<>();
                for (String res : request.getResources()) {
                    if (PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(res)) {
                        wanted.add(res);
                        if (service.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)
                                != PackageManager.PERMISSION_GRANTED) {
                            needPerms.add(android.Manifest.permission.RECORD_AUDIO);
                        }
                    } else if (PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(res)) {
                        wanted.add(res);
                        if (service.checkSelfPermission(android.Manifest.permission.CAMERA)
                                != PackageManager.PERMISSION_GRANTED) {
                            needPerms.add(android.Manifest.permission.CAMERA);
                        }
                    }
                }
                if (wanted.isEmpty()) { request.deny(); return; }
                String origin = request.getOrigin() != null ? request.getOrigin().toString() : "";
                askConsent(origin, service.getString(R.string.media_prompt), () -> {
                    if (needPerms.isEmpty()) {
                        grantMedia(request, wanted);
                    } else {
                        PermissionActivity.request(service,
                                needPerms.toArray(new String[0]),
                                ok -> grantMedia(request, wanted));
                    }
                }, request::deny);
            }

            @Override
            public void onShowCustomView(View view, CustomViewCallback callback) {
                if (customView != null || tab != activeTab) { callback.onCustomViewHidden(); return; }
                customView = view;
                customViewCallback = callback;
                savedX = lp.x; savedY = lp.y; savedW = lp.width; savedH = lp.height;
                ((FrameLayout) root).addView(view, new FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
                windowBody.setVisibility(View.GONE);
                grip.setVisibility(View.GONE);
                lp.x = 0; lp.y = 0;
                lp.width = screenW; lp.height = screenH;
                try { wm.updateViewLayout(root, lp); } catch (Exception ignored) {}
            }

            @Override
            public void onHideCustomView() {
                exitFullscreen();
            }
        });

        w.setDownloadListener(new DownloadListener() {
            @Override
            public void onDownloadStart(String url, String userAgent, String contentDisposition,
                                        String mimeType, long contentLength) {
                if (url == null || url.startsWith("blob:") || url.startsWith("data:")) {
                    Toast.makeText(service, R.string.download_unsupported, Toast.LENGTH_LONG).show();
                    return;
                }
                if (android.os.Build.VERSION.SDK_INT < 29
                        && service.checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
                        != PackageManager.PERMISSION_GRANTED) {
                    PermissionActivity.request(service,
                            new String[]{android.Manifest.permission.WRITE_EXTERNAL_STORAGE},
                            ok -> {
                                if (ok) enqueueDownload(url, userAgent, contentDisposition, mimeType);
                                else Toast.makeText(service, R.string.download_failed, Toast.LENGTH_SHORT).show();
                            });
                    return;
                }
                enqueueDownload(url, userAgent, contentDisposition, mimeType);
            }
        });
    }

    private WebResourceResponse blockedPage(String url) {
        String html = "<!doctype html><html><head><meta charset=\"utf-8\">"
                + "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">"
                + "<style>body{margin:0;font-family:sans-serif;background:#16233a;color:#e8edf5;"
                + "display:flex;align-items:center;justify-content:center;height:100vh;text-align:center}"
                + "p{padding:24px;font-size:15px;line-height:1.7}small{opacity:.6;word-break:break-all}</style>"
                + "</head><body><p>" + escapeHtml(service.getString(R.string.ad_page_blocked))
                + "<br><small>" + escapeHtml(url) + "</small></p></body></html>";
        return new WebResourceResponse("text/html", "utf-8",
                new ByteArrayInputStream(html.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }

    private static String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    /** Stealth mode: a neutral 200 so the page cannot tell the request was blocked; null lets ad scripts load. */
    private WebResourceResponse stealthStub(String url) {
        String lower = url.toLowerCase(java.util.Locale.US);
        String path = lower;
        int q = path.indexOf('?'); if (q >= 0) path = path.substring(0, q);
        int h = path.indexOf('#'); if (h >= 0) path = path.substring(0, h);
        // Let ad scripts load for real: detectors check that adsbygoogle and friends exist.
        if (path.endsWith(".js") || path.contains("/js/") || path.contains("adsbygoogle") || path.contains("show_ads")) {
            return null;
        }
        try {
            if (path.endsWith(".png") || path.endsWith(".gif") || path.endsWith(".jpg")
                    || path.endsWith(".jpeg") || path.endsWith(".webp")) {
                byte[] px = android.util.Base64.decode(
                        "R0lGODlhAQABAIAAAAAAAP///yH5BAEAAAAALAAAAAABAAEAAAIBRAA7", android.util.Base64.DEFAULT);
                return new WebResourceResponse("image/gif", "utf-8", new ByteArrayInputStream(px));
            }
            if (path.endsWith(".json") || lower.contains("json")) {
                return new WebResourceResponse("application/json", "utf-8",
                        new ByteArrayInputStream("{}".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
            }
            if (path.endsWith(".css")) {
                return new WebResourceResponse("text/css", "utf-8", new ByteArrayInputStream(new byte[0]));
            }
            if (path.endsWith(".html") || path.endsWith(".htm")) {
                return new WebResourceResponse("text/html", "utf-8",
                        new ByteArrayInputStream("<!doctype html><html><body></body></html>".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
            }
            return new WebResourceResponse("text/plain", "utf-8", new ByteArrayInputStream(new byte[0]));
        } catch (Exception e) {
            return null;
        }
    }

    private WebResourceResponse silentPage() {
        return new WebResourceResponse("text/html", "utf-8", 200, "OK", null,
                new ByteArrayInputStream("<!doctype html><html><body></body></html>".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }

    /** Stealth popups: a detached router WebView that drops ad popups, saves file links and opens real pages as tabs. */
    private boolean routePopup(Message resultMsg) {
        try {
            final WebView router = new WebView(service);
            WebSettings rs = router.getSettings();
            rs.setJavaScriptEnabled(true);
            rs.setDomStorageEnabled(true);
            router.setWebViewClient(new WebViewClient() {
                @Override
                public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest request) {
                    String u = request.getUrl() == null ? null : request.getUrl().toString();
                    if (u != null) handlePopupUrl(u);
                    return true;
                }
            });
            router.setDownloadListener((url, ua, cd, mime, len) -> {
                if (url != null) enqueueDownload(url, ua, cd, mime);
            });
            WebView.WebViewTransport transport = (WebView.WebViewTransport) resultMsg.obj;
            transport.setWebView(router);
            resultMsg.sendToTarget();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private void handlePopupUrl(String u) {
        if (u == null || u.isEmpty()) return;
        if (AdBlocker.isBlockedNav(u)) {
            AdBlocker.noteBlocked();
            return;
        }
        if (DownloadHelper.isFileUrl(u)) {
            startLinkDownload(u);
            return;
        }
        String l = u.toLowerCase(java.util.Locale.US);
        if (l.startsWith("http://") || l.startsWith("https://")) {
            openNewTab(u);
        } else {
            LinkRouter.handle(service, null, u);
        }
    }

    private void exitFullscreen() {
        if (customView == null) return;
        try { ((FrameLayout) root).removeView(customView); } catch (Exception ignored) {}
        customView = null;
        windowBody.setVisibility(View.VISIBLE);
        if (!collapsed) grip.setVisibility(View.VISIBLE);
        lp.x = savedX; lp.y = savedY; lp.width = savedW; lp.height = savedH;
        try { wm.updateViewLayout(root, lp); } catch (Exception ignored) {}
        try { customViewCallback.onCustomViewHidden(); } catch (Exception ignored) {}
        customViewCallback = null;
    }

    private void grantMedia(PermissionRequest request, List<String> wanted) {
        List<String> grant = new ArrayList<>();
        for (String res : wanted) {
            if (PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(res)
                    && service.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)
                    == PackageManager.PERMISSION_GRANTED) {
                grant.add(res);
            } else if (PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(res)
                    && service.checkSelfPermission(android.Manifest.permission.CAMERA)
                    == PackageManager.PERMISSION_GRANTED) {
                grant.add(res);
            }
        }
        try {
            if (grant.isEmpty()) request.deny();
            else request.grant(grant.toArray(new String[0]));
        } catch (Exception ignored) {}
    }

    private void askConsent(String title, String message, Runnable onAllow, Runnable onDeny) {
        try {
            android.app.AlertDialog dialog = new android.app.AlertDialog.Builder(service)
                    .setTitle(title)
                    .setMessage(message)
                    .setPositiveButton(R.string.allow, (d, w) -> onAllow.run())
                    .setNegativeButton(R.string.deny, (d, w) -> onDeny.run())
                    .setOnCancelListener(d -> onDeny.run())
                    .create();
            if (dialog.getWindow() != null) {
                dialog.getWindow().setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY);
            }
            dialog.show();
        } catch (Exception e) {
            onDeny.run();
        }
    }

    private void enqueueDownload(String url, String userAgent, String contentDisposition, String mimeType) {
        try {
            String name = DownloadNames.fileName(url, contentDisposition, mimeType);
            String type = DownloadNames.mimeFor(name, mimeType);
            String page = activeTab != null ? activeTab.url : null;
            String referer = page != null && page.startsWith("http") ? page : "";
            if (activeTab != null) activeTab.lastDownloadUrl = url;
            Downloads.enqueue(service, url, userAgent, referer, name, type);
            Toast.makeText(service, service.getString(R.string.download_started) + ": " + name,
                    Toast.LENGTH_SHORT).show();
            updateDownloadBar();
        } catch (Exception e) {
            Toast.makeText(service, R.string.download_failed, Toast.LENGTH_SHORT).show();
        }
    }

    void destroy() {
        try {
            if (customViewCallback != null) customViewCallback.onCustomViewHidden();
        } catch (Exception ignored) {}
        for (Tab t : new ArrayList<>(tabs)) destroyTabWebView(t);
        tabs.clear();
        try {
            if (root.isAttachedToWindow()) wm.removeView(root);
        } catch (Exception ignored) {}
        service.unregister(this);
    }

    private class DragTouchListener implements View.OnTouchListener {
        private int startX, startY;
        private float touchX, touchY;

        @Override
        public boolean onTouch(View v, MotionEvent e) {
            switch (e.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    startX = lp.x;
                    startY = lp.y;
                    touchX = e.getRawX();
                    touchY = e.getRawY();
                    bringToFront();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    lp.x = startX + (int) (e.getRawX() - touchX);
                    lp.y = Math.max(0, startY + (int) (e.getRawY() - touchY));
                    try { wm.updateViewLayout(root, lp); } catch (Exception ignored) {}
                    return true;
                default:
                    return false;
            }
        }
    }

    private class ResizeTouchListener implements View.OnTouchListener {
        private int startW, startH;
        private float touchX, touchY;

        @Override
        public boolean onTouch(View v, MotionEvent e) {
            switch (e.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    startW = lp.width;
                    startH = lp.height;
                    touchX = e.getRawX();
                    touchY = e.getRawY();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    lp.width = clamp(startW + (int) (e.getRawX() - touchX), minW, screenW);
                    lp.height = clamp(startH + (int) (e.getRawY() - touchY), minH, (int) (screenH * 0.95f));
                    applyNarrowMode();
                    try { wm.updateViewLayout(root, lp); } catch (Exception ignored) {}
                    return true;
                default:
                    return false;
            }
        }
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(v, hi));
    }

    private void showJsDialog(String message, String defOrMessage, final android.webkit.JsResult result,
                              final android.webkit.JsPromptResult promptResult) {
        try {
            android.app.AlertDialog.Builder b = new android.app.AlertDialog.Builder(service);
            final EditText input;
            if (promptResult != null) {
                b.setTitle(message);
                input = new EditText(service);
                if (defOrMessage != null) input.setText(defOrMessage);
                b.setView(input);
            } else {
                b.setMessage(defOrMessage);
                input = null;
            }
            b.setPositiveButton(android.R.string.ok, (d, which) -> {
                if (promptResult != null) promptResult.confirm(input.getText().toString());
                else result.confirm();
            });
            b.setNegativeButton(android.R.string.cancel, (d, which) -> result.cancel());
            b.setOnCancelListener(d -> result.cancel());
            android.app.AlertDialog dialog = b.create();
            if (dialog.getWindow() != null) {
                dialog.getWindow().setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY);
            }
            dialog.show();
        } catch (Exception e) {
            result.cancel();
        }
    }
}

# Floating Inst. (Pally build)

A fast floating browser for Android. A link opens in a small overlay window above whatever app you are
in, with its own tabs, drag and resize, maximize and a download manager.

- package: `com.pally.floatinginst`
- minSdk 26, compileSdk/targetSdk 34
- no third-party dependencies (Android framework only)

Built by GitHub Actions: `.github/workflows/build.yml` runs `gradle assembleDebug` on JDK 17 with
Gradle 8.7 and publishes `floating-inst-pally-v<version>.apk` on the matching release.

This repository is an independent reimplementation for side-by-side installation; it does not
touch the older `floating-inst` repository.

## Version log

- **v1.2.6 (versionCode 9)** — no white flash.
  - **Cause**: tapping a link from another app launched `MainActivity` (singleTask, light window background), which drew its light window for a moment before starting the floating service and finishing.
  - **Trampoline**: `ACTION_VIEW` (http/https) and `ACTION_WEB_SEARCH` moved from `MainActivity` to a new exported, invisible `OpenLinkActivity` with a transparent theme (no layout, no animation, no preview, transparent splash on Android 12+), its own task affinity and no recents entry, so the main task never comes to the front. It starts `FloatingService` with the URL and finishes immediately. Without overlay permission it falls back to the home screen with the permission card, as before. `MainActivity`'s launcher filter is unchanged; the browser-role qualifier stays on the trampoline's VIEW filter.
  - **Navy until the page paints**: the floating window root and its page container use a rounded navy `#0E1B2A` background, and each new WebView starts navy (`onPageStarted` resets it to navy); after the page finishes it returns to the normal white page background. A load never flashes white.
  - Nothing from v1.2.5 changed: default-browser button/status, link fallback when Chrome is frozen, downloads, settings, ad block and popup policy are intact.

- **v1.2.5 (versionCode 8)** — default browser.
  - **«اجعل Floating Inst. هو المتصفح الافتراضي» button** on the home screen and in Settings.
    On Android 10+ it opens the system's browser-role request (`RoleManager.ROLE_BROWSER`), with
    the «Default apps» settings screen as a fallback; on Android 8–9 it opens a link chooser with
    a note to pick Floating Inst. and tap «دائمًا». A status line shows whether Floating Inst. is
    currently the default browser.
  - **Manifest qualifies for the browser role**: the exported main activity keeps its
    `ACTION_VIEW` filter for `http` and `https` with `DEFAULT` + `BROWSABLE` (no `autoVerify`,
    no priority), the launcher filter gains `CATEGORY_APP_BROWSER`, and the app declares
    `android.software.webview`. A link opened through the browser role loads in a floating
    window and the activity finishes back to the app underneath. Links are never hijacked while
    another browser is the default: only the explicit button asks for the role.
  - **Help note in Settings**: «لو تطبيق تاني فشل يفتح لينك لأن كروم متجمّد: إما تفكّ تجميد كروم، أو تخلّي Floating Inst المتصفح الافتراضي».
  - Nothing else changed: downloads, ad block, links/Chrome fallback, settings, popup policy and
    design stay as in v1.2.4.

- **v1.2.4 (versionCode 7)** — links keep working when Chrome is frozen.
  - **No «app not available» dialog**: when a link or `intent://` from inside a floating
    window points at Chrome (`com.android.chrome`) or at any app/package that is disabled or
    suspended (for example frozen by a root freezer app), Floating Inst. no longer launches it.
    Any http/https address (or `browser_fallback_url`) opens in the floating window instead;
    `googlechrome://` wrapper links and `market://` links fall back to the page inside the
    floating window too. Non-web schemes whose app is unavailable show the app's own short toast.
  - **External launch preflight**: before handing an intent to another app, the resolved activity
    and its package are checked (enabled, not suspended, not Chrome, not Floating Inst. itself);
    `ActivityNotFoundException` / `SecurityException` / any launch failure falls back to the
    floating window when there is a web address.
  - **Full browser candidate from other apps**: the exported main activity keeps its
    `ACTION_VIEW` filter for `http` and `https` with `DEFAULT` + `BROWSABLE`, and gains an
    `ACTION_WEB_SEARCH` filter; a `WEB_SEARCH` query opens the search results in a floating
    window. No `autoVerify` and no priority, so nothing hijacks while Chrome is enabled.
  - Downloads, ad block, settings, popup policy and the design from v1.2.3 are unchanged.

- **v1.2.3 (versionCode 6)** — download controls, a full Settings screen and smoother app hand-offs.
  - **Confirm before downloading**: every download now opens a small sheet with the file name, its
    size (Content-Length when known, else «غير معروف»), the site it comes from, and two buttons:
    «تحميل» and «إلغاء». Nothing downloads until «تحميل» is pressed. The «اسأل قبل التحميل» switch
    (default on) is in the window menu and in Settings.
  - **System-managed downloads**: transfers go through Android's DownloadManager and are enqueued
    immediately, independent of the floating window or WebView. Closing a window, stopping
    FloatingService or destroying an activity never cancels them, and the system download
    notification keeps showing real progress. Cookie, User-Agent and Referer are forwarded.
  - **Downloads screen**: the sheet from the menu and the new in-app screen (from the notification,
    the home download button and Settings) show each download with name, progress bar, percent,
    downloaded/total size and state (شغال، متوقف، مكتمل، فشل) and offer pause, resume, cancel, retry,
    plus the finished-file options (open with, share, open Downloads folder, delete). The list
    refreshes live.
  - **Pause/resume note**: DownloadManager has no public pause, so pause stops the system download
    and resume starts it again from the beginning.
  - **Opening a file or external app**: launching an installer/file/external-app link now folds the
    floating windows into their title bars first (the shrink button state), so the opened app is
    visible right away; nothing raises Floating Inst. back over it.
  - **Settings screen** (gear on the home screen and the window menu): ask-before-download,
    open-links-inside, popup policy, desktop and date-fix defaults, ad block and its host list,
    translate target, theme (system/light/dark), new-window size, window opacity, quick links,
    downloads folder, clear history/bookmarks/cache, and version info. All defaults match v1.2.2.
- **v1.2.2 (versionCode 5)** — regression fix on top of v1.2.0.
  - **Ad block restored**: v1.2.0's `shouldInterceptRequest` host blocker is back untouched (no injected ad scripts, no main-frame rewrite), with the extra ad/tracker hosts from v1.2.1 added to the list.
  - **Downloads restored**: the v1.2.0 download path (WebView download listener to the built-in download manager). Removed the injected click/window.open shim, the script bridge, the download bar and the gateway helper from this build; they are pending for a later version.
  - **No tab stealing**: `window.open`/`target=_blank` without a user tap is refused; a tapped popup opens as a background tab and never switches the current tab; a popup that loads an ad host is closed. The current window and tab stay on screen.
  - Kept from v1.2.1: open links inside the browser toggle, the Android "open with" chooser entry, and the finished-download file options (open with, share, folder, delete).
- **v1.2.1 (versionCode 4)**
  - **Open links inside the browser** (default on; window menu «افتح الروابط جوه المتصفح» and
    Settings): `intent://` links carrying an http(s) address (Chrome Custom Tabs, "open in app"
    banners, ad redirects), `googlechrome://` / `googlechromes://` / `microsoft-edge:` links and
    `browser_fallback_url` all load in the floating window instead of leaving the app. `chrome://`
    style internals are refused with a message instead of handing off to Chrome. `tel:`, `mailto:`,
    `whatsapp:`, `market:` and other app links keep opening their own app. Turning the switch off
    restores the old behaviour.
  - **Chooser option**: the main activity keeps its `ACTION_VIEW` + `DEFAULT` + `BROWSABLE`
    intent-filter for `http` and `https` (exported), so Floating Inst. appears in Android's
    "open with" list next to the big browsers.
  - **Downloads control**: tapping a finished download opens its options — open with the system
    chooser, share, open the Downloads folder, or delete the file. Added a framework-only file
    provider (`FileShareProvider`, `content://com.pally.floatinginst.files/...`) declared with
    `res/xml/file_paths.xml` covering the public Download folder, the app download folder and the
    internal fallback. The `فتح` button and the folder icon on a finished row are wired to the same
    actions; pause / resume / cancel / retry are unchanged.
  - **Ad handling**: bigger host list (video, mobile and regional ad networks), ad-shaped URL path
    checks for subresources, ad redirects and click-throughs blocked on the main page, an injected
    `window.open` shim that drops popups to ad hosts, and a live count of blocked items in the ad
    block row of the menu. The on/off toggle is unchanged.
  - **Download-path helper** (from the owner's VexFile example link): every tab keeps its hop
    chain; a page is flagged as a download gateway when it carries a file link (extension / data-*
    / onclick / script URL / meta refresh), or a download button with a countdown / skip text.
    A bar appears with «قفز لوصلة التحميل» (jump — scans the page and hands the best file URL straight
    to the downloader, or lists the candidates), «كمّل التحميل» (goes back to the gateway page and
    presses its download button again — for the tap-download-several-times loop), and «إعادة آخر
    رابط» (retry from the last real link). window.open and file-anchor clicks become downloads
    instead of following the ad page; popups fired without a tap are dropped.
  - **Stealth ad block** «إخفاء حجب الإعلانات عن المواقع» (menu + Settings, off by default): blocked
    subresources answer with quiet 200 stubs (1px image, empty css, empty js) instead of errors,
    ad scripts are allowed to load so adsbygoogle and detectors still see them, no window.open
    override or PallyJs globals are injected, ad-host navigations get a blank page with no
    "blocked" text, "disable your adblock" banners are hidden, and popups are routed through a
    detached WebView that drops ad hops and turns file links into downloads.

- **v1.2.0 (versionCode 3)** — full v1.3.0 feature set in Pally's navy and coral design: rounded
  window frame, pill address bar, chip tabs, card menu, restyled settings / downloads / history /
  bookmarks / quick links / open windows screens.
- **v1.1.0 (versionCode 2)** — v1.3.0 sources ported to `com.pally.floatinginst`.
- **v1.0.0 (versionCode 1)** — first independent build.

## Features kept from v1.3.0

8 floating windows (cascade), up to 10 tabs per window with the «+» left of the title bar, an
address bar that takes a URL or search words, back / forward / reload / stop, one shared session and
cookie jar, `window.open` and `target=_blank` as a tab inside the same window, typing inside the
window without reloading, country lists / date and time pickers / file chooser inside the window,
desktop mode, the download manager (name, progress, pause / resume / cancel / retry, clear errors),
history and clearing it, settings, quick links, bookmarks, ad block, page translate, new window,
open windows, the date and menu fix, and the shrink button.

## Permissions

- `SYSTEM_ALERT_WINDOW` — draw the floating windows over other apps
- `INTERNET`, `ACCESS_NETWORK_STATE` — load pages
- `POST_NOTIFICATIONS` — the foreground service and download notifications
- `WRITE_EXTERNAL_STORAGE` (API 28 and below only) — save into the public Downloads folder
- `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`, `FOREGROUND_SERVICE_DATA_SYNC`
- `CAMERA`, `RECORD_AUDIO`, `ACCESS_FINE_LOCATION` — only prompted by a site that asks

package com.pally.floatinginst;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** Home: the hero, permission setup, address entry, quick links and the open-window list. */
public class MainActivity extends Activity {

    private TextView overlayStatus;
    private View btnOverlay;
    private EditText homeAddress;
    private LinearLayout listWindows;
    private TextView emptyWindows;
    private TextView windowsLabel;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Prefs.init(this);
        setContentView(buildUi());
        requestRuntimePermissions();
        handleExternalIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleExternalIntent(intent);
    }

    @Override
    protected void onResume() {
        super.onResume();
        boolean granted = Settings.canDrawOverlays(this);
        overlayStatus.setText(granted ? R.string.overlay_granted : R.string.overlay_needed);
        btnOverlay.setVisibility(granted ? View.GONE : View.VISIBLE);
        homeAddress.setText(Prefs.home(this));
        refreshWindowList();
    }

    private View buildUi() {
        int pad = UiKit.dp(this, 16);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(getColor(R.color.bg));

        ScrollView scroll = new ScrollView(this);
        scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(pad, pad, pad, UiKit.dp(this, 28));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // ---------------------------------------------------------------- hero
        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setBackgroundResource(R.drawable.bg_hero);
        hero.setElevation(UiKit.dp(this, 6));
        hero.setPadding(pad, UiKit.dp(this, 16), pad, UiKit.dp(this, 18));

        LinearLayout heroTop = new LinearLayout(this);
        heroTop.setOrientation(LinearLayout.HORIZONTAL);
        heroTop.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout mark = new LinearLayout(this);
        mark.setGravity(Gravity.CENTER);
        mark.setBackground(UiKit.round(this, 0x33FFFFFF, 12));
        ImageView markIcon = new ImageView(this);
        markIcon.setImageResource(R.drawable.ic_globe);
        markIcon.setColorFilter(Color.WHITE);
        mark.addView(markIcon, new LinearLayout.LayoutParams(UiKit.dp(this, 19), UiKit.dp(this, 19)));
        heroTop.addView(mark, new LinearLayout.LayoutParams(UiKit.dp(this, 36), UiKit.dp(this, 36)));

        LinearLayout heroTexts = new LinearLayout(this);
        heroTexts.setOrientation(LinearLayout.VERTICAL);
        TextView name = UiKit.text(this, getString(R.string.app_name), 21, Color.WHITE, true);
        TextView tag = UiKit.text(this, getString(R.string.tagline), 12, 0xD9FFFFFF, false);
        tag.setPadding(0, UiKit.dp(this, 3), 0, 0);
        heroTexts.addView(name);
        heroTexts.addView(tag);
        LinearLayout.LayoutParams htp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        htp.setMarginStart(UiKit.dp(this, 11));
        heroTop.addView(heroTexts, htp);

        heroTop.addView(UiKit.iconButton(this, R.drawable.ic_settings, 19, Color.WHITE,
                () -> startActivity(new Intent(this, SettingsActivity.class))));
        hero.addView(heroTop);
        content.addView(hero);

        // ------------------------------------------------- permission card
        LinearLayout permission = UiKit.card(this);
        permission.addView(UiKit.text(this, getString(R.string.overlay_title), 14,
                getColor(R.color.text), true));
        overlayStatus = UiKit.text(this, getString(R.string.overlay_needed), 12.5f,
                getColor(R.color.text_dim), false);
        overlayStatus.setPadding(0, UiKit.dp(this, 6), 0, 0);
        overlayStatus.setLineSpacing(UiKit.dp(this, 3), 1f);
        permission.addView(overlayStatus);

        btnOverlay = UiKit.button(this, getString(R.string.grant_overlay), true);
        btnOverlay.setOnClickListener(v -> {
            Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivity(i);
        });
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gp.setMargins(0, UiKit.dp(this, 12), 0, 0);
        permission.addView(btnOverlay, gp);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.setMargins(0, UiKit.dp(this, 14), 0, 0);
        content.addView(permission, plp);

        // -------------------------------------------------- address + open
        homeAddress = UiKit.input(this, getString(R.string.url_hint));
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ap.setMargins(0, UiKit.dp(this, 14), 0, 0);
        content.addView(homeAddress, ap);

        TextView open = UiKit.button(this, getString(R.string.open_window), true);
        open.setOnClickListener(v -> {
            openFloating(homeAddress.getText().toString());
            moveTaskToBack(true);
        });
        LinearLayout.LayoutParams op = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        op.setMargins(0, UiKit.dp(this, 10), 0, 0);
        content.addView(open, op);

        homeAddress.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_NULL) {
                openFloating(homeAddress.getText().toString());
                moveTaskToBack(true);
                return true;
            }
            return false;
        });

        // ------------------------------------------------------ quick links
        content.add.View();
        return root;
    }
}

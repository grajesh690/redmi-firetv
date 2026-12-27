package local.cleanhome;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class MainActivity extends Activity {
    private static final int COLUMNS = 5, TILE_W = 160, TILE_H = 90, GAP = 16, SIDE = 48;
    private static final String AMAZON_LAUNCHER = "com.amazon.tv.launcher";

    private static final List<String> DEFAULT_ORDER = Arrays.asList(
            "com.netflix.ninja", "com.amazon.firebat", "in.startv.hotstar", "com.amazon.firetv.youtube",
            "com.suntv.sunnxt", "com.zee5.amazon", "com.jio.media.stb.ondemand", "tv.airtel.xstream.tvapp",
            "com.apple.airplay.amazon.airplay", "com.amazon.venezia", "com.amazon.cloud9");
    /** Built-in apps worth showing; every other built-in app stays out of the way. */
    private static final Set<String> SYSTEM_APPS = new HashSet<>(Arrays.asList(
            "com.amazon.firebat", "com.amazon.firetv.youtube", "com.apple.airplay.amazon.airplay",
            "com.amazon.venezia", "com.amazon.cloud9"));

    private SharedPreferences prefs;
    private PackageManager pm;
    private ScrollView scroll;
    private GridLayout grid, controls;
    private List<String> shown = new ArrayList<>();

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("home", MODE_PRIVATE);
        pm = getPackageManager();

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(SIDE), dp(36), dp(SIDE), dp(40));
        page.setClipChildren(false);
        page.setClipToPadding(false);
        page.addView(clock("h:mm", "HH:mm", 54, Typeface.create("sans-serif-light", Typeface.NORMAL), 1f));
        page.addView(clock("EEEE, d MMMM", "EEEE, d MMMM", 16, Typeface.DEFAULT, 0.7f));
        grid = grid(dp(28));
        controls = grid(dp(14));
        page.addView(grid);
        page.addView(controls);

        scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setClipChildren(false);
        scroll.setClipToPadding(false);
        scroll.addView(page);
        GradientDrawable sky = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[] {0xFF2B3A5E, 0xFF1A2036, 0xFF0B0D15});
        getWindow().getDecorView().setBackground(sky);
        setContentView(scroll);
        buildControls();
    }

    @Override protected void onResume() {
        super.onResume();
        List<String> now = loadApps();
        if (!now.equals(shown)) showApps(now, null);
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        scroll.smoothScrollTo(0, 0);
        if (grid.getChildCount() > 0) grid.getChildAt(0).requestFocus();
    }

    /** A home screen has nothing to go back to. */
    @Override public void onBackPressed() { scroll.smoothScrollTo(0, 0); }

    // ---- Apps ----

    private Intent launchIntent(String pkg) {
        Intent i = pm.getLeanbackLaunchIntentForPackage(pkg);
        return i != null ? i : pm.getLaunchIntentForPackage(pkg);
    }

    private List<String> loadApps() {
        Set<String> found = new LinkedHashSet<>();
        for (String category : new String[] {Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER}) {
            for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(category), 0)) {
                ApplicationInfo a = r.activityInfo.applicationInfo;
                boolean system = (a.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
                if (!a.packageName.equals(getPackageName()) && (!system || SYSTEM_APPS.contains(a.packageName)))
                    found.add(a.packageName);
            }
        }
        found.remove("com.amazon.avod");   // Prime's internal player; firebat is the real Prime Video app
        found.removeAll(hidden());
        String saved = prefs.getString("order", null);
        List<String> order = saved == null ? DEFAULT_ORDER : Arrays.asList(saved.split(","));
        List<String> result = new ArrayList<>();
        for (String p : order) if (found.remove(p)) result.add(p);
        List<String> rest = new ArrayList<>(found);
        Collections.sort(rest);
        result.addAll(rest);
        return result;
    }

    private Set<String> hidden() { return new HashSet<>(prefs.getStringSet("hidden", new HashSet<String>())); }

    private void showApps(List<String> apps, String focus) {
        shown = apps;
        grid.removeAllViews();
        View target = null;
        for (final String pkg : apps) {
            View tile = appTile(pkg);
            if (tile == null) continue;
            grid.addView(tile);
            if (target == null || pkg.equals(focus)) target = tile;
        }
        if (target != null) target.requestFocus();
    }

    private View appTile(final String pkg) {
        final String name;
        Drawable banner = null, icon = null;
        try {
            ApplicationInfo info = pm.getApplicationInfo(pkg, 0);
            name = info.loadLabel(pm).toString();
            Intent i = launchIntent(pkg);
            if (i != null && i.getComponent() != null) banner = pm.getActivityBanner(i.getComponent());
            if (banner == null) banner = pm.getApplicationBanner(info);
            if (banner == null) icon = info.loadIcon(pm);
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
        View tile = tile(name, banner, icon, TILE_H);
        tile.setOnClickListener(v -> open(launchIntent(pkg), name));
        tile.setOnLongClickListener(v -> { appMenu(pkg, name); return true; });
        return tile;
    }

    private void appMenu(final String pkg, String name) {
        final List<String> labels = new ArrayList<>();
        final List<Runnable> actions = new ArrayList<>();
        final int at = shown.indexOf(pkg);
        if (at > 0) {
            labels.add("Move to front"); actions.add(() -> move(pkg, 0));
            labels.add("Move left"); actions.add(() -> move(pkg, at - 1));
        }
        if (at < shown.size() - 1) { labels.add("Move right"); actions.add(() -> move(pkg, at + 1)); }
        if (shown.size() > 1) { labels.add("Hide"); actions.add(() -> hide(pkg)); }
        if (!hidden().isEmpty()) {
            labels.add("Show hidden apps");
            actions.add(() -> { prefs.edit().remove("hidden").apply(); showApps(loadApps(), pkg); });
        }
        new AlertDialog.Builder(this).setTitle(name)
                .setItems(labels.toArray(new String[0]), (d, which) -> actions.get(which).run()).show();
    }

    private void move(String pkg, int to) {
        List<String> order = new ArrayList<>(shown);
        order.remove(pkg);
        order.add(to, pkg);
        prefs.edit().putString("order", TextUtils.join(",", order)).apply();
        showApps(order, pkg);
    }

    private void hide(String pkg) {
        Set<String> h = hidden();
        h.add(pkg);
        prefs.edit().putStringSet("hidden", h).apply();
        showApps(loadApps(), null);
    }

    // ---- Settings, Amazon home ----

    private void buildControls() {
        View settings = tile("Settings", null, getDrawable(R.drawable.ic_settings), 56);
        settings.setOnClickListener(v -> settingsMenu());
        controls.addView(settings);
        View amazon = tile("Fire TV home", null, getDrawable(R.drawable.ic_home), 56);
        amazon.setOnClickListener(v -> openAmazon(new Intent().setComponent(new ComponentName(AMAZON_LAUNCHER,
                AMAZON_LAUNCHER + ".ui.HomeActivity_vNext")), "Fire TV home"));
        controls.addView(amazon);
    }

    /** Fire OS keeps its settings list inside Amazon's home screen, so link to the pages it
     *  lets other apps open. Display, sound, inputs, preferences and account are restricted to Amazon apps. */
    private void settingsMenu() {
        final String[][] pages = {
                {"Network", "network.NetworkActivity"},
                {"Apps", "applications.ApplicationsActivity"},
                {"Remotes & Bluetooth", "controllers_bluetooth_devices.ControllersAndBluetoothActivity"},
                {"Device & Software", "device.DeviceActivity"},
                {"All settings (display, sound, inputs\u2026)", null}};
        String[] labels = new String[pages.length];
        for (int i = 0; i < pages.length; i++) labels[i] = pages[i][0];
        new AlertDialog.Builder(this).setTitle("Settings").setItems(labels, (d, which) -> {
            String page = pages[which][1];
            if (page == null) openAmazon(new Intent(Settings.ACTION_SETTINGS), "Settings");
            else open(new Intent().setComponent(new ComponentName("com.amazon.tv.settings.v2",
                    "com.amazon.tv.settings.v2.tv." + page)), labels[which]);
        }).show();
    }

    /** Opens something that lives in Amazon's home screen without being sent straight back. */
    private void openAmazon(Intent i, String name) {
        HomeService.allowAmazonUntil = SystemClock.elapsedRealtime() + 6000;
        open(i, name);
    }

    private void open(Intent i, String name) {
        try {
            startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (RuntimeException e) {   // missing, disabled or not allowed
            Toast.makeText(this, "Couldn't open " + name, Toast.LENGTH_LONG).show();
        }
    }

    // ---- Views ----

    private View tile(String name, Drawable banner, Drawable icon, int height) {
        final LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setFocusable(true);
        box.setClickable(true);
        box.setClipChildren(false);
        box.setContentDescription(name);
        box.setDefaultFocusHighlightEnabled(false);

        final FrameLayout card = new FrameLayout(this);
        card.setBackgroundColor(0xFF39415A);
        card.setOutlineProvider(new Rounded(dp(10)));
        card.setClipToOutline(true);
        ImageView image = new ImageView(this);
        if (banner != null) {
            image.setImageDrawable(banner);
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            card.addView(image, new FrameLayout.LayoutParams(-1, -1));
        } else {
            image.setImageDrawable(icon);
            int s = dp(height > 60 ? 52 : 26);
            card.addView(image, new FrameLayout.LayoutParams(s, s, Gravity.CENTER));
        }
        box.addView(card, new LinearLayout.LayoutParams(dp(TILE_W), dp(height)));

        final TextView label = new TextView(this);
        label.setText(name);
        label.setTextSize(13);
        label.setTextColor(Color.WHITE);
        label.setAlpha(0.6f);
        label.setSingleLine(true);
        label.setEllipsize(TextUtils.TruncateAt.END);
        label.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(TILE_W), ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(9);
        box.addView(label, lp);

        box.setOnFocusChangeListener((v, focused) -> {
            card.animate().scaleX(focused ? 1.1f : 1f).scaleY(focused ? 1.1f : 1f)
                    .translationZ(focused ? dp(14) : 0).setDuration(160).start();
            if (banner == null) card.setBackgroundColor(focused ? 0xFF6B7AA6 : 0xFF39415A);
            label.animate().alpha(focused ? 1f : 0.6f).translationY(focused ? dp(3) : 0).setDuration(160).start();
        });

        GridLayout.LayoutParams gp = new GridLayout.LayoutParams();
        gp.width = dp(TILE_W);
        gp.setMargins(0, 0, dp(GAP), dp(18));
        box.setLayoutParams(gp);
        return box;
    }

    private GridLayout grid(int top) {
        GridLayout g = new GridLayout(this);
        g.setColumnCount(COLUMNS);
        g.setClipChildren(false);
        g.setClipToPadding(false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = top;
        lp.rightMargin = -dp(GAP);
        g.setLayoutParams(lp);
        return g;
    }

    private TextClock clock(String f12, String f24, int size, Typeface face, float alpha) {
        TextClock c = new TextClock(this);
        c.setFormat12Hour(f12);
        c.setFormat24Hour(f24);
        c.setTextSize(size);
        c.setTypeface(face);
        c.setTextColor(Color.WHITE);
        c.setAlpha(alpha);
        c.setIncludeFontPadding(false);
        return c;
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    /** Named, static class: the SDK's d8 fails on anonymous classes compiled by Java 21. */
    private static final class Rounded extends ViewOutlineProvider {
        private final int radius;
        Rounded(int radius) { this.radius = radius; }
        @Override public void getOutline(View v, Outline o) {
            o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), radius);
        }
    }
}

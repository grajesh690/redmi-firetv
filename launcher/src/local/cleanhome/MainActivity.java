package local.cleanhome;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.GridLayout;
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
    private static final int COLUMNS = 5, TILE_W = 160, TILE_H = 90, GAP = 16, SIDE = 48, EDGE = Card.RING_SPACE;
    /** Its banner is only small text, so show the icon and name instead, like the Appstore. */
    private static final String AIRPLAY = "com.apple.airplay.amazon.airplay";
    private static final String AMAZON_LAUNCHER = "com.amazon.tv.launcher";

    private static final List<String> DEFAULT_ORDER = Arrays.asList(
            "com.netflix.ninja", "com.amazon.firebat", "in.startv.hotstar", "com.amazon.firetv.youtube",
            "com.suntv.sunnxt", "com.zee5.amazon", "com.jio.media.stb.ondemand", "tv.airtel.xstream.tvapp",
            "com.apple.airplay.amazon.airplay", "com.amazon.venezia", "com.amazon.cloud9");
    /** Built-in apps worth showing; every other built-in app stays out of the way. */
    private static final Set<String> SYSTEM_APPS = new HashSet<>(Arrays.asList(
            "com.amazon.firebat", "com.amazon.firetv.youtube", "com.apple.airplay.amazon.airplay",
            "com.amazon.venezia", "com.amazon.cloud9"));

    /** Read by HomeService, which runs on the same thread. */
    static boolean inFront;

    private SharedPreferences prefs;
    private PackageManager pm;
    private ScrollView scroll;
    private GridLayout grid;
    private Panel panel;
    private List<String> shown = new ArrayList<>();

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("home", MODE_PRIVATE);
        pm = getPackageManager();

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(SIDE - EDGE), dp(36), dp(SIDE - EDGE), dp(40));
        page.setClipChildren(false);
        page.setClipToPadding(false);
        page.addView(header());
        grid = new GridLayout(this);
        grid.setColumnCount(COLUMNS);
        grid.setClipChildren(false);
        grid.setClipToPadding(false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(28 - EDGE);
        lp.rightMargin = -dp(GAP - 2 * EDGE);
        page.addView(grid, lp);

        scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setClipChildren(false);
        scroll.setClipToPadding(false);
        scroll.addView(page);
        getWindow().getDecorView().setBackground(sky());
        setContentView(scroll);
    }

    @Override protected void onResume() {
        super.onResume();
        List<String> now = loadApps();
        if (!now.equals(shown)) showApps(now, null);
        inFront = true;
        HomeService.arrived();
    }

    @Override protected void onPause() {
        inFront = false;
        super.onPause();
    }

    @Override protected void onStop() {
        if (panel != null) panel.dismiss();
        super.onStop();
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
            if (pkg.equals(AIRPLAY)) banner = null;
            if (banner == null) icon = info.loadIcon(pm);
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
        View tile = tile(name, banner, icon);
        tile.setOnClickListener(v -> open(launchIntent(pkg), name));
        tile.setOnLongClickListener(v -> { appMenu(pkg, name); return true; });
        return tile;
    }

    private void appMenu(final String pkg, String name) {
        final int at = shown.indexOf(pkg);
        Panel p = panel(name);
        if (at > 0) {
            p.add("Move to front", 0, () -> move(pkg, 0));
            p.add("Move left", 0, () -> move(pkg, at - 1));
        }
        if (at < shown.size() - 1) p.add("Move right", 0, () -> move(pkg, at + 1));
        if (shown.size() > 1) p.add("Hide", 0, () -> hide(pkg));
        if (!hidden().isEmpty()) p.add("Show hidden apps", 0, () -> {
            prefs.edit().remove("hidden").apply();
            showApps(loadApps(), pkg);
        });
        p.show();
    }

    private Panel panel(String title) {
        if (panel != null) panel.dismiss();
        return panel = new Panel(this, title);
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

    /** The clock on the left, Settings and Fire TV home on the right. */
    private View header() {
        LinearLayout time = new LinearLayout(this);
        time.setOrientation(LinearLayout.VERTICAL);
        time.addView(clock("h:mm", "HH:mm", 54, Typeface.create("sans-serif-light", Typeface.NORMAL), 1f));
        time.addView(clock("EEEE, d MMMM", "EEEE, d MMMM", 16, Typeface.DEFAULT, 0.7f));

        LinearLayout row = new LinearLayout(this);
        row.setPadding(dp(EDGE), 0, dp(EDGE), 0);
        row.addView(time, new LinearLayout.LayoutParams(0, -2, 1));
        row.addView(chip("Settings", R.drawable.ic_settings, this::settingsMenu));
        row.addView(chip("Fire TV", R.drawable.ic_home, () -> openAmazon(new Intent().setComponent(
                new ComponentName(AMAZON_LAUNCHER, AMAZON_LAUNCHER + ".ui.HomeActivity_vNext")), "Fire TV home")));
        return row;
    }

    private View chip(String name, int icon, Runnable action) {
        final TextView c = new TextView(this);
        c.setText(name);
        c.setTextSize(14);
        c.setTextColor(Color.WHITE);
        c.setGravity(Gravity.CENTER_VERTICAL);
        c.setPadding(dp(14), 0, dp(16), 0);
        c.setFocusable(true);
        c.setClickable(true);
        c.setDefaultFocusHighlightEnabled(false);
        Drawable d = getDrawable(icon);
        d.setBounds(0, 0, dp(18), dp(18));
        c.setCompoundDrawablesRelative(d, null, null, null);
        c.setCompoundDrawablePadding(dp(8));
        final GradientDrawable back = new GradientDrawable();
        back.setCornerRadius(dp(18));
        back.setColor(0xFF39415A);
        c.setBackground(back);
        c.setOnFocusChangeListener((v, focused) -> {
            back.setColor(focused ? Color.WHITE : 0xFF39415A);
            c.setTextColor(focused ? 0xFF171D31 : Color.WHITE);
            c.setCompoundDrawableTintList(ColorStateList.valueOf(focused ? 0xFF171D31 : Color.WHITE));
        });
        c.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, dp(36));
        lp.leftMargin = dp(10);
        c.setLayoutParams(lp);
        return c;
    }

    /** Fire OS keeps its settings list inside Amazon's home screen, so link to the pages it
     *  lets other apps open. Display, sound, inputs, preferences and account are restricted to Amazon apps. */
    private void settingsMenu() {
        Panel p = panel("Settings");
        addPage(p, "Network", R.drawable.ic_network, "network.NetworkActivity");
        addPage(p, "Apps", R.drawable.ic_apps, "applications.ApplicationsActivity");
        addPage(p, "Remotes & Bluetooth", R.drawable.ic_bluetooth,
                "controllers_bluetooth_devices.ControllersAndBluetoothActivity");
        addPage(p, "Device & Software", R.drawable.ic_tv, "device.DeviceActivity");
        p.add("Display, sound, inputs\u2026", R.drawable.ic_more,
                () -> openAmazon(new Intent(Settings.ACTION_SETTINGS), "Settings"));
        p.show();
    }

    private void addPage(Panel p, String label, int icon, String page) {
        p.add(label, icon, () -> open(new Intent().setComponent(new ComponentName("com.amazon.tv.settings.v2",
                "com.amazon.tv.settings.v2.tv." + page)), label));
    }

    /** Opens something that lives in Amazon's home screen without being sent straight back. */
    private void openAmazon(Intent i, String name) {
        HomeService.allowAmazon(6000);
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

    /** The background, also used by HomeService's cover so the two blend. */
    static Drawable sky() {
        return new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[] {0xFF2B3A5E, 0xFF1A2036, 0xFF0B0D15});
    }

    private View tile(String name, Drawable banner, Drawable icon) {
        final LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setFocusable(true);
        box.setClickable(true);
        box.setClipChildren(false);
        box.setContentDescription(name);
        box.setDefaultFocusHighlightEnabled(false);

        final int width = dp(TILE_W + 2 * EDGE);
        final Card card = new Card(this, name, banner, icon, TILE_W, TILE_H);
        box.addView(card, new LinearLayout.LayoutParams(width, dp(TILE_H + 2 * EDGE)));

        // Only the selected app shows its name. Without a banner the card already has it.
        final TextView label = new TextView(this);
        if (banner != null) label.setText(name);
        label.setTextSize(13);
        label.setTextColor(Color.WHITE);
        label.setSingleLine(true);
        label.setEllipsize(TextUtils.TruncateAt.END);
        label.setGravity(Gravity.CENTER);
        label.setVisibility(View.INVISIBLE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(width, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(6);
        box.addView(label, lp);

        box.setOnFocusChangeListener((v, focused) -> {
            card.select(focused);
            card.animate().scaleX(focused ? 1.06f : 1f).scaleY(focused ? 1.06f : 1f).setDuration(140).start();
            label.setVisibility(focused ? View.VISIBLE : View.INVISIBLE);
        });

        GridLayout.LayoutParams gp = new GridLayout.LayoutParams();
        gp.width = width;
        gp.setMargins(0, 0, dp(GAP - 2 * EDGE), dp(10));
        box.setLayoutParams(gp);
        return box;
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
}

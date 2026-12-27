package local.cleanhome;

import android.app.Activity;
import android.app.Dialog;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** A menu at the right of the screen, in the same style as the home screen. Back closes it. */
final class Panel extends Dialog {
    private static final int TEXT = 0xFFD5D9E6, DARK = 0xFF171D31;
    private final LinearLayout list;
    private final float dp;

    Panel(Activity a, String title) {
        super(a, R.style.Panel);
        dp = a.getResources().getDisplayMetrics().density;
        list = new LinearLayout(a);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(px(20), px(40), px(48), px(27));   // the right side clears the TV's safe margin
        TextView t = new TextView(a);
        t.setText(title);
        t.setTextSize(24);
        t.setTextColor(Color.WHITE);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setPadding(px(16), 0, px(16), px(16));
        list.addView(t);
        ScrollView scroll = new ScrollView(a);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(list);
        setContentView(scroll);
        setCanceledOnTouchOutside(true);

        Window w = getWindow();
        w.setBackgroundDrawable(new ColorDrawable(0xFF232B44));
        w.setGravity(Gravity.END);
        w.setLayout(px(360), ViewGroup.LayoutParams.MATCH_PARENT);
        w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        w.setDimAmount(0.5f);
    }

    /** Adds a line; icon may be 0. Choosing it closes the panel and then runs the action. */
    void add(String label, int icon, Runnable action) {
        TextView row = new TextView(getContext());
        row.setText(label);
        row.setTextSize(17);
        row.setTextColor(TEXT);
        row.setSingleLine(true);
        row.setEllipsize(TextUtils.TruncateAt.END);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(px(16), 0, px(16), 0);
        row.setFocusable(true);
        row.setClickable(true);
        row.setDefaultFocusHighlightEnabled(false);
        if (icon != 0) {
            Drawable d = getContext().getDrawable(icon);
            d.setBounds(0, 0, px(20), px(20));
            row.setCompoundDrawablesRelative(d, null, null, null);
            row.setCompoundDrawablePadding(px(14));
            row.setCompoundDrawableTintList(ColorStateList.valueOf(TEXT));
        }
        GradientDrawable back = new GradientDrawable();
        back.setCornerRadius(px(10));
        back.setColor(Color.TRANSPARENT);
        row.setBackground(back);
        row.setOnFocusChangeListener((v, focused) -> {
            back.setColor(focused ? Color.WHITE : Color.TRANSPARENT);
            row.setTextColor(focused ? DARK : TEXT);
            row.setCompoundDrawableTintList(ColorStateList.valueOf(focused ? DARK : TEXT));
        });
        row.setOnClickListener(v -> { dismiss(); action.run(); });
        list.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, px(48)));
        if (list.getChildCount() == 2) row.requestFocus();
    }

    private int px(int v) { return Math.round(v * dp); }
}

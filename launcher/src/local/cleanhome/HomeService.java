package local.cleanhome;

import android.accessibilityservice.AccessibilityService;
import android.app.ActivityManager;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.Choreographer;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;

/**
 * Opens Clean Home whenever Amazon's home screen comes to the front.
 * A plain cover hides Amazon's screen while Clean Home loads.
 */
public class HomeService extends AccessibilityService {
    private static final String AMAZON_HOME = "com.amazon.tv.launcher.ui.HomeActivity_vNext";
    private static final long BOOT_WINDOW_MS = 3 * 60 * 1000;
    /** The cover always goes away by itself after this long, even if Clean Home never appears. */
    private static final long COVER_MAX_MS = 3000;
    /** Time for Clean Home's first frame to be drawn under the cover. */
    private static final long REVEAL_MS = 150;
    private static final long COVER_DRAW_MAX_MS = 100;
    private static final long RETRY_MS = 2000;

    /** Until this time, let Amazon's home screen open (the "Fire TV home" and "All settings" choices). */
    private static long allowAmazonUntil;
    private static HomeService running;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable open = this::openOnce;
    private final Runnable uncover = this::uncover;
    private final Runnable retry = this::retry;
    private View cover;
    /** Clean Home has been asked for and has not appeared yet. */
    private boolean pending;
    /** The cover is being drawn; open Clean Home next. */
    private boolean opening;

    // ---- Called by MainActivity, on the same thread ----

    static void allowAmazon(long ms) {
        allowAmazonUntil = SystemClock.elapsedRealtime() + ms;
        if (running != null) running.cancel();
    }

    /** Clean Home is in front: nothing left to retry, and the cover can go once it has drawn. */
    static void arrived() {
        HomeService s = running;
        if (s == null) return;
        s.pending = false;
        s.handler.removeCallbacks(s.retry);
        s.handler.removeCallbacks(s.uncover);
        s.handler.postDelayed(s.uncover, REVEAL_MS);
    }

    // ---- Service ----

    @Override protected void onServiceConnected() {
        running = this;
        addCover();
        // At boot Amazon's home is already showing, so no event will arrive for it.
        if (SystemClock.elapsedRealtime() < BOOT_WINDOW_MS && !MainActivity.inFront) replaceAmazonHome();
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e.getClassName() == null || !AMAZON_HOME.contentEquals(e.getClassName())) return;
        // Fire OS sends several events per open; a late one must not cover Clean Home again.
        if (MainActivity.inFront || SystemClock.elapsedRealtime() < allowAmazonUntil) return;
        replaceAmazonHome();
    }

    private void replaceAmazonHome() {
        if (pending) return;   // already on its way; retry() covers a failure
        pending = true;
        handler.postDelayed(retry, RETRY_MS);
        if (cover == null || !getSystemService(PowerManager.class).isInteractive()) {
            openCleanHome();
            return;
        }
        cover.setVisibility(View.VISIBLE);
        handler.removeCallbacks(uncover);
        handler.postDelayed(uncover, COVER_MAX_MS);
        // Opening Clean Home blocks this thread, so let the cover's frame go out first.
        opening = true;
        handler.postDelayed(open, COVER_DRAW_MAX_MS);   // in case no frame comes
        Choreographer.getInstance().postFrameCallback(t -> handler.post(open));
    }

    /** Runs when the cover has been drawn or the wait is over, whichever is first. */
    private void openOnce() {
        if (!opening) return;
        opening = false;
        openCleanHome();
    }

    private void openCleanHome() {
        // Android holds startActivity() back for 5 s after a Home press; moving our own task is immediate.
        for (ActivityManager.AppTask task : getSystemService(ActivityManager.class).getAppTasks()) {
            try {
                task.moveToFront();
                return;
            } catch (RuntimeException e) { /* task has gone: start it normally */ }
        }
        startActivity(new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION));
    }

    /** One more try if Clean Home did not appear. Not while asleep: it can't appear then. */
    private void retry() {
        if (pending && getSystemService(PowerManager.class).isInteractive()) openCleanHome();
        pending = false;
    }

    private void cancel() {
        pending = false;
        opening = false;
        handler.removeCallbacks(retry);
        uncover();
    }

    // ---- Cover ----

    /** The window stays ready but has no surface while hidden, so it costs nothing during video. */
    private void addCover() {
        if (cover != null) return;
        View v = new View(this);
        v.setBackground(MainActivity.sky());
        v.setVisibility(View.GONE);
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.OPAQUE);
        try {
            getSystemService(WindowManager.class).addView(v, lp);
            cover = v;
        } catch (RuntimeException e) { /* no cover: Clean Home still opens, as in version 1.0 */ }
    }

    private void uncover() {
        handler.removeCallbacks(uncover);
        if (cover != null) cover.setVisibility(View.GONE);
    }

    @Override public void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (cover != null) getSystemService(WindowManager.class).removeViewImmediate(cover);
        cover = null;
        if (running == this) running = null;
        super.onDestroy();
    }

    @Override public void onInterrupt() { }
}

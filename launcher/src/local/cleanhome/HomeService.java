package local.cleanhome;

import android.accessibilityservice.AccessibilityService;
import android.app.ActivityManager;
import android.content.Intent;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityEvent;

/**
 * Opens Clean Home whenever Amazon's home screen comes to the front.
 * It moves at once. Version 1.2 drew a cover first, and on the TV that delay let Amazon's screen show.
 */
public class HomeService extends AccessibilityService {
    private static final String AMAZON_HOME = "com.amazon.tv.launcher.ui.HomeActivity_vNext";
    private static final long BOOT_WINDOW_MS = 3 * 60 * 1000;

    /** Until this time, let Amazon's home screen open (the "Fire TV home" and "All settings" choices). */
    private static volatile long allowAmazonUntil;

    static void allowAmazon(long ms) {
        allowAmazonUntil = SystemClock.elapsedRealtime() + ms;
    }

    @Override protected void onServiceConnected() {
        // At boot Amazon's home is already showing, so no event will arrive for it.
        if (SystemClock.elapsedRealtime() < BOOT_WINDOW_MS) openCleanHome();
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e.getClassName() == null || !AMAZON_HOME.contentEquals(e.getClassName())) return;
        // Fire OS sends several events per open, so this is a time window rather than a one-off.
        if (SystemClock.elapsedRealtime() >= allowAmazonUntil) openCleanHome();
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

    @Override public void onInterrupt() { }
}

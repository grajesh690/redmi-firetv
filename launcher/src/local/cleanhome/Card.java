package local.cleanhome;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;

/**
 * One app picture with round corners, and a ring when selected. The corners are painted with the
 * picture itself instead of being clipped, so moving the selection only redraws two rings.
 */
final class Card extends View {
    /** Room around the picture for the ring, in dp. */
    static final int RING_SPACE = 6;
    private static final int GREY = 0xFF39415A, ICON = 40;

    private final float dp;
    private final RectF box = new RectF(), ringBox = new RectF();
    private final Paint back = new Paint(Paint.ANTI_ALIAS_FLAG), ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint picture = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final String name;
    private final Bitmap banner, icon;
    private boolean selected;

    /** Shows the banner, or the icon with the name under it when there is no banner. */
    Card(Context c, String name, Drawable banner, Drawable icon, int widthDp, int heightDp) {
        super(c);
        this.name = name;
        dp = getResources().getDisplayMetrics().density;
        this.banner = banner == null ? null : bitmap(banner, Math.round(widthDp * dp), Math.round(heightDp * dp));
        this.icon = icon == null ? null : bitmap(icon, Math.round(ICON * dp), Math.round(ICON * dp));
        back.setColor(GREY);
        ring.setColor(0xFFFFFFFF);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(2.5f * dp);
        text.setColor(0xFFFFFFFF);
        text.setTextSize(12 * getResources().getDisplayMetrics().scaledDensity);
        text.setTextAlign(Paint.Align.CENTER);
    }

    /** Uses an app's own picture as it is; anything else is drawn once at the size it is shown. */
    private static Bitmap bitmap(Drawable d, int w, int h) {
        if (d instanceof BitmapDrawable) {
            Bitmap b = ((BitmapDrawable) d).getBitmap();
            if (b != null && b.getWidth() > 0 && b.getHeight() > 0) return b;
        }
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        d.setBounds(0, 0, w, h);
        d.draw(new Canvas(b));
        return b;
    }

    void select(boolean on) {
        if (selected == on) return;
        selected = on;
        invalidate();
    }

    @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        float space = RING_SPACE * dp, half = ring.getStrokeWidth() / 2;
        box.set(space, space, w - space, h - space);
        ringBox.set(half, half, w - half, h - half);
        if (banner == null || box.isEmpty()) return;
        // Fill the card and crop what sticks out, as ImageView's CENTER_CROP does.
        float scale = Math.max(box.width() / banner.getWidth(), box.height() / banner.getHeight());
        Matrix m = new Matrix();
        m.setScale(scale, scale);
        m.postTranslate(box.centerX() - banner.getWidth() * scale / 2, box.centerY() - banner.getHeight() * scale / 2);
        BitmapShader shader = new BitmapShader(banner, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        shader.setLocalMatrix(m);
        picture.setShader(shader);
    }

    @Override protected void onDraw(Canvas c) {
        float r = 10 * dp;
        if (banner == null || banner.hasAlpha()) c.drawRoundRect(box, r, r, back);
        if (banner != null) {
            c.drawRoundRect(box, r, r, picture);
        } else {
            float size = ICON * dp, top = box.top + 12 * dp;
            if (icon != null) {
                RectF at = new RectF(box.centerX() - size / 2, top, box.centerX() + size / 2, top + size);
                c.drawBitmap(icon, null, at, picture);
            }
            CharSequence label = TextUtils.ellipsize(name, text, box.width() - 16 * dp, TextUtils.TruncateAt.END);
            c.drawText(label, 0, label.length(), box.centerX(), top + size + 18 * dp, text);
        }
        if (selected) c.drawRoundRect(ringBox, r + RING_SPACE * dp - ring.getStrokeWidth() / 2,
                r + RING_SPACE * dp - ring.getStrokeWidth() / 2, ring);
    }

    @Override public boolean hasOverlappingRendering() { return false; }
}

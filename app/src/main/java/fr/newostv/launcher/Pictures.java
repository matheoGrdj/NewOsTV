package fr.newostv.launcher;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;

import java.io.IOException;
import java.io.InputStream;

/** Lecture et mise au format télé des images. */
final class Pictures {
    interface Source {
        InputStream open() throws IOException;
    }

    private static final Paint SMOOTH = new Paint(Paint.FILTER_BITMAP_FLAG);

    private Pictures() {}

    /** Lit l'image sans jamais charger beaucoup plus de pixels que nécessaire. Null si illisible. */
    static Bitmap decode(Source source, int w, int h, Bitmap.Config config) throws IOException {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        try (InputStream in = source.open()) {
            BitmapFactory.decodeStream(in, null, o);
        }
        if (o.outWidth <= 0 || o.outHeight <= 0) return null;
        o.inJustDecodeBounds = false;
        o.inPreferredConfig = config;
        o.inSampleSize = 1;
        while (o.outWidth / (o.inSampleSize * 2) >= w && o.outHeight / (o.inSampleSize * 2) >= h) o.inSampleSize *= 2;
        try (InputStream in = source.open()) {
            return BitmapFactory.decodeStream(in, null, o);
        }
    }

    /** Remplit le cadre en coupant ce qui dépasse, centré. */
    static Bitmap cover(Bitmap src, int w, int h, Bitmap.Config config) {
        Bitmap out = Bitmap.createBitmap(w, h, config);
        drawScaled(new Canvas(out), src, w, h, Math.max(w / (float) src.getWidth(), h / (float) src.getHeight()));
        return out;
    }

    /**
     * Met une photo au format de la télé. Une photo en hauteur reste entière,
     * sur un fond flou tiré d'elle-même : la couper au milieu enlèverait souvent les visages.
     */
    static Bitmap forTv(Bitmap src, int w, int h) {
        if (src.getWidth() >= src.getHeight() * 1.2f) return cover(src, w, h, Bitmap.Config.ARGB_8888);
        Bitmap tiny = cover(src, 24, 14, Bitmap.Config.ARGB_8888);
        Bitmap small = cover(tiny, 192, 108, Bitmap.Config.ARGB_8888);
        Bitmap out = cover(small, w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        canvas.drawColor(0x59000000);
        drawScaled(canvas, src, w, h, Math.min(w / (float) src.getWidth(), h / (float) src.getHeight()));
        return out;
    }

    /** Assombrit le haut et le bas, une fois pour toutes, pour que l'heure et le dock restent lisibles. */
    static void shade(Bitmap picture) {
        int w = picture.getWidth();
        int h = picture.getHeight();
        Canvas canvas = new Canvas(picture);
        Paint p = new Paint(Paint.DITHER_FLAG);
        p.setShader(new LinearGradient(0, 0, 0, h * .45f, 0x8C000000, 0, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h * .45f, p);
        p.setShader(new LinearGradient(0, h * .65f, 0, h, 0, 0xA6000000, Shader.TileMode.CLAMP));
        canvas.drawRect(0, h * .65f, w, h, p);
    }

    private static void drawScaled(Canvas canvas, Bitmap src, int w, int h, float scale) {
        float sw = src.getWidth() * scale;
        float sh = src.getHeight() * scale;
        canvas.drawBitmap(src, null, new RectF((w - sw) / 2, (h - sh) / 2, (w + sw) / 2, (h + sh) / 2), SMOOTH);
    }
}

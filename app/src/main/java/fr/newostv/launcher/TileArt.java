package fr.newostv.launcher;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.text.TextPaint;
import android.text.TextUtils;

/**
 * Dessine chaque tuile une seule fois, à sa taille finale et coins déjà arrondis :
 * à l'écran il ne reste qu'une petite image à afficher, sans calcul.
 */
final class TileArt {
    private TileArt() {}

    static Bitmap draw(Context context, Drawable banner, Drawable icon, String label) {
        Resources res = context.getResources();
        int w = res.getDimensionPixelSize(R.dimen.tuile_l);
        int h = res.getDimensionPixelSize(R.dimen.tuile_h);
        float dp = res.getDisplayMetrics().density;

        Bitmap flat = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(flat);
        canvas.drawColor(context.getColor(R.color.nuit_claire));
        if (banner != null) {
            drawBanner(canvas, banner, w, h);
        } else {
            drawIconAndName(context, canvas, icon, label, w, h, dp);
        }

        Bitmap rounded = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setShader(new BitmapShader(flat, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        float r = res.getDimension(R.dimen.tuile_rayon);
        new Canvas(rounded).drawRoundRect(0, 0, w, h, r, r, paint);
        flat.recycle();
        return rounded;
    }

    /** Bannière entière sur la largeur ; le haut et le bas prolongent sa couleur de bord. */
    private static void drawBanner(Canvas canvas, Drawable banner, int w, int h) {
        int iw = Math.max(1, banner.getIntrinsicWidth());
        int ih = Math.max(1, banner.getIntrinsicHeight());
        int bh = Math.min(h, Math.round(w * (ih / (float) iw)));
        Bitmap art = Bitmap.createBitmap(w, bh, Bitmap.Config.ARGB_8888);
        banner.setBounds(0, 0, w, bh);
        banner.draw(new Canvas(art));
        int top = (h - bh) / 2;
        Paint edge = new Paint();
        edge.setColor(art.getPixel(w / 2, 1));
        canvas.drawRect(0, 0, w, top + 1, edge);
        edge.setColor(art.getPixel(w / 2, bh - 2));
        canvas.drawRect(0, top + bh - 1, w, h, edge);
        canvas.drawBitmap(art, 0, top, null);
        art.recycle();
    }

    private static void drawIconAndName(Context context, Canvas canvas, Drawable icon, String label,
                                        int w, int h, float dp) {
        TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        text.setColor(context.getColor(R.color.blanc));
        text.setTextSize(14 * dp);
        text.setTextAlign(Paint.Align.CENTER);
        text.setTypeface(context.getResources().getFont(R.font.outfit_bold));
        String name = TextUtils.ellipsize(label, text, w - 12 * dp, TextUtils.TruncateAt.END).toString();
        if (icon == null) {
            canvas.drawText(name, w / 2f, h / 2f + 5 * dp, text);
            return;
        }
        int size = Math.round(36 * dp);
        int left = (w - size) / 2;
        int top = Math.round(11 * dp);
        icon.setBounds(left, top, left + size, top + size);
        icon.draw(canvas);
        canvas.drawText(name, w / 2f, h - 12 * dp, text);
    }
}

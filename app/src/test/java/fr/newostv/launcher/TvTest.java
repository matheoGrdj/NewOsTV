package fr.newostv.launcher;

import static org.junit.Assert.assertEquals;
import static org.robolectric.Shadows.shadowOf;

import android.content.ComponentName;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ActivityInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.BitmapDrawable;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import org.junit.Before;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowInstrumentation;
import org.robolectric.shadows.ShadowPackageManager;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;

/** L'accueil piloté comme à la télécommande, sur un écran de télé sous Android 11. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 30, qualifiers = "fr-w960dp-h540dp-land-television-xhdpi")
public abstract class TvTest {
    HomeActivity activity;

    @Before public void installApps() {
        java.util.Locale.setDefault(java.util.Locale.FRANCE);
        ShadowInstrumentation.getInstrumentation().setInTouchMode(false); // une télé n'est pas tactile
        app("com.google.android.youtube.tv", "YouTube", 0xFFD80F12, true);
        app("com.disney.disneyplus", "Disney+", 0xFF0C2F8F, true);
        app("com.amazon.amazonvideo.livingroom", "Prime Video", 0xFF0A62CC, true);
        app("tv.canal", "CANAL+", 0xFF33363C, true);
        app("com.netflix.ninja", "Netflix", 0xFF8C0B14, true);
        app("com.spotify.tv.android", "Spotify", 0xFF1ED760, true);
        app("tv.deezer", "Deezer", 0xFF7A22D3, false);
        app("tv.tf1", "TF1+", 0xFF1B22D8, true);
        app("tv.m6", "M6+", 0xFF4A4D55, false);
        app("tv.twitch", "Twitch", 0xFF6A34D4, true);
    }

    // --- Outils --------------------------------------------------------------

    void start() {
        activity = Robolectric.buildActivity(HomeActivity.class).setup().get();
        idle();
    }

    void idle() {
        for (int i = 0; i < 12; i++) {
            shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(60));
            try { Thread.sleep(15); } catch (InterruptedException e) { throw new RuntimeException(e); }
        }
    }

    void key(int code) {
        View root = activity.getWindow().getDecorView();
        for (int action : new int[]{KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP}) {
            KeyEvent e = new KeyEvent(action, code);
            if (root.dispatchKeyEvent(e) || action == KeyEvent.ACTION_UP) continue;
            // Sur un vrai appareil, c'est la fenêtre qui déplace la sélection avec les flèches.
            int d = code == KeyEvent.KEYCODE_DPAD_LEFT ? View.FOCUS_LEFT : code == KeyEvent.KEYCODE_DPAD_RIGHT ? View.FOCUS_RIGHT
                    : code == KeyEvent.KEYCODE_DPAD_UP ? View.FOCUS_UP : code == KeyEvent.KEYCODE_DPAD_DOWN ? View.FOCUS_DOWN : 0;
            View next = d == 0 || focusedView() == null ? null : focusedView().focusSearch(d);
            if (next != null) next.requestFocus(d);
        }
        idle();
    }

    View focusedView() {
        return activity.getWindow().getDecorView().findFocus();
    }

    String focused() {
        return focusedView() == null ? "rien" : name(focusedView());
    }

    static String name(View v) {
        if (v instanceof TextView) return ((TextView) v).getText().toString();
        if (v.findViewById(R.id.nom) != null) return ((TextView) v.findViewById(R.id.nom)).getText().toString();
        return String.valueOf(v.getContentDescription());
    }

    List<String> dock() {
        List<String> out = new ArrayList<>();
        for (AppEntry e : activity.dockApps()) out.add(e.label);
        ViewGroup dock = activity.findViewById(R.id.dock);
        assertEquals(out.size(), dock.getChildCount());
        for (int i = 0; i < out.size(); i++) assertEquals(out.get(i), name(dock.getChildAt(i)));
        return out;
    }

    void shot(String file) throws Exception {
        View v = activity.getWindow().getDecorView();
        Bitmap b = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(b));
        File dir = new File("build/captures");
        dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(dir, file + ".png"))) {
            b.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }

    static void app(String pkg, String label, int color, boolean banner) {
        ShadowPackageManager pm = shadowOf(RuntimeEnvironment.getApplication().getPackageManager());
        ComponentName c = new ComponentName(pkg, pkg + ".Main");
        ActivityInfo info = pm.addActivityIfNotPresent(c);
        info.nonLocalizedLabel = label;
        info.applicationInfo.nonLocalizedLabel = label;
        if (banner) info.banner = 1;
        pm.addOrUpdateActivity(info);
        IntentFilter f = new IntentFilter(Intent.ACTION_MAIN);
        f.addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
        pm.addIntentFilterForActivity(c, f);
        BitmapDrawable d = new BitmapDrawable(RuntimeEnvironment.getApplication().getResources(), art(label, color, banner));
        if (banner) pm.addDrawableResolution(pkg, 1, d); else pm.addActivityIcon(c, d);
    }

    static Bitmap art(String label, int color, boolean banner) {
        Bitmap b = Bitmap.createBitmap(banner ? 320 : 96, banner ? 180 : 96, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawColor(color);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.WHITE);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(48);
        c.drawText(banner ? label : label.substring(0, 1), b.getWidth() / 2f, b.getHeight() / 2f + 16, p);
        return b;
    }
}

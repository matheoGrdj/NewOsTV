package fr.newostv.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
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
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import org.junit.Before;
import org.junit.Test;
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
import java.util.Arrays;
import java.util.List;

/** L'accueil piloté comme à la télécommande, sur un écran de télé sous Android 11. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 30, qualifiers = "fr-w960dp-h540dp-land-television-xhdpi")
public class HomeActivityTest {
    private HomeActivity activity;

    @Before public void installApps() {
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

    @Test public void first_start_shows_the_requested_dock() throws Exception {
        start();
        assertEquals(Arrays.asList("YouTube", "Disney+", "Prime Video", "CANAL+", "Netflix", "Spotify", "Deezer"), dock());
        assertEquals("YouTube", focused());
        shot("accueil");
        key(KeyEvent.KEYCODE_DPAD_RIGHT);
        assertEquals("Disney+", focused());
        key(KeyEvent.KEYCODE_DPAD_CENTER);
        assertEquals("com.disney.disneyplus", shadowOf(activity).getNextStartedActivity().getComponent().getPackageName());
    }

    @Test public void every_button_is_reachable_with_the_arrows() {
        start();
        key(KeyEvent.KEYCODE_DPAD_UP);
        List<String> seen = new ArrayList<>();
        for (int i = 0; i < 4; i++) key(KeyEvent.KEYCODE_DPAD_LEFT);
        for (int i = 0; i < 3; i++) { seen.add(focused()); key(KeyEvent.KEYCODE_DPAD_RIGHT); }
        assertEquals(Arrays.asList("Mes applis", "HDMI", "Réglages"), seen);
        key(KeyEvent.KEYCODE_DPAD_DOWN);
        assertTrue(dock().contains(focused()));
        // Au bout du dock, on y reste.
        for (int i = 0; i < 9; i++) key(KeyEvent.KEYCODE_DPAD_RIGHT);
        assertEquals("Deezer", focused());
        for (int i = 0; i < 9; i++) key(KeyEvent.KEYCODE_DPAD_LEFT);
        assertEquals("YouTube", focused());
    }

    @Test public void settings_panel_opens_the_right_page_and_back_closes_it() throws Exception {
        start();
        activity.findViewById(R.id.b_reglages).requestFocus();
        key(KeyEvent.KEYCODE_DPAD_CENTER);
        shot("reglages");
        key(KeyEvent.KEYCODE_DPAD_CENTER);
        assertEquals(Settings.ACTION_WIFI_SETTINGS, shadowOf(activity).getNextStartedActivity().getAction());
        // La sélection ne doit jamais s'échapper vers l'accueil derrière le panneau.
        for (int i = 0; i < 9; i++) key(KeyEvent.KEYCODE_DPAD_DOWN);
        for (int i = 0; i < 3; i++) key(KeyEvent.KEYCODE_DPAD_LEFT);
        assertFalse(dock().contains(focused()));
        key(KeyEvent.KEYCODE_BACK);
        assertNull(activity.findViewById(R.id.lignes));
        assertEquals("Réglages", focused());
        key(KeyEvent.KEYCODE_BACK);
        assertFalse(activity.isFinishing());
    }

    @Test public void hdmi_panel_explains_itself_when_there_is_no_input() throws Exception {
        start();
        activity.findViewById(R.id.b_hdmi).performClick();
        idle();
        assertEquals("Fermer", focused());
        shot("hdmi");
    }

    @Test public void apps_can_be_moved_removed_and_added_and_it_is_remembered() throws Exception {
        start();
        for (int i = 0; i < 3; i++) key(KeyEvent.KEYCODE_DPAD_RIGHT);
        focusedView().performLongClick();
        idle();
        assertEquals("CANAL+", focused());
        shot("mes_applis");
        key(KeyEvent.KEYCODE_DPAD_LEFT);
        key(KeyEvent.KEYCODE_DPAD_LEFT);
        assertEquals("CANAL+", focused());
        assertEquals("CANAL+", dock().get(1));
        key(KeyEvent.KEYCODE_BACK); // pose l'appli, sans quitter l'écran
        assertNotNull(activity.findViewById(R.id.b_termine));
        assertEquals("CANAL+", focused());

        key(KeyEvent.KEYCODE_DPAD_CENTER);
        activity.findViewById(R.id.b_retirer).performClick();
        idle();
        assertFalse(dock().contains("CANAL+"));

        ViewGroup others = activity.findViewById(R.id.grille_ajout);
        for (int i = 0; i < others.getChildCount(); i++) {
            if ("TF1+".contentEquals(name(others.getChildAt(i)))) { others.getChildAt(i).performClick(); break; }
        }
        idle();
        assertEquals("TF1+", focused());
        key(KeyEvent.KEYCODE_DPAD_LEFT);
        key(KeyEvent.KEYCODE_DPAD_CENTER);
        activity.findViewById(R.id.b_termine).performClick();
        idle();
        List<String> expected = Arrays.asList("YouTube", "Disney+", "Prime Video", "Netflix", "Spotify", "TF1+", "Deezer");
        assertEquals(expected, dock());

        activity.finish();
        start();
        assertEquals(expected, dock());
    }

    @Test public void eight_apps_or_more_scroll() throws Exception {
        start();
        for (String p : Arrays.asList("tv.tf1", "tv.m6", "tv.twitch")) activity.add(p);
        idle();
        for (int i = 0; i < 9; i++) key(KeyEvent.KEYCODE_DPAD_RIGHT);
        assertEquals("Twitch", focused());
        shot("dock_long");
        activity.openMyApps();
        idle();
        shot("mes_applis_long");
        // « Accueil » alors qu'un écran est ouvert : retour au dock.
        activity.onNewIntent(new Intent(Intent.ACTION_MAIN));
        idle();
        assertNull(activity.findViewById(R.id.b_termine));
    }

    @Test public void an_uninstalled_app_leaves_the_dock() {
        start();
        shadowOf(activity.getPackageManager()).deletePackage("com.netflix.ninja");
        activity.sendBroadcast(new Intent(Intent.ACTION_PACKAGE_REMOVED, android.net.Uri.parse("package:com.netflix.ninja")));
        idle();
        assertFalse(dock().contains("Netflix"));
        assertEquals(6, dock().size());
    }

    // --- Outils --------------------------------------------------------------

    private void start() {
        activity = Robolectric.buildActivity(HomeActivity.class).setup().get();
        idle();
    }

    private void idle() {
        for (int i = 0; i < 12; i++) {
            shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(60));
            try { Thread.sleep(15); } catch (InterruptedException e) { throw new RuntimeException(e); }
        }
    }

    private void key(int code) {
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

    private View focusedView() {
        return activity.getWindow().getDecorView().findFocus();
    }

    private String focused() {
        return focusedView() == null ? "rien" : name(focusedView());
    }

    private static String name(View v) {
        if (v instanceof TextView) return ((TextView) v).getText().toString();
        if (v.findViewById(R.id.nom) != null) return ((TextView) v.findViewById(R.id.nom)).getText().toString();
        return String.valueOf(v.getContentDescription());
    }

    private List<String> dock() {
        List<String> out = new ArrayList<>();
        for (AppEntry e : activity.dockApps()) out.add(e.label);
        ViewGroup dock = activity.findViewById(R.id.dock);
        assertEquals(out.size(), dock.getChildCount());
        for (int i = 0; i < out.size(); i++) assertEquals(out.get(i), name(dock.getChildAt(i)));
        return out;
    }

    private void shot(String file) throws Exception {
        View v = activity.getWindow().getDecorView();
        Bitmap b = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(b));
        File dir = new File("build/captures");
        dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(dir, file + ".png"))) {
            b.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }

    private static void app(String pkg, String label, int color, boolean banner) {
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

    private static Bitmap art(String label, int color, boolean banner) {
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

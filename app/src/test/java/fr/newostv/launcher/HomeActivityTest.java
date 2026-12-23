package fr.newostv.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.Intent;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.ViewGroup;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class HomeActivityTest extends TvTest {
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
        for (int i = 0; i < 4; i++) { seen.add(focused()); key(KeyEvent.KEYCODE_DPAD_RIGHT); }
        assertEquals(Arrays.asList("Mes applis", "HDMI", "Fond d’écran", "Réglages"), seen);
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
        for (int i = 0; i < 10; i++) key(KeyEvent.KEYCODE_DPAD_DOWN);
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
}

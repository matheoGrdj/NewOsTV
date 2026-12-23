package fr.newostv.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class DockOrderTest {
    private static final List<String> ALL = Arrays.asList("a", "b", "c");

    @Test public void moves_and_stops_at_the_edges() {
        DockOrder o = new DockOrder(ALL);
        assertTrue(o.move("c", -1, ALL));
        assertEquals(Arrays.asList("a", "c", "b"), o.visible(ALL));
        assertFalse(o.move("a", -1, ALL));
        assertFalse(o.move("b", 1, ALL));
    }

    @Test public void an_uninstalled_app_is_skipped_but_keeps_its_place() {
        DockOrder o = new DockOrder(ALL);
        List<String> withoutB = Arrays.asList("a", "c");
        assertEquals(withoutB, o.visible(withoutB));
        assertTrue(o.move("c", -1, withoutB));
        assertEquals(Arrays.asList("c", "b", "a"), o.visible(ALL));
    }

    @Test public void survives_a_save() {
        DockOrder o = new DockOrder(ALL);
        o.remove("b");
        o.add("d");
        o.add("a");
        assertEquals("a\nc\nd", DockOrder.parse(o.serialize()).serialize());
        assertEquals("", DockOrder.parse("").serialize());
    }

    @Test public void first_dock_follows_the_requested_order() {
        Map<String, String> apps = new LinkedHashMap<>();
        apps.put("x.kids", "YouTube Kids");
        apps.put("deezer.tv", "Deezer");
        apps.put("com.netflix.ninja", "Netflix");
        apps.put("com.google.android.youtube.tv", "YouTube");
        apps.put("canal", "CANAL+");
        apps.put("com.spotify.tv.android", "Spotify - Musique");
        apps.put("com.amazon.amazonvideo.livingroom", "Prime Video");
        apps.put("com.disney.disneyplus", "Disney+");
        apps.put("tf1", "TF1+");
        assertEquals(Arrays.asList("com.google.android.youtube.tv", "com.disney.disneyplus",
                "com.amazon.amazonvideo.livingroom", "canal", "com.netflix.ninja",
                "com.spotify.tv.android", "deezer.tv"), DefaultApps.pick(apps));
    }

    @Test public void missing_apps_are_left_out_and_names_vary() {
        Map<String, String> apps = new LinkedHashMap<>();
        apps.put("canal", "myCANAL");
        apps.put("yt", "YouTube");
        assertEquals(Arrays.asList("yt", "canal"), DefaultApps.pick(apps));
    }
}

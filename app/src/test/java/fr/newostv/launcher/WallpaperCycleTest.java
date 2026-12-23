package fr.newostv.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class WallpaperCycleTest {
    private static final List<String> NONE = Collections.emptyList();

    @Test public void my_photos_alternate_with_landscapes() {
        assertEquals(Arrays.asList("m1", "a", "m2", "b", "c"),
                WallpaperCycle.mix(Arrays.asList("m1", "m2"), Arrays.asList("a", "b", "c")));
        assertEquals(Arrays.asList("a"), WallpaperCycle.mix(NONE, Arrays.asList("a")));
    }

    @Test public void next_loops_and_survives_a_removed_picture() {
        List<String> all = Arrays.asList("a", "b");
        assertEquals("b", WallpaperCycle.next(all, "a"));
        assertEquals("a", WallpaperCycle.next(all, "b"));
        assertEquals("a", WallpaperCycle.next(all, "gone"));
        assertEquals("a", WallpaperCycle.next(all, null));
        assertNull(WallpaperCycle.next(NONE, "a"));
    }

    @Test public void the_day_changes_at_local_midnight() {
        ZoneId paris = ZoneId.of("Europe/Paris");
        long before = ZonedDateTime.of(2026, 12, 23, 23, 59, 0, 0, paris).toInstant().toEpochMilli();
        assertEquals(1, slot(WallpaperCycle.Period.DAY, before + 120_000, paris) - slot(WallpaperCycle.Period.DAY, before, paris));
        assertEquals(1, slot(WallpaperCycle.Period.HOUR, before + 120_000, paris) - slot(WallpaperCycle.Period.HOUR, before, paris));
        assertEquals(0, slot(WallpaperCycle.Period.NEVER, before + 120_000, paris) - slot(WallpaperCycle.Period.NEVER, before, paris));
    }

    @Test public void only_our_own_file_names_are_accepted() {
        assertTrue(Wallpapers.isPhotoName("1798044432000.jpg"));
        for (String bad : Arrays.asList("../dock.xml", "1.jpg/../x", "a.jpg", ".jpg", "1.png", "1.jpg\n")) {
            assertFalse(bad, Wallpapers.isPhotoName(bad));
        }
    }

    private static long slot(WallpaperCycle.Period p, long at, ZoneId z) {
        return WallpaperCycle.slot(p, at, z);
    }
}

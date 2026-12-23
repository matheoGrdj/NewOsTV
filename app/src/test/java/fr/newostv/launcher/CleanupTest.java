package fr.newostv.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.robolectric.Shadows.shadowOf;

import android.app.ActivityManager;
import android.content.Context;
import android.os.Looper;
import android.view.KeyEvent;

import org.junit.Test;

import java.time.Duration;
import java.util.Arrays;

public class CleanupTest extends TvTest {

    @Test public void closes_everything_but_the_opened_app_and_the_essentials() {
        assertEquals(Arrays.asList("deezer"), Cleanup.targets(Arrays.asList(
                entry("netflix", false), entry("deezer", false), entry("antenne", true)), "netflix"));
    }

    @Test public void opening_an_app_closes_the_others() {
        start();
        assertNull(lastClosed());
        key(KeyEvent.KEYCODE_DPAD_CENTER);
        assertEquals("com.google.android.youtube.tv",
                shadowOf(activity).getNextStartedActivity().getComponent().getPackageName());
        assertNotNull(lastClosed());
        assertNotEquals("com.google.android.youtube.tv", lastClosed());
    }

    @Test public void staying_on_the_home_screen_cleans_up_after_a_while() {
        start();
        assertNull(lastClosed());
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(21));
        idle();
        assertNotNull(lastClosed());
    }

    private static AppEntry entry(String pkg, boolean essential) {
        return new AppEntry(pkg, pkg, null, essential);
    }

    private String lastClosed() {
        return shadowOf((ActivityManager) activity.getSystemService(Context.ACTIVITY_SERVICE)).getBackgroundPackage();
    }
}

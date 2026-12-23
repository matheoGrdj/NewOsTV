package fr.newostv.launcher;

import android.content.ComponentName;
import android.graphics.Bitmap;

final class AppEntry {
    final String pkg;
    final String label;
    final ComponentName component;
    /** La tuile déjà dessinée ; null tant qu'elle n'est pas prête. */
    volatile Bitmap tile;

    AppEntry(String pkg, String label, ComponentName component) {
        this.pkg = pkg;
        this.label = label;
        this.component = component;
    }
}
